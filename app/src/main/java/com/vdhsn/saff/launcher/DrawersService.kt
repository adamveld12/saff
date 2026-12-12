package com.vdhsn.saff.launcher

import android.content.ComponentName
import kotlinx.coroutines.flow.Flow

/** Outcome of a write that can clash on the label. */
enum class SaveResult { Saved, Conflict, Failed }

enum class DrawerLayout { ROWS, COLUMNS }

/** A widget of a drawer: its host id, the provider it shows and its height in [WIDGET_ROW_OPTIONS] rows. */
data class DrawerWidget(val id: Int, val provider: ComponentName, val rows: Int = WIDGET_ROW_OPTIONS.first())

val WIDGET_ROW_OPTIONS = listOf(1, 2, 3, 5)

/** A drawer with its apps and widgets in display order; drawers are emitted in display order too. */
data class DrawerContent(
    val id: Long, val label: String, val apps: List<AppId>, val layout: DrawerLayout = DrawerLayout.COLUMNS, val pinned: Boolean = false, val showLabels: Boolean = true,
    val widgets: List<DrawerWidget> = emptyList(), val widgetsAbove: Boolean = false,
    /** Launched by a tap on the drawer; one of [apps], or null. */
    val quickApp: AppId? = null,
)

interface DrawersService {
    /** Emits all drawers, in display order, whenever they change. */
    fun drawers(): Flow<List<DrawerContent>>
    /** One-shot read of the stored drawers; null if the read fails. */
    suspend fun current(): List<DrawerContent>?
    /** Appends a new drawer. Writes never throw; they report [SaveResult] or false on failure. */
    suspend fun create(label: String, apps: List<AppId>): SaveResult
    suspend fun rename(id: Long, label: String): SaveResult
    suspend fun delete(id: Long): Boolean
    suspend fun setLayout(id: Long, layout: DrawerLayout): Boolean
    suspend fun setPinned(id: Long, pinned: Boolean): Boolean
    suspend fun setQuickApp(id: Long, app: AppId?): Boolean
    suspend fun setShowLabels(id: Long, show: Boolean): Boolean
    /** Replaces the drawer's apps; position is the list index. */
    suspend fun setApps(id: Long, apps: List<AppId>): Boolean
    /** Replaces the drawer's widgets; position is the list index. */
    suspend fun setWidgets(id: Long, widgets: List<DrawerWidget>): Boolean
    suspend fun setWidgetsAbove(id: Long, above: Boolean): Boolean
    /** Removes the package's widgets from every drawer and returns their ids, or null on failure. */
    suspend fun removeWidgetsOf(packageName: String): List<Int>?
    /** Removes the package's apps of the given profile from every drawer. */
    suspend fun removePackage(packageName: String, userSerial: Long): Boolean
    /** Sets drawer positions to the index in [ids]. */
    suspend fun setOrder(ids: List<Long>): Boolean
}
