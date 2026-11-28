package com.vdhsn.saff.launcher

import android.content.Intent
import android.provider.Settings
import kotlin.math.roundToInt

private fun action(id: String, label: String, keywords: String, fallbacks: List<String>, kind: ActionKind = ActionKind.Open, permission: ActionPermission? = null, panel: String? = null) =
    SearchAction(id, label, keywords.split(", "), kind, permission, fallbacks, panel)

val SEARCH_ACTIONS = listOf(
    // A torch has no settings page, so only the Settings home is left.
    action("flashlight", "Flashlight", "torch, light, flash, lamp", emptyList(), ActionKind.Toggle),
    action("brightness", "Brightness", "screen, dim, bright, backlight", listOf(Settings.ACTION_DISPLAY_SETTINGS), ActionKind.Slider, ActionPermission.WriteSettings),
    action("wifi", "Wi-Fi", "wifi, wireless, internet, network", listOf(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS), panel = Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
    action("bluetooth", "Bluetooth", "pair, headphones, devices", listOf(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)),
    action("airplane", "Airplane mode", "flight, plane, offline", listOf(Settings.ACTION_AIRPLANE_MODE_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS)),
    action("battery", "Battery", "power, charge, usage", listOf(Intent.ACTION_POWER_USAGE_SUMMARY)),
    action("battery_saver", "Battery saver", "power saving, low power", listOf(Settings.ACTION_BATTERY_SAVER_SETTINGS, Intent.ACTION_POWER_USAGE_SUMMARY)),
    action("display", "Display", "screen, dark mode, theme, font size", listOf(Settings.ACTION_DISPLAY_SETTINGS)),
    action("sound", "Sound", "volume, ringer, audio, mute, silent", listOf(Settings.ACTION_SOUND_SETTINGS), panel = Settings.Panel.ACTION_VOLUME),
    action("notifications", "Notifications", "alerts, badges", listOf(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)),
    action("dnd", "Do Not Disturb", "dnd, silence, focus, quiet", listOf(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), ActionKind.Toggle, ActionPermission.NotificationPolicy),
    action("location", "Location", "gps, position, maps", listOf(Settings.ACTION_LOCATION_SOURCE_SETTINGS)),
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
    /** Settings panels exist (API 29+). */
    val panels: Boolean = false,
    /** A torch-capable camera exists. */
    val hasTorch: Boolean = false,
    /** Torch strength, 1..[torchMax]. */
    val torchLevel: Int = 1,
    /** Highest torch strength; 1 when the strength cannot be set (before API 33). */
    val torchMax: Int = 1,
)

/** In the order the Search settings page walks through them. */
enum class ActionPermission { WriteSettings, NotificationPolicy, Microphone }

fun permissionLabel(permission: ActionPermission) = when (permission) {
    ActionPermission.WriteSettings -> "Modify system settings"
    ActionPermission.NotificationPolicy -> "Do Not Disturb access"
    ActionPermission.Microphone -> "Microphone"
}

fun granted(permission: ActionPermission, device: DeviceState) = when (permission) {
    ActionPermission.WriteSettings -> device.canWriteSettings
    ActionPermission.NotificationPolicy -> device.canControlDnd
    ActionPermission.Microphone -> device.canRecord
}

/** The first permission still missing, or null. */
fun nextPermission(device: DeviceState) = ActionPermission.entries.firstOrNull { !granted(it, device) }

/** Where the user grants [permission], from specific to broad. */
fun permissionPages(permission: ActionPermission, micBlocked: Boolean) = (when (permission) {
    ActionPermission.WriteSettings -> listOf(Settings.ACTION_MANAGE_WRITE_SETTINGS)
    ActionPermission.NotificationPolicy -> listOf(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    // Asked with the runtime permission dialog, until that can't show any more.
    ActionPermission.Microphone -> if (micBlocked) listOf(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) else emptyList()
}).let { if (it.isEmpty()) it else it + Settings.ACTION_SETTINGS }

/** Pages that name saff itself, as a package: URI. */
val OWN_PACKAGE_PAGES = setOf(Settings.ACTION_MANAGE_WRITE_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)

/** The torch strength level for a slider [fraction] of 0..1. */
fun torchLevel(fraction: Float, max: Int) = (fraction * max).roundToInt().coerceIn(1, max)

/** The catalog without actions this device cannot do. */
fun availableActions(device: DeviceState) = SEARCH_ACTIONS.filter { it.id != "flashlight" || device.hasTorch }

sealed interface ActionEffect {
    data class SetTorch(val on: Boolean) : ActionEffect
    data class SetDnd(val on: Boolean) : ActionEffect
    /** Settings intent actions to try in order; the first the device resolves wins. */
    data class Open(val intentActions: List<String>) : ActionEffect
}

/** Does the action in place when the device allows it, else opens its panel or settings page. The brightness slider is inline; tapping its row opens Display settings. */
fun actionEffect(action: SearchAction, device: DeviceState): ActionEffect = when {
    action.id == "flashlight" -> ActionEffect.SetTorch(!device.torchOn)
    action.id == "dnd" && device.canControlDnd -> ActionEffect.SetDnd(!device.dndOn)
    else -> ActionEffect.Open(listOfNotNull(action.panel.takeIf { device.panels }) + action.fallbacks + Settings.ACTION_SETTINGS)
}

/** The result row's title; toggles show their state, e.g. "Flashlight · On". */
fun actionTitle(action: SearchAction, device: DeviceState): String {
    if (action.kind != ActionKind.Toggle) return action.label
    val on = if (action.id == "flashlight") device.torchOn else device.dndOn
    return "${action.label} · ${if (on) "On" else "Off"}"
}
