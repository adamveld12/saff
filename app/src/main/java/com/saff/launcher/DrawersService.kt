package com.saff.launcher

import kotlinx.coroutines.flow.Flow

/** A drawer with its apps in display order; drawers are emitted in display order too. */
data class DrawerContent(val id: Long, val label: String, val apps: List<AppId>)

interface DrawersService {
    /** Emits all drawers, in display order, whenever they change. */
    fun drawers(): Flow<List<DrawerContent>>
    /** Appends a new drawer. */
    suspend fun create(label: String, apps: List<AppId>)
    suspend fun rename(id: Long, label: String)
    suspend fun delete(id: Long)
    /** Replaces the drawer's apps; position is the list index. */
    suspend fun setApps(id: Long, apps: List<AppId>)
    /** Removes the package's apps of the given profile from every drawer. */
    suspend fun removePackage(packageName: String, userSerial: Long)
    /** Removes drawer apps of the given profiles that are not in [installed]. */
    suspend fun prune(installed: Set<AppId>, userSerials: Set<Long>)
    /** Sets drawer positions to the index in [ids]. */
    suspend fun setOrder(ids: List<Long>)
}
