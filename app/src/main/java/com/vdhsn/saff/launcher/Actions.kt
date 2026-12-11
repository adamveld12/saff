package com.vdhsn.saff.launcher

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.view.KeyEvent
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.roundToInt

/** Handled by [MainActivity] to open the launcher's own Search settings page. */
const val OPEN_SEARCH_SETTINGS = "com.vdhsn.saff.action.SEARCH_SETTINGS"

enum class ActionKind { Toggle, Slider, Open }

/** How much a run matters, for the assistant's approval setting: Read only opens something to look at, Edit changes device state, Destructive loses data. */
enum class ApprovalTier { Read, Edit, Destructive }

/** An input the action takes; the assistant passes it by [name]. */
data class ActionParam(val name: String, val description: String, val required: Boolean = true)

/** An intent to start: [uri] and [type] are its data, [extras] its string extras, [chooser] wraps it in the system app chooser. */
data class IntentSpec(val action: String, val uri: String? = null, val type: String? = null, val extras: Map<String, String> = emptyMap(), val chooser: Boolean = false)

enum class ControlIcon { Previous, Play, Pause, Next }

/** A button of a row; pressing it sets [ControlValue.Press] with its [id]. */
data class ControlButton(val id: String, val icon: ControlIcon, val description: String)

/** What a control of a result row holds: a switch is on or off, a slider is at a fraction of 0..1, text is read-only, a status is text beside the title, buttons are pressed one at a time. */
sealed interface ControlValue {
    data class Switch(val checked: Boolean) : ControlValue
    /** A disabled slider only shows [fraction]. */
    data class Slider(val fraction: Float, val enabled: Boolean = true) : ControlValue
    data class Text(val text: String) : ControlValue
    data class Status(val text: String) : ControlValue
    /** One of [options] is at [selected]. */
    data class Picker(val options: List<String>, val selected: Int) : ControlValue
    data class Buttons(val buttons: List<ControlButton>) : ControlValue
    /** The picture beside the row's lines, not a control; null where the track has none. */
    data class Art(val bitmap: Bitmap?) : ControlValue
    /** What pressing a button of [Buttons] sets. */
    data class Press(val id: String) : ControlValue
    /** A touch on a slider ended. */
    data object Release : ControlValue
}

/** How the phone alerts: rings, only vibrates, or is silent. */
enum class RingerMode { Ring, Vibrate, Silent }

/** A volume stream: the current [level] of its 0..[max] range. */
data class Volume(val level: Int, val max: Int)

/** The volume streams the Sound row sets, as key to label, in the order shown. */
val VOLUME_STREAMS = listOf("media" to "Media", "ring" to "Ring", "alarm" to "Alarm", "notification" to "Notifications")

/** The ringer modes the device can be in or change to: Silent needs Do Not Disturb access, Vibrate a vibrator; the current one always shows. */
fun ringerOptions(device: DeviceState) = RingerMode.entries.filter {
    it == device.ringer || it == RingerMode.Ring || (it == RingerMode.Vibrate && device.hasVibrator) || (it == RingerMode.Silent && device.canControlDnd)
}

/** The volume level for a slider [fraction] of 0..1. */
fun volumeLevel(fraction: Float, max: Int) = (fraction * max).roundToInt().coerceIn(0, max)

/** The Sound row: a ringer picker and a slider per volume stream the device lets us change; nothing when the volume is fixed. */
private fun soundControls(device: DeviceState) = if (device.volumes.isEmpty()) emptyList() else {
    val modes = ringerOptions(device)
    listOf(ControlPart("mode", ControlValue.Picker(modes.map { it.name }, modes.indexOf(device.ringer)), "Ringer")) +
        VOLUME_STREAMS.mapNotNull { (key, label) -> device.volumes[key]?.let { ControlPart(key, ControlValue.Slider(it.level / it.max.toFloat()), label) } }
}

/** Silent, or a ring or notification volume of 0, is Do Not Disturb to Android, so it fails naming the permission when we lack it. */
private fun needsDndAccess(result: Result<ActionEffect>, device: DeviceState) = result.mapCatching { effect ->
    check(device.canControlDnd || !(effect is ActionEffect.SetRinger && effect.mode == RingerMode.Silent || effect is ActionEffect.SetVolume && effect.level == 0 && effect.stream in setOf("ring", "notification"))) {
        "Saffron needs ${permissionLabel(ActionPermission.NotificationPolicy)}; allow it in Search settings"
    }
    effect
}

private fun soundControl(key: String, value: ControlValue, device: DeviceState) = needsDndAccess(when {
    key == "mode" && value is ControlValue.Picker -> Result.success(ActionEffect.SetRinger(RingerMode.valueOf(value.options[value.selected])))
    value is ControlValue.Slider && device.volumes[key] != null -> Result.success(ActionEffect.SetVolume(key, volumeLevel(value.fraction, device.volumes.getValue(key).max)))
    else -> Result.failure(IllegalArgumentException("Sound has no control $key"))
}, device)

/** What the assistant's sound call does: set a ringer [mode], or a volume [stream] to a [level] of 0 to 100, or with neither open the Sound settings. */
private fun soundEffect(args: Map<String, String>, device: DeviceState): Result<ActionEffect> = needsDndAccess(soundEffectOf(args, device), device)

private fun soundEffectOf(args: Map<String, String>, device: DeviceState): Result<ActionEffect> {
    val mode = args["mode"]?.let { name -> RingerMode.entries.find { it.name.equals(name, ignoreCase = true) } }
    val level = args["level"]?.toIntOrNull()?.takeIf { it in 0..100 }
    return when {
        args["mode"] != null -> when {
            mode == null -> Result.failure(IllegalArgumentException("mode must be ring, vibrate or silent"))
            mode != RingerMode.Silent && mode !in ringerOptions(device) -> Result.failure(IllegalStateException("This device can't ${mode.name.lowercase()}"))
            else -> Result.success(ActionEffect.SetRinger(mode))
        }
        args["stream"] != null || args["level"] != null -> when {
            args["stream"] !in device.volumes -> Result.failure(IllegalArgumentException("stream must be one of ${device.volumes.keys.joinToString()}"))
            level == null -> Result.failure(IllegalArgumentException("level must be a number from 0 to 100"))
            else -> Result.success(ActionEffect.SetVolume(args.getValue("stream"), volumeLevel(level / 100f, device.volumes.getValue(args.getValue("stream")).max)))
        }
        else -> openSettings(Settings.Panel.ACTION_VOLUME, listOf(Settings.ACTION_SOUND_SETTINGS), device)
    }
}

/** What the active media player reports. */
data class NowPlaying(
    val title: String, val artist: String, val playing: Boolean, val art: Bitmap? = null,
    /** 0 when the player does not say. */
    val durationMs: Long = 0,
    /** [positionMs] was true at [updatedAt] (elapsed-realtime millis) and moves at [speed] while playing. */
    val positionMs: Long = 0, val updatedAt: Long = 0, val speed: Float = 1f,
    val canSeek: Boolean = false,
)

/** Where the track is at [nowMillis] (elapsed-realtime millis). */
fun positionAt(track: NowPlaying, nowMillis: Long) =
    (if (track.playing) track.positionMs + ((nowMillis - track.updatedAt) * track.speed).toLong() else track.positionMs).coerceIn(0, track.durationMs.coerceAtLeast(0))

/** The seek bar, left out when the length is unknown; it shows the drag while there is one. */
private fun seekPart(device: DeviceState) = device.nowPlaying?.takeIf { it.durationMs > 0 }?.let { track ->
    ControlPart("seek", ControlValue.Slider(device.seeking ?: (positionAt(track, device.nowMillis) / track.durationMs.toFloat()), track.canSeek))
}

/** One control shown inline in an action's row; [key] names it within the action and [label] sits before it. */
data class ControlPart(val key: String, val value: ControlValue, val label: String? = null)

/**
 * One entry of the catalog that search and the assistant share.
 * [build] turns the args into what to do, or an error to show as is. The action exists only when [requires] holds and, if [probe] is not empty, one of its intents resolves.
 * [permission] is the one the Search settings page asks for.
 * [onControl] maps a control being set to what to do. [control] is what the row shows inline for the device as it is: nothing, or a part per control, left out when the device cannot do it.
 */
data class SearchAction(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val kind: ActionKind,
    val permission: ActionPermission?,
    val params: List<ActionParam>,
    val tier: ApprovalTier,
    val probe: List<IntentSpec>,
    val requires: (DeviceState) -> Boolean,
    val control: (DeviceState) -> List<ControlPart>,
    val onControl: (key: String, value: ControlValue, device: DeviceState) -> Result<ActionEffect>,
    val build: (Map<String, String>, DeviceState) -> Result<ActionEffect>,
)

private fun action(
    id: String, label: String, keywords: String, kind: ActionKind = ActionKind.Open, permission: ActionPermission? = null, params: List<ActionParam> = emptyList(),
    tier: ApprovalTier = ApprovalTier.Read, probe: List<IntentSpec> = emptyList(), requires: (DeviceState) -> Boolean = { true }, control: (DeviceState) -> List<ControlPart> = { emptyList() },
    onControl: (String, ControlValue, DeviceState) -> Result<ActionEffect> = { key, _, _ -> Result.failure(IllegalArgumentException("$label has no control $key")) }, build: (Map<String, String>, DeviceState) -> Result<ActionEffect>,
) = SearchAction(id, label, keywords.split(", "), kind, permission, params, tier, probe, requires, control, onControl, build)

private fun openSettings(panel: String?, fallbacks: List<String>, device: DeviceState) =
    Result.success(ActionEffect.Open(listOfNotNull(panel.takeIf { device.panels }) + fallbacks + Settings.ACTION_SETTINGS))

/** Opens a Settings panel or page: [panel] is preferred from API 29, then [fallbacks] from specific to broad. */
private fun settingsAction(id: String, label: String, keywords: String, fallbacks: List<String>, panel: String? = null, status: (DeviceState) -> String? = { null }) =
    action(id, label, keywords, control = { device -> listOfNotNull(status(device)?.let { ControlPart("status", ControlValue.Status(it)) }) }) { _, device -> openSettings(panel, fallbacks, device) }

private fun onOff(on: Boolean) = if (on) "On" else "Off"

/** Bluetooth is switching for a moment between on and off. */
enum class BluetoothState { Off, TurningOn, On, TurningOff }

private fun bluetoothText(state: BluetoothState) = when (state) {
    BluetoothState.Off -> "Off"
    BluetoothState.TurningOn -> "Turning on…"
    BluetoothState.On -> "On"
    BluetoothState.TurningOff -> "Turning off…"
}

/** Bluetooth's state, followed by the connected devices' names when it is on. */
private fun bluetoothStatus(device: DeviceState) = device.bluetooth?.let { state ->
    bluetoothText(state) + if (state == BluetoothState.On && device.bluetoothDevices.isNotEmpty()) " · ${device.bluetoothDevices.joinToString(", ")}" else ""
}

/** Whether the battery is unplugged, charging, full, or plugged in without charging. */
enum class Charge { Unplugged, Charging, Full, PluggedIn }

/** The battery's charge in percent and whether it is taking power. */
data class Battery(val percent: Int, val charge: Charge)

/** From the battery broadcast's `status` and `plugged` extras. */
fun chargeOf(status: Int, plugged: Int) = when {
    plugged == 0 -> Charge.Unplugged
    status == BatteryManager.BATTERY_STATUS_CHARGING -> Charge.Charging
    status == BatteryManager.BATTERY_STATUS_FULL -> Charge.Full
    else -> Charge.PluggedIn
}

private fun batteryText(battery: Battery) = "${battery.percent}%" + when (battery.charge) {
    Charge.Unplugged -> ""
    Charge.Charging -> " · Charging"
    Charge.Full -> " · Full"
    Charge.PluggedIn -> " · Plugged in"
}

private fun flag(args: Map<String, String>, name: String, current: Boolean) =
    args[name]?.let { it.toBooleanStrictOrNull()?.let { on -> Result.success(on) } ?: Result.failure(IllegalArgumentException("$name must be true or false")) } ?: Result.success(!current)

private fun enc(text: String) = URLEncoder.encode(text, "UTF-8")

private fun extras(vararg pairs: Pair<String, String?>) = pairs.mapNotNull { (key, value) -> value?.takeIf { it.isNotBlank() }?.let { key to it } }.toMap()

private fun launch(vararg attempts: IntentSpec) = Result.success(ActionEffect.StartIntent(attempts.toList()))

private val MEDIA_KEYS = mapOf(
    "play" to KeyEvent.KEYCODE_MEDIA_PLAY, "pause" to KeyEvent.KEYCODE_MEDIA_PAUSE, "toggle" to KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    "next" to KeyEvent.KEYCODE_MEDIA_NEXT, "previous" to KeyEvent.KEYCODE_MEDIA_PREVIOUS,
)

/** The key press for [command]; all but starting playback need something playing. */
private fun mediaEffect(command: String, device: DeviceState) = MEDIA_KEYS[command]?.let { key ->
    if (key == KeyEvent.KEYCODE_MEDIA_PLAY || key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || device.musicActive || device.nowPlaying != null) Result.success(ActionEffect.MediaKey(key))
    else Result.failure(IllegalStateException("Nothing is playing"))
} ?: Result.failure(IllegalArgumentException("command must be ${MEDIA_KEYS.keys.joinToString(", ")}"))

/** The track on one line: title and artist, whichever are known. */
private fun trackText(track: NowPlaying) = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" \u2014 ")

private fun mediaButtons(device: DeviceState) = ControlValue.Buttons(
    listOf(
        ControlButton("previous", ControlIcon.Previous, "Previous"),
        if (device.nowPlaying?.playing ?: device.musicActive) ControlButton("toggle", ControlIcon.Pause, "Pause") else ControlButton("toggle", ControlIcon.Play, "Play"),
        ControlButton("next", ControlIcon.Next, "Next"),
    ),
)

/** The screen timeouts the picker offers, in milliseconds with their labels. */
val SCREEN_TIMEOUTS = listOf(15_000 to "15s", 30_000 to "30s", 60_000 to "1m", 120_000 to "2m", 300_000 to "5m", 600_000 to "10m")

/** The timeout nearest to [millis]. */
fun nearestTimeout(millis: Int) = SCREEN_TIMEOUTS.minBy { abs(it.first - millis) }

private fun openDisplay(device: DeviceState) = openSettings(null, listOf(Settings.ACTION_DISPLAY_SETTINGS), device)

/** A switch of a system setting that needs "Modify system settings": its control shows only when granted, and without it the action opens Display settings. */
private fun systemSwitch(id: String, label: String, keywords: String, requires: (DeviceState) -> Boolean, current: (DeviceState) -> Boolean, effect: (Boolean) -> ActionEffect) =
    action(id, label, keywords, ActionKind.Toggle, ActionPermission.WriteSettings, listOf(ActionParam("on", "true or false; leave out to toggle", required = false)), ApprovalTier.Edit, requires = requires,
        control = { if (it.canWriteSettings) listOf(ControlPart("on", ControlValue.Switch(current(it)))) else emptyList() },
        onControl = { key, value, _ -> if (key == "on" && value is ControlValue.Switch) Result.success(effect(value.checked)) else Result.failure(IllegalArgumentException("$label has no control $key")) },
    ) { args, device ->
        if (device.canWriteSettings) flag(args, "on", current(device)).map(effect) else openDisplay(device)
    }

private val QUERY = ActionParam("query", "What to look for, such as a place or an address")

/** Adding an action is one entry here; keep the keywords short, since the assistant finds actions by them. */
val SEARCH_ACTIONS = listOf(
    // A torch has no settings page, so only the Settings home is left.
    action("flashlight", "Flashlight", "torch, light, flash, lamp", ActionKind.Toggle, params = listOf(ActionParam("on", "true or false; leave out to toggle", required = false)), tier = ApprovalTier.Edit, requires = { it.hasTorch },
        control = { listOfNotNull(ControlPart("level", ControlValue.Slider(it.torchLevel / it.torchMax.toFloat())).takeIf { _ -> it.torchMax > 1 }, ControlPart("on", ControlValue.Switch(it.torchOn))) },
        onControl = { key, value, device ->
            when {
                key == "on" && value is ControlValue.Switch -> Result.success(ActionEffect.SetTorch(value.checked))
                key == "level" && value is ControlValue.Slider -> Result.success(ActionEffect.SetTorchLevel(torchLevel(value.fraction, device.torchMax)))
                else -> Result.failure(IllegalArgumentException("Flashlight has no control $key"))
            }
        },
    ) { args, device ->
        flag(args, "on", device.torchOn).map { ActionEffect.SetTorch(it) }
    },
    action("brightness", "Brightness", "screen, dim, bright, backlight", ActionKind.Slider, ActionPermission.WriteSettings, listOf(ActionParam("level", "0 to 100; leave out to open Display settings", required = false)), ApprovalTier.Edit,
        control = { if (it.canWriteSettings) listOf(ControlPart("level", ControlValue.Slider(it.brightness)), ControlPart("auto", ControlValue.Switch(it.autoBrightness), "Auto")) else emptyList() },
        onControl = { key, value, _ ->
            when {
                key == "level" && value is ControlValue.Slider -> Result.success(ActionEffect.SetBrightness(value.fraction))
                key == "auto" && value is ControlValue.Switch -> Result.success(ActionEffect.SetAutoBrightness(value.checked))
                else -> Result.failure(IllegalArgumentException("Brightness has no control $key"))
            }
        },
    ) { args, device ->
        val level = args["level"]?.toIntOrNull()?.takeIf { it in 0..100 }
        when {
            args["level"] != null && level == null -> Result.failure(IllegalArgumentException("level must be a number from 0 to 100"))
            level != null && device.canWriteSettings -> Result.success(ActionEffect.SetBrightness(level / 100f))
            else -> openSettings(null, listOf(Settings.ACTION_DISPLAY_SETTINGS), device)
        }
    },
    systemSwitch("auto_rotate", "Auto-rotate", "rotate, orientation, landscape", { true }, { it.autoRotate }, { ActionEffect.SetAutoRotate(it) }),
    action("screen_timeout", "Screen timeout", "sleep, screen off, timeout", permission = ActionPermission.WriteSettings, params = listOf(ActionParam("timeout", "${SCREEN_TIMEOUTS.joinToString(", ") { it.second }}; leave out to open Display settings", required = false)), tier = ApprovalTier.Edit,
        control = { if (it.canWriteSettings) listOf(ControlPart("timeout", ControlValue.Picker(SCREEN_TIMEOUTS.map { (_, label) -> label }, SCREEN_TIMEOUTS.indexOf(nearestTimeout(it.screenTimeoutMs))))) else emptyList() },
        onControl = { key, value, _ ->
            if (key == "timeout" && value is ControlValue.Picker) Result.success(ActionEffect.SetScreenTimeout(SCREEN_TIMEOUTS[value.selected].first)) else Result.failure(IllegalArgumentException("Screen timeout has no control $key"))
        },
    ) { args, device ->
        val timeout = args["timeout"]?.let { name -> SCREEN_TIMEOUTS.find { it.second.equals(name.trim(), ignoreCase = true) } }
        when {
            args["timeout"] != null && timeout == null -> Result.failure(IllegalArgumentException("timeout must be one of ${SCREEN_TIMEOUTS.joinToString { it.second }}"))
            timeout != null && device.canWriteSettings -> Result.success(ActionEffect.SetScreenTimeout(timeout.first))
            else -> openDisplay(device)
        }
    },
    systemSwitch("touch_vibration", "Touch vibration", "haptic, vibrate, feedback", { it.hasVibrator }, { it.hapticFeedback }, { ActionEffect.SetHaptics(it) }),
    action("launcher_settings", "Launcher Settings", "settings, search settings, preferences, saffron, options") { _, _ -> launch(IntentSpec(OPEN_SEARCH_SETTINGS)) },
    settingsAction("wifi", "Wi-Fi", "wifi, wireless, internet, network", listOf(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS), Settings.Panel.ACTION_INTERNET_CONNECTIVITY) { it.wifiOn?.let(::onOff) },
    action("bluetooth", "Bluetooth", "pair, headphones, devices", permission = ActionPermission.Bluetooth,
        control = { device -> listOfNotNull(bluetoothStatus(device)?.let { ControlPart("status", ControlValue.Status(it)) }) },
    ) { _, device -> openSettings(null, listOf(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS), device) },
    settingsAction("airplane", "Airplane mode", "flight, plane, offline", listOf(Settings.ACTION_AIRPLANE_MODE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)) { it.airplaneOn?.let(::onOff) },
    settingsAction("battery", "Battery", "power, charge, usage", listOf(Intent.ACTION_POWER_USAGE_SUMMARY)) { it.battery?.let(::batteryText) },
    settingsAction("battery_saver", "Battery saver", "power saving, low power", listOf(Settings.ACTION_BATTERY_SAVER_SETTINGS, Intent.ACTION_POWER_USAGE_SUMMARY)) { it.powerSaveOn?.let(::onOff) },
    settingsAction("display", "Display", "screen, dark mode, theme, font size", listOf(Settings.ACTION_DISPLAY_SETTINGS)),
    action("sound", "Sound", "volume, ringer, audio, mute, silent", ActionKind.Slider, params = listOf(
        ActionParam("stream", "media, ring, alarm or notification; with level", required = false), ActionParam("level", "0 to 100, for the stream", required = false),
        ActionParam("mode", "ring, vibrate or silent; leave all out to open Sound settings", required = false),
    ), tier = ApprovalTier.Edit, control = ::soundControls, onControl = ::soundControl, build = ::soundEffect),
    settingsAction("notifications", "Notifications", "alerts, badges", listOf(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)),
    action("dnd", "Do Not Disturb", "dnd, silence, focus, quiet", ActionKind.Toggle, ActionPermission.NotificationPolicy, listOf(ActionParam("on", "true or false; leave out to toggle", required = false)), ApprovalTier.Edit,
        control = { if (it.canControlDnd) listOf(ControlPart("on", ControlValue.Switch(it.dndOn))) else emptyList() },
        onControl = { key, value, _ -> if (key == "on" && value is ControlValue.Switch) Result.success(ActionEffect.SetDnd(value.checked)) else Result.failure(IllegalArgumentException("Do Not Disturb has no control $key")) },
    ) { args, device ->
        if (device.canControlDnd) flag(args, "on", device.dndOn).map { ActionEffect.SetDnd(it) }
        else openSettings(null, listOf(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), device)
    },
    settingsAction("location", "Location", "gps, position, maps", listOf(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) { it.locationOn?.let(::onOff) },
    action("maps", "Maps", "map, place, address, find, show", params = listOf(QUERY), probe = listOf(IntentSpec(Intent.ACTION_VIEW, "geo:0,0"))) { args, _ ->
        launch(IntentSpec(Intent.ACTION_VIEW, "geo:0,0?q=${enc(args.getValue("query"))}"))
    },
    action("navigate", "Navigate", "directions, route, drive, go to, gps", params = listOf(ActionParam("destination", "A place or an address")), probe = listOf(IntentSpec(Intent.ACTION_VIEW, "google.navigation:q=x"), IntentSpec(Intent.ACTION_VIEW, "geo:0,0"))) { args, _ ->
        val destination = enc(args.getValue("destination"))
        launch(IntentSpec(Intent.ACTION_VIEW, "google.navigation:q=$destination"), IntentSpec(Intent.ACTION_VIEW, "geo:0,0?q=$destination"))
    },
    action("dial", "Dial", "call, phone, ring", params = listOf(ActionParam("number", "The phone number")), probe = listOf(IntentSpec(Intent.ACTION_DIAL, "tel:0"))) { args, _ ->
        launch(IntentSpec(Intent.ACTION_DIAL, "tel:${Uri.encode(args.getValue("number").filterNot { it.isWhitespace() })}"))
    },
    action("sms", "Text message", "sms, text, message, send", params = listOf(ActionParam("number", "The phone number"), ActionParam("message", "What to write", required = false)), probe = listOf(IntentSpec(Intent.ACTION_SENDTO, "smsto:0"))) { args, _ ->
        launch(IntentSpec(Intent.ACTION_SENDTO, "smsto:${Uri.encode(args.getValue("number").filterNot { it.isWhitespace() })}", extras = extras("sms_body" to args["message"])))
    },
    action("email", "Email", "mail, compose, write, send", params = listOf(ActionParam("to", "The email address"), ActionParam("subject", "The subject", required = false), ActionParam("body", "What to write", required = false)), probe = listOf(IntentSpec(Intent.ACTION_SENDTO, "mailto:a@b.c"))) { args, _ ->
        launch(IntentSpec(Intent.ACTION_SENDTO, "mailto:${Uri.encode(args.getValue("to").trim(), "@")}", extras = extras(Intent.EXTRA_SUBJECT to args["subject"], Intent.EXTRA_TEXT to args["body"])))
    },
    action("share", "Share text", "send, share, copy", params = listOf(ActionParam("text", "The text to share")), probe = listOf(IntentSpec(Intent.ACTION_SEND, type = "text/plain"))) { args, _ ->
        launch(IntentSpec(Intent.ACTION_SEND, type = "text/plain", extras = mapOf(Intent.EXTRA_TEXT to args.getValue("text")), chooser = true))
    },
    // Go toggles play and pause; the buttons and the assistant's command do the rest.
    action("media", "Now playing", "play, pause, next, previous, skip, music, song, track, media, resume, stop, back", permission = ActionPermission.MediaAccess, tier = ApprovalTier.Edit,
        // Without notification access there is no telling, so the row stays; with it, the row waits for a loaded track.
        requires = { !it.canReadMedia || it.nowPlaying != null },
        params = listOf(ActionParam("command", "play, pause, toggle, next or previous; leave out to toggle", required = false)),
        control = {
            listOfNotNull(
                it.nowPlaying?.let { track -> ControlPart("track", ControlValue.Text(trackText(track))) }, seekPart(it), ControlPart("transport", mediaButtons(it)),
                it.nowPlaying?.let { track -> ControlPart("art", ControlValue.Art(track.art)) },
            )
        },
        onControl = { key, value, device ->
            when {
                key == "transport" && value is ControlValue.Press -> mediaEffect(value.id, device)
                key == "seek" && value is ControlValue.Slider -> Result.success(ActionEffect.Scrub(value.fraction))
                key == "seek" && value == ControlValue.Release -> device.seeking?.let { fraction -> device.nowPlaying?.let { Result.success(ActionEffect.SeekTo((fraction * it.durationMs).toLong())) } } ?: Result.success(ActionEffect.Scrub(null))
                else -> Result.failure(IllegalArgumentException("Now playing has no control $key"))
            }
        },
    ) { args, device -> mediaEffect(args["command"] ?: "toggle", device) },
)

/** What the device reports about the actions that show or change state. */
data class DeviceState(
    val torchOn: Boolean = false,
    /** 0..1. */
    val brightness: Float = 0f,
    val autoBrightness: Boolean = false,
    val dndOn: Boolean = false,
    val canWriteSettings: Boolean = false,
    val canControlDnd: Boolean = false,
    val canRecord: Boolean = false,
    /** The volume streams we may change, by key from [VOLUME_STREAMS]; empty when the volume is fixed. */
    val volumes: Map<String, Volume> = emptyMap(),
    val ringer: RingerMode = RingerMode.Ring,
    val hasVibrator: Boolean = false,
    val autoRotate: Boolean = false,
    val screenTimeoutMs: Int = 30_000,
    val hapticFeedback: Boolean = false,
    /** Settings panels exist (API 29+). */
    val panels: Boolean = false,
    /** A torch-capable camera exists. */
    val hasTorch: Boolean = false,
    /** Torch strength, 1..[torchMax]. */
    val torchLevel: Int = 1,
    /** Highest torch strength; 1 when the strength cannot be set (before API 33). */
    val torchMax: Int = 1,
    /** Something is playing audio, so media keys have a player to reach. */
    val musicActive: Boolean = false,
    /** The status reads are null when the device has no such thing or refuses the read, so only that row shows no status. */
    val airplaneOn: Boolean? = null,
    /** Whether Wi-Fi is switched on, not whether it is connected. */
    val wifiOn: Boolean? = null,
    val bluetooth: BluetoothState? = null,
    val battery: Battery? = null,
    val powerSaveOn: Boolean? = null,
    val locationOn: Boolean? = null,
    /** The active player's track; null without notification access or a player. */
    val nowPlaying: NowPlaying? = null,
    val canReadMedia: Boolean = false,
    /** Whether names of connected Bluetooth devices can be read. */
    val canBluetooth: Boolean = false,
    val bluetoothDevices: List<String> = emptyList(),
    /** Ids of the actions whose intent an installed app handles. */
    val resolvable: Set<String> = emptySet(),
    val canReadCalendar: Boolean = false,
    /** Elapsed-realtime millis when this was read, and again at each tick while a track plays. */
    val nowMillis: Long = 0,
    /** Where the seek bar is being dragged to, 0..1; null when it is not. */
    val seeking: Float? = null,
)

/** In the order the Search settings page walks through them. */
enum class ActionPermission { WriteSettings, NotificationPolicy, Microphone, Calendar, MediaAccess, Bluetooth }

fun permissionLabel(permission: ActionPermission) = when (permission) {
    ActionPermission.WriteSettings -> "Modify system settings"
    ActionPermission.NotificationPolicy -> "Do Not Disturb access"
    ActionPermission.Microphone -> "Microphone"
    ActionPermission.Calendar -> "Calendar"
    ActionPermission.MediaAccess -> "Notification access (now playing)"
    ActionPermission.Bluetooth -> "Nearby devices (Bluetooth)"
}

fun granted(permission: ActionPermission, device: DeviceState) = when (permission) {
    ActionPermission.WriteSettings -> device.canWriteSettings
    ActionPermission.NotificationPolicy -> device.canControlDnd
    ActionPermission.Microphone -> device.canRecord
    ActionPermission.Calendar -> device.canReadCalendar
    ActionPermission.MediaAccess -> device.canReadMedia
    ActionPermission.Bluetooth -> device.canBluetooth
}

/** The first permission still missing, or null. */
fun nextPermission(device: DeviceState) = ActionPermission.entries.firstOrNull { !granted(it, device) }

/** Where the user grants [permission], from specific to broad. */
fun permissionPages(permission: ActionPermission, blocked: Set<ActionPermission>) = (when (permission) {
    ActionPermission.WriteSettings -> listOf(Settings.ACTION_MANAGE_WRITE_SETTINGS)
    ActionPermission.NotificationPolicy -> listOf(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    // Asked with the runtime permission dialog, until that can't show any more.
    ActionPermission.Microphone, ActionPermission.Calendar, ActionPermission.Bluetooth -> if (permission in blocked) listOf(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) else emptyList()
    ActionPermission.MediaAccess -> listOf(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
}).let { if (it.isEmpty()) it else it + Settings.ACTION_SETTINGS }

/** Pages that name saff itself, as a package: URI. */
val OWN_PACKAGE_PAGES = setOf(Settings.ACTION_MANAGE_WRITE_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)

/** The torch strength level for a slider [fraction] of 0..1. */
fun torchLevel(fraction: Float, max: Int) = (fraction * max).roundToInt().coerceIn(1, max)

/** Whether the action takes an input it cannot do without. */
fun needsInput(action: SearchAction) = action.params.any { it.required }

/** The catalog without actions this device cannot do; those that [needsInput] only when [withInput]. */
fun availableActions(device: DeviceState, withInput: Boolean) =
    SEARCH_ACTIONS.filter { it.requires(device) && (it.probe.isEmpty() || it.id in device.resolvable) && (withInput || !needsInput(it)) }

sealed interface ActionEffect {
    data class SetTorch(val on: Boolean) : ActionEffect
    data class SetDnd(val on: Boolean) : ActionEffect
    data class SetBrightness(val fraction: Float) : ActionEffect
    data class SetAutoBrightness(val on: Boolean) : ActionEffect
    data class SetTorchLevel(val level: Int) : ActionEffect
    data class SetVolume(val stream: String, val level: Int) : ActionEffect
    data class SetRinger(val mode: RingerMode) : ActionEffect
    data class SetAutoRotate(val on: Boolean) : ActionEffect
    data class SetScreenTimeout(val millis: Int) : ActionEffect
    data class SetHaptics(val on: Boolean) : ActionEffect
    /** Settings intent actions to try in order; the first the device resolves wins. */
    data class Open(val intentActions: List<String>) : ActionEffect
    /** Intents to try in order; the first an app handles wins. */
    data class StartIntent(val attempts: List<IntentSpec>) : ActionEffect
    data class MediaKey(val code: Int) : ActionEffect
    /** The seek bar is being dragged to [fraction] (0..1), or let go without anywhere to go (null); only the screen changes. */
    data class Scrub(val fraction: Float?) : ActionEffect
    data class SeekTo(val positionMs: Long) : ActionEffect
}

/** What to do for [action] with [args], else why it can't: names the required params that are missing. Does the action in place when the device allows it, else opens its panel or settings page. */
fun actionEffect(action: SearchAction, args: Map<String, String>, device: DeviceState): Result<ActionEffect> {
    val missing = action.params.filter { it.required && args[it.name].isNullOrBlank() }
    return if (missing.isNotEmpty()) Result.failure(IllegalArgumentException("Missing ${missing.joinToString { it.name }}")) else action.build(args, device)
}

/** The device as it will be once [effect] lands, so the control follows the finger before the system reports back. */
fun withEffect(device: DeviceState, effect: ActionEffect) = when (effect) {
    is ActionEffect.SetTorch -> device.copy(torchOn = effect.on)
    is ActionEffect.SetTorchLevel -> device.copy(torchOn = true, torchLevel = effect.level)
    is ActionEffect.SetBrightness -> device.copy(brightness = effect.fraction, autoBrightness = false)
    is ActionEffect.SetAutoBrightness -> device.copy(autoBrightness = effect.on)
    is ActionEffect.SetDnd -> device.copy(dndOn = effect.on)
    is ActionEffect.SetVolume -> device.copy(volumes = device.volumes + (effect.stream to device.volumes.getValue(effect.stream).copy(level = effect.level)))
    is ActionEffect.SetRinger -> device.copy(ringer = effect.mode)
    is ActionEffect.SetAutoRotate -> device.copy(autoRotate = effect.on)
    is ActionEffect.SetScreenTimeout -> device.copy(screenTimeoutMs = effect.millis)
    is ActionEffect.SetHaptics -> device.copy(hapticFeedback = effect.on)
    is ActionEffect.Scrub -> device.copy(seeking = effect.fraction)
    is ActionEffect.SeekTo -> device.copy(seeking = null, nowPlaying = device.nowPlaying?.copy(positionMs = effect.positionMs, updatedAt = device.nowMillis))
    else -> device
}

/** What the assistant is told after running [action] with [args] as [effect]: honest when it only opened a page because the permission that change needs is missing. A slider asked for nothing just opens its page. */
fun actionOutcome(action: SearchAction, args: Map<String, String>, effect: ActionEffect, device: DeviceState, done: Boolean) = when {
    !done -> "Couldn't run ${action.label}"
    effect is ActionEffect.Open && action.permission != null && !granted(action.permission, device) && (action.kind == ActionKind.Toggle || args.isNotEmpty()) ->
        "Saffron needs ${permissionLabel(action.permission)}; opened its settings page for the user to allow it, then ask again"
    effect is ActionEffect.Open -> "Opened ${action.label} settings"
    else -> "Done"
}

/** The state of a toggle, slider or status, e.g. "on", "40%, auto off" or "On"; null for other actions. */
fun stateOf(action: SearchAction, device: DeviceState) = when (action.id) {
    "flashlight" -> if (device.torchOn) "on" else "off"
    "auto_rotate" -> if (device.autoRotate) "on" else "off"
    "touch_vibration" -> if (device.hapticFeedback) "on" else "off"
    "screen_timeout" -> nearestTimeout(device.screenTimeoutMs).second
    "dnd" -> if (device.dndOn) "on" else "off"
    "brightness" -> "${(device.brightness * 100).roundToInt()}%, auto ${if (device.autoBrightness) "on" else "off"}"
    "wifi" -> device.wifiOn?.let(::onOff)
    "bluetooth" -> bluetoothStatus(device)
    "airplane" -> device.airplaneOn?.let(::onOff)
    "battery" -> device.battery?.let(::batteryText)
    "battery_saver" -> device.powerSaveOn?.let(::onOff)
    "location" -> device.locationOn?.let(::onOff)
    "sound" -> VOLUME_STREAMS.mapNotNull { (key, label) -> device.volumes[key]?.let { "${label.lowercase()} ${it.level * 100 / it.max}%" } }.takeIf { it.isNotEmpty() }?.joinToString(", ", postfix = ", ringer ${device.ringer.name.lowercase()}")
    "media" -> device.nowPlaying?.let { "${if (it.playing) "playing" else "paused"}: ${trackText(it)}" } ?: if (device.musicActive) "playing" else "nothing playing"
    else -> null
}

/** One line per action for the assistant: id, label with the current state of toggles and sliders, and its parameters, required ones starred. */
fun describeActions(actions: List<SearchAction>, device: DeviceState) = actions.joinToString("\n") { action ->
    "${action.id}: ${action.label}" + (stateOf(action, device)?.let { " (now $it)" } ?: "") + action.params.joinToString("") { "; ${it.name}${if (it.required) "*" else ""}: ${it.description}" }
}.ifEmpty { "No matching actions" }

/** Args that set [action]'s `on` param when [query] says on or off (and not both), so a search that runs it doesn't toggle the wrong way; empty otherwise. */
fun onOffArgs(action: SearchAction, query: String): String {
    val words = Regex("\\w+").findAll(query.lowercase()).map { it.value }.toSet()
    val on = words.any { it in ON_WORDS }
    val off = words.any { it in OFF_WORDS }
    return if (action.params.any { it.name == "on" } && on != off) """{"on":"$on"}""" else ""
}

private val ON_WORDS = setOf("on", "enable", "start", "activate")
private val OFF_WORDS = setOf("off", "disable", "stop", "deactivate")

/** The args of a runAction call: a JSON object of string values; null when it is not one. */
fun parseArgs(json: String): Map<String, String>? = try {
    json.trim().ifEmpty { "{}" }.let { org.json.JSONObject(it) }.let { obj -> obj.keys().asSequence().associateWith { obj.get(it).toString() } }
} catch (_: org.json.JSONException) {
    null
}
