package com.vdhsn.saff.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ComponentName
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.database.ContentObserver
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.os.Vibrator
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

interface ActionsService {
    /** Emits the current state now, which re-reads every permission, and whenever the torch, Do Not Disturb, volume, ringer, a system setting such as brightness, rotation, screen timeout or touch vibration, airplane mode, Wi-Fi, Bluetooth, battery, battery saver, location, the track playing or the connected Bluetooth devices change. */
    fun deviceState(): Flow<DeviceState>
    /** Each setter returns false if the device refused; never throws. */
    fun setTorch(on: Boolean): Boolean
    /** Turns the torch on at [level] (1..torchMax); needs API 33. */
    fun setTorchLevel(level: Int): Boolean
    /** [fraction] is 0..1 and switches automatic brightness off so it sticks; needs "Modify system settings". */
    fun setBrightness(fraction: Float): Boolean
    /** Needs "Modify system settings". */
    fun setAutoBrightness(on: Boolean): Boolean
    /** Needs Do Not Disturb access. */
    fun setDnd(on: Boolean): Boolean
    /** Sets the volume [stream] (a key of [VOLUME_STREAMS]) to [level]; false if the device refused, e.g. silencing ring or notifications without Do Not Disturb access. */
    fun setVolume(stream: String, level: Int): Boolean
    /** Silent needs Do Not Disturb access. */
    fun setRinger(mode: RingerMode): Boolean
    /** Each of these three needs "Modify system settings". */
    fun setAutoRotate(on: Boolean): Boolean
    fun setScreenTimeout(millis: Int): Boolean
    fun setHaptics(on: Boolean): Boolean
    /** Starts the first of the Settings screens or panels in [intentActions] that the device handles; false if none does. */
    fun open(intentActions: List<String>): Boolean
    /** Starts the first of [attempts] that an app handles; false if none does. */
    fun startIntent(attempts: List<IntentSpec>): Boolean
    /** Presses a media key on the active player: with notification access its transport controls, else a media key event. */
    fun mediaKey(code: Int): Boolean
    /** Moves the active player to [positionMs]; false without a player. */
    fun seekTo(positionMs: Long): Boolean
}

/** Does [effect]; false if the device refused. */
fun ActionsService.perform(effect: ActionEffect) = when (effect) {
    is ActionEffect.SetTorch -> setTorch(effect.on)
    is ActionEffect.SetDnd -> setDnd(effect.on)
    is ActionEffect.SetBrightness -> setBrightness(effect.fraction)
    is ActionEffect.SetAutoBrightness -> setAutoBrightness(effect.on)
    is ActionEffect.SetTorchLevel -> setTorchLevel(effect.level)
    is ActionEffect.SetVolume -> setVolume(effect.stream, effect.level)
    is ActionEffect.SetRinger -> setRinger(effect.mode)
    is ActionEffect.SetAutoRotate -> setAutoRotate(effect.on)
    is ActionEffect.SetScreenTimeout -> setScreenTimeout(effect.millis)
    is ActionEffect.SetHaptics -> setHaptics(effect.on)
    is ActionEffect.Open -> open(effect.intentActions)
    is ActionEffect.StartIntent -> startIntent(effect.attempts)
    is ActionEffect.MediaKey -> mediaKey(effect.code)
    is ActionEffect.Scrub -> true
    is ActionEffect.SeekTo -> seekTo(effect.positionMs)
}

class SystemActionsService(private val context: Context) : ActionsService {
    private val camera = context.getSystemService(CameraManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val bluetooth = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val power = context.getSystemService(PowerManager::class.java)
    private val location = context.getSystemService(LocationManager::class.java)
    private val vibrator = context.getSystemService(Vibrator::class.java)

    private val streams = mapOf("media" to AudioManager.STREAM_MUSIC, "ring" to AudioManager.STREAM_RING, "alarm" to AudioManager.STREAM_ALARM, "notification" to AudioManager.STREAM_NOTIFICATION)

    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, SaffNotificationListener::class.java)

    private fun mediaAccess() = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Bluetooth names can be read: from API 31 with the runtime permission, before it the install-time one. */
    private fun bluetoothAccess() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** The sessions of the players that are running, or none without notification access. */
    private fun controllers() = if (!mediaAccess()) emptyList() else try {
        sessions.getActiveSessions(listener)
    } catch (_: SecurityException) {
        emptyList()
    }

    /** The one playing, else the most recent. */
    private fun List<MediaController>.primary() = firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: firstOrNull()

    private fun MediaController.nowPlaying() = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.let {
        NowPlaying(it, metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(), playbackState?.state == PlaybackState.STATE_PLAYING, metadata?.art(),
            metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0, playbackState?.position ?: 0, playbackState?.lastPositionUpdateTime ?: 0, playbackState?.playbackSpeed ?: 1f,
            playbackState?.let { state -> state.actions and PlaybackState.ACTION_SEEK_TO != 0L } == true,
        )
    }

    /** The first image the player gave; links to images are not loaded, as the app is offline. */
    private fun MediaMetadata.art() =
        listOf(MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON).firstNotNullOfOrNull { getBitmap(it) }

    // Kept for as long as the app lives: a fresh proxy connects too late for a one-off read of the state.
    private val bluetoothProxies = ConcurrentHashMap<Int, BluetoothProfile>()
    private val bluetoothConnecting = AtomicBoolean(false)
    private val bluetoothChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val proxyListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) { bluetoothProxies[profile] = proxy; bluetoothChanged.tryEmit(Unit) }
        override fun onServiceDisconnected(profile: Int) { bluetoothProxies.remove(profile); bluetoothChanged.tryEmit(Unit) }
    }

    // A refused read is caught by safely.
    @SuppressLint("MissingPermission")
    private fun connectedDevices() = safely { bluetoothProxies.values.flatMap { it.connectedDevices }.mapNotNull { it.name }.distinct() }.orEmpty()

    private fun intentOf(spec: IntentSpec) = Intent(spec.action).apply {
        if (spec.uri != null && spec.type != null) setDataAndType(Uri.parse(spec.uri), spec.type) else if (spec.uri != null) data = Uri.parse(spec.uri) else if (spec.type != null) type = spec.type
        spec.extras.forEach { (key, value) -> putExtra(key, value) }
    }

    private val torchId: String? by lazy {
        try {
            camera.cameraIdList.firstOrNull {
                val info = camera.getCameraCharacteristics(it)
                info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true && info.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (_: CameraAccessException) {
            null
        }
    }

    private val torchMax: Int by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) 1
        else torchId?.let { camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) }?.takeIf { it > 1 } ?: 1
    }

    /** A status read that a locked-down device refuses is null, so it hides only its own row's status. */
    private fun <T> safely(read: () -> T) = try {
        read()
    } catch (_: RuntimeException) {
        null
    }

    private fun bluetoothOf(state: Int) = when (state) {
        BluetoothAdapter.STATE_ON -> BluetoothState.On
        BluetoothAdapter.STATE_TURNING_ON -> BluetoothState.TurningOn
        BluetoothAdapter.STATE_TURNING_OFF -> BluetoothState.TurningOff
        else -> BluetoothState.Off
    }

    private fun batteryOf(intent: Intent?) = intent?.let {
        val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).takeIf { scale -> scale > 0 } ?: 100
        Battery(it.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale, chargeOf(it.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN), it.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)))
    }

    override fun deviceState(): Flow<DeviceState> = callbackFlow {
        // Looked up here, not first from a camera callback on the main thread.
        val torch = torchId
        var torchOn = false
        var last: DeviceState? = null
        fun publish(state: DeviceState) { last = state; trySend(state) }
        var watched = emptyList<MediaController>()
        val canBluetooth = bluetoothAccess()
        if (canBluetooth && bluetoothConnecting.compareAndSet(false, true)) listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET).forEach { bluetooth?.getProfileProxy(context, proxyListener, it) }
        fun emit() {
            // Sticky, so registering without a receiver reads the latest.
            val battery = safely { batteryOf(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))) }
            publish(
                DeviceState(
                    torchOn,
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 0) / MAX_BRIGHTNESS.toFloat(),
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                    notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL,
                    Settings.System.canWrite(context),
                    notifications.isNotificationPolicyAccessGranted,
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                    if (audio.isVolumeFixed) emptyMap() else streams.mapValues { (_, stream) -> Volume(audio.getStreamVolume(stream), audio.getStreamMaxVolume(stream)) }.filterValues { it.max > 0 },
                    when (audio.ringerMode) {
                        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.Vibrate
                        AudioManager.RINGER_MODE_SILENT -> RingerMode.Silent
                        else -> RingerMode.Ring
                    },
                    vibrator.hasVibrator(),
                    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1,
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000),
                    Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 1,
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    torchId != null,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && torchMax > 1 && torchId != null) camera.getTorchStrengthLevel(torchId!!) else 1,
                    torchMax,
                    audio.isMusicActive,
                    safely { Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0 },
                    safely { wifi.isWifiEnabled },
                    // The state needs no BLUETOOTH_CONNECT.
                    safely { bluetooth?.let { bluetoothOf(it.state) } },
                    battery,
                    safely { power.isPowerSaveMode },
                    safely { LocationManagerCompat.isLocationEnabled(location) },
                    watched.primary()?.nowPlaying(),
                    mediaAccess(),
                    canBluetooth,
                    if (canBluetooth) connectedDevices() else emptyList(),
                    SEARCH_ACTIONS.filter { action -> action.probe.any { intentOf(it).resolveActivity(context.packageManager) != null } }.mapTo(HashSet()) { it.id },
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED,
                    nowMillis = SystemClock.elapsedRealtime(),
                ),
            )
        }
        val controllerCallback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) { launch { emit() } }
            override fun onPlaybackStateChanged(state: PlaybackState?) { launch { emit() } }
        }
        val main = Handler(Looper.getMainLooper())
        /** Follows the sessions that are running now. */
        fun watch() {
            watched.forEach { it.unregisterCallback(controllerCallback) }
            watched = controllers()
            watched.forEach { it.registerCallback(controllerCallback, main) }
        }
        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { launch { watch(); emit() } }
        val torchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torch) { torchOn = enabled; launch { emit() } }
            }

            override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                if (cameraId == torch) launch { emit() }
            }
        }
        val receiver = object : BroadcastReceiver() {
            // A battery change only changes the battery, so it does not re-read the rest.
            override fun onReceive(context: Context, intent: Intent) {
                launch { if (intent.action == Intent.ACTION_BATTERY_CHANGED) last?.let { publish(it.copy(battery = batteryOf(intent))) } else emit() }
            }
        }
        val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { launch { emit() } }
        }
        // Volume changes, from the keys too, write to Settings.System.
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, settingsObserver)
        camera.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED).apply {
                listOf(
                    NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED, Intent.ACTION_AIRPLANE_MODE_CHANGED, WifiManager.WIFI_STATE_CHANGED_ACTION,
                    BluetoothAdapter.ACTION_STATE_CHANGED, Intent.ACTION_BATTERY_CHANGED, PowerManager.ACTION_POWER_SAVE_MODE_CHANGED, LocationManager.MODE_CHANGED_ACTION, AudioManager.RINGER_MODE_CHANGED_ACTION,
                    BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED, BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED, BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
                ).forEach(::addAction)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (mediaAccess()) try {
            sessions.addOnActiveSessionsChangedListener(sessionsListener, this@SystemActionsService.listener, main)
        } catch (_: SecurityException) {
            // Access was taken away just now; the next resume reads it again.
        }
        launch { bluetoothChanged.collect { emit() } }
        watch()
        emit()
        awaitClose {
            sessions.removeOnActiveSessionsChangedListener(sessionsListener)
            watched.forEach { it.unregisterCallback(controllerCallback) }
            camera.unregisterTorchCallback(torchCallback)
            context.contentResolver.unregisterContentObserver(settingsObserver)
            context.unregisterReceiver(receiver)
        }
    }
        .distinctUntilChanged()
        // Each read is a binder call and the first one looks up the camera: off the main thread, one at a time so states arrive in order.
        .flowOn(Dispatchers.IO.limitedParallelism(1))

    override fun setTorch(on: Boolean) = try {
        torchId?.let { camera.setTorchMode(it, on) } != null
    } catch (_: CameraAccessException) {
        false
    }

    override fun setTorchLevel(level: Int) = try {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && torchId?.let { camera.turnOnTorchWithStrengthLevel(it, level) } != null
    } catch (_: CameraAccessException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    override fun setBrightness(fraction: Float) = setAutoBrightness(false) &&
        try {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (fraction * MAX_BRIGHTNESS).roundToInt().coerceIn(1, MAX_BRIGHTNESS))
        } catch (_: SecurityException) {
            false
        }

    override fun setAutoBrightness(on: Boolean) = try {
        Settings.System.putInt(
            context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
            if (on) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
    } catch (_: SecurityException) {
        false
    }

    override fun setDnd(on: Boolean) = try {
        notifications.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
        true
    } catch (_: SecurityException) {
        false
    }

    override fun setVolume(stream: String, level: Int) = try {
        audio.setStreamVolume(streams.getValue(stream), level, 0)
        true
    } catch (_: SecurityException) {
        false
    }

    private fun putSetting(name: String, value: Int) = try {
        Settings.System.putInt(context.contentResolver, name, value)
    } catch (_: SecurityException) {
        false
    }

    override fun setAutoRotate(on: Boolean) = putSetting(Settings.System.ACCELEROMETER_ROTATION, if (on) 1 else 0)

    override fun setScreenTimeout(millis: Int) = putSetting(Settings.System.SCREEN_OFF_TIMEOUT, millis)

    override fun setHaptics(on: Boolean) = putSetting(Settings.System.HAPTIC_FEEDBACK_ENABLED, if (on) 1 else 0)

    override fun setRinger(mode: RingerMode) = try {
        audio.ringerMode = when (mode) {
            RingerMode.Ring -> AudioManager.RINGER_MODE_NORMAL
            RingerMode.Vibrate -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.Silent -> AudioManager.RINGER_MODE_SILENT
        }
        true
    } catch (_: SecurityException) {
        false
    }

    override fun open(intentActions: List<String>) = intentActions.any {
        try {
            context.startActivity(Intent(it).apply { if (it in OWN_PACKAGE_PAGES) data = Uri.parse("package:${context.packageName}") }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override fun startIntent(attempts: List<IntentSpec>) = attempts.any {
        try {
            val intent = intentOf(it)
            context.startActivity((if (it.chooser) Intent.createChooser(intent, null) else intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override fun mediaKey(code: Int): Boolean {
        controllers().primary()?.let { controller ->
            val controls = controller.transportControls
            when (code) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> controls.play()
                KeyEvent.KEYCODE_MEDIA_PAUSE -> controls.pause()
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
                KeyEvent.KEYCODE_MEDIA_NEXT -> controls.skipToNext()
                else -> controls.skipToPrevious()
            }
            return true
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return true
    }

    override fun seekTo(positionMs: Long) = controllers().primary()?.transportControls?.seekTo(positionMs) != null

    private companion object { const val MAX_BRIGHTNESS = 255 }
}
