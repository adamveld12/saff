package com.vdhsn.saff.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.view.View

/** A widget an app offers. */
data class WidgetProvider(val component: ComponentName, val label: String)

interface WidgetHostService {
    /** The widgets of the personal profile's apps, by label. */
    fun providers(): List<WidgetProvider>
    /** Reserves a widget id; free it with [delete] unless it ends up stored. */
    fun allocate(): Int
    fun delete(ids: List<Int>)
    /** Every id the host holds, stored or not. */
    fun allocated(): List<Int>
    /** Binds [id] to [provider] when the system allows it unasked; false when [bindIntent] must be answered first. */
    fun bind(id: Int, provider: ComponentName): Boolean
    fun bindIntent(id: Int, provider: ComponentName): Intent
    /** The provider's setup screen for [id], or null when it has none. */
    fun configureIntent(id: Int): Intent?
    fun view(context: Context, id: Int): View
    /** Tells the widget in [view] how much room it has, so it can pick a layout. */
    fun resize(view: View, widthDp: Int, heightDp: Int)
    /** Widgets update their views only between [startListening] and [stopListening]. */
    fun startListening()
    fun stopListening()
    /** Whether [userSerial] is the profile that widgets live in. */
    fun ownsProfile(userSerial: Long): Boolean
}

private const val HOST_ID = 1

class AppWidgetHostService(private val context: Context) : WidgetHostService {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)

    override fun providers() = manager.getInstalledProvidersForProfile(Process.myUserHandle())
        .map { WidgetProvider(it.provider, it.loadLabel(context.packageManager)) }
        .sortedBy { it.label.lowercase() }

    override fun allocate() = host.allocateAppWidgetId()
    override fun delete(ids: List<Int>) = ids.forEach(host::deleteAppWidgetId)
    override fun allocated() = host.appWidgetIds.toList()
    override fun bind(id: Int, provider: ComponentName) = manager.bindAppWidgetIdIfAllowed(id, provider)

    override fun bindIntent(id: Int, provider: ComponentName) = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)

    override fun configureIntent(id: Int) = manager.getAppWidgetInfo(id)?.configure?.let {
        Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(it).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }

    override fun view(context: Context, id: Int): View = host.createView(context, id, manager.getAppWidgetInfo(id))
    override fun resize(view: View, widthDp: Int, heightDp: Int) =
        (view as? AppWidgetHostView)?.updateAppWidgetSize(Bundle(), widthDp, heightDp, widthDp, heightDp) ?: Unit

    override fun startListening() = host.startListening()
    override fun stopListening() = host.stopListening()

    override fun ownsProfile(userSerial: Long) =
        context.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle()) == userSerial
}
