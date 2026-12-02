package com.vdhsn.saff.launcher

import android.Manifest
import android.app.NotificationManager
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
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

interface ActionsService {
    /** Emits the current state now, which re-reads every permission, and whenever the torch, Do Not Disturb or brightness change. */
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
    /** Starts the first of the Settings screens or panels in [intentActions] that the device handles; false if none does. */
    fun open(intentActions: List<String>): Boolean
    /** Starts the first of [attempts] that an app handles; false if none does. */
    fun startIntent(attempts: List<IntentSpec>): Boolean
    /** Sends a media key press to the active player. */
    fun mediaKey(code: Int): Boolean
}

/** Does [effect]; false if the device refused. */
fun ActionsService.perform(effect: ActionEffect) = when (effect) {
    is ActionEffect.SetTorch -> setTorch(effect.on)
    is ActionEffect.SetDnd -> setDnd(effect.on)
    is ActionEffect.SetBrightness -> setBrightness(effect.fraction)
    is ActionEffect.SetAutoBrightness -> setAutoBrightness(effect.on)
    is ActionEffect.SetTorchLevel -> setTorchLevel(effect.level)
    is ActionEffect.Open -> open(effect.intentActions)
    is ActionEffect.StartIntent -> startIntent(effect.attempts)
    is ActionEffect.MediaKey -> mediaKey(effect.code)
}

class SystemActionsService(private val context: Context) : ActionsService {
    private val camera = context.getSystemService(CameraManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)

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

    override fun deviceState(): Flow<DeviceState> = callbackFlow {
        // Looked up here, not first from a camera callback on the main thread.
        val torch = torchId
        var torchOn = false
        fun emit() {
            trySend(
                DeviceState(
                    torchOn,
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 0) / MAX_BRIGHTNESS.toFloat(),
                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                    notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL,
                    Settings.System.canWrite(context),
                    notifications.isNotificationPolicyAccessGranted,
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    torchId != null,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && torchMax > 1 && torchId != null) camera.getTorchStrengthLevel(torchId!!) else 1,
                    torchMax,
                    audio.isMusicActive,
                    SEARCH_ACTIONS.filter { action -> action.probe.any { intentOf(it).resolveActivity(context.packageManager) != null } }.mapTo(HashSet()) { it.id },
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED,
                ),
            )
        }
        val torchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torch) { torchOn = enabled; launch { emit() } }
            }

            override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                if (cameraId == torch) launch { emit() }
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { launch { emit() } }
        }
        val brightnessObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { launch { emit() } }
        }
        listOf(Settings.System.SCREEN_BRIGHTNESS, Settings.System.SCREEN_BRIGHTNESS_MODE).forEach {
            context.contentResolver.registerContentObserver(Settings.System.getUriFor(it), false, brightnessObserver)
        }
        camera.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED).apply { addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        emit()
        awaitClose {
            camera.unregisterTorchCallback(torchCallback)
            context.contentResolver.unregisterContentObserver(brightnessObserver)
            context.unregisterReceiver(receiver)
        }
    }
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
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return true
    }

    private companion object { const val MAX_BRIGHTNESS = 255 }
}
