package com.saff.launcher

import android.content.Intent
import android.provider.Settings

private fun action(id: String, label: String, keywords: String, fallback: String, kind: ActionKind = ActionKind.Open, permission: ActionPermission? = null, panel: String? = null) =
    SearchAction(id, label, keywords.split(", "), kind, permission, fallback, panel)

val SEARCH_ACTIONS = listOf(
    // A torch has no settings page; Settings is only a last resort.
    action("flashlight", "Flashlight", "torch, light, flash, lamp", Settings.ACTION_SETTINGS, ActionKind.Toggle),
    action("brightness", "Brightness", "screen, dim, bright, backlight", Settings.ACTION_DISPLAY_SETTINGS, ActionKind.Slider, ActionPermission.WriteSettings),
    action("wifi", "Wi-Fi", "wifi, wireless, internet, network", Settings.ACTION_WIFI_SETTINGS, panel = Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
    action("bluetooth", "Bluetooth", "pair, headphones, devices", Settings.ACTION_BLUETOOTH_SETTINGS),
    action("airplane", "Airplane mode", "flight, plane, offline", Settings.ACTION_AIRPLANE_MODE_SETTINGS),
    action("battery", "Battery", "power, charge, usage", Intent.ACTION_POWER_USAGE_SUMMARY),
    action("battery_saver", "Battery saver", "power saving, low power", Settings.ACTION_BATTERY_SAVER_SETTINGS),
    action("display", "Display", "screen, dark mode, theme, font size", Settings.ACTION_DISPLAY_SETTINGS),
    action("sound", "Sound", "volume, ringer, audio, mute, silent", Settings.ACTION_SOUND_SETTINGS, panel = Settings.Panel.ACTION_VOLUME),
    action("notifications", "Notifications", "alerts, badges", Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS),
    action("dnd", "Do Not Disturb", "dnd, silence, focus, quiet", Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS, ActionKind.Toggle, ActionPermission.NotificationPolicy),
    action("location", "Location", "gps, position, maps", Settings.ACTION_LOCATION_SOURCE_SETTINGS),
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
)

/** The catalog without actions this device cannot do. */
fun availableActions(device: DeviceState) = SEARCH_ACTIONS.filter { it.id != "flashlight" || device.hasTorch }

sealed interface ActionEffect {
    data class SetTorch(val on: Boolean) : ActionEffect
    data class SetDnd(val on: Boolean) : ActionEffect
    data class Open(val intentAction: String) : ActionEffect
}

/** Does the action in place when the device allows it, else opens its panel or settings page. The brightness slider is inline; tapping its row opens Display settings. */
fun actionEffect(action: SearchAction, device: DeviceState): ActionEffect = when {
    action.id == "flashlight" -> ActionEffect.SetTorch(!device.torchOn)
    action.id == "dnd" && device.canControlDnd -> ActionEffect.SetDnd(!device.dndOn)
    action.panel != null && device.panels -> ActionEffect.Open(action.panel)
    else -> ActionEffect.Open(action.fallback)
}

/** The result row's title; toggles show their state, e.g. "Flashlight · On". */
fun actionTitle(action: SearchAction, device: DeviceState): String {
    if (action.kind != ActionKind.Toggle) return action.label
    val on = if (action.id == "flashlight") device.torchOn else device.dndOn
    return "${action.label} · ${if (on) "On" else "Off"}"
}
