package com.saff.launcher

import android.content.ComponentName
import android.content.Context
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "drawer")
data class DrawerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val position: Int,
)

@Entity(
    tableName = "drawer_app",
    primaryKeys = ["drawerId", "componentName", "userSerial"],
    foreignKeys = [ForeignKey(DrawerEntity::class, ["id"], ["drawerId"], onDelete = ForeignKey.CASCADE)],
)
data class DrawerAppEntity(
    val drawerId: Long,
    val componentName: String,
    val userSerial: Long,
    val position: Int,
)

data class DrawerWithApps(
    @Embedded val drawer: DrawerEntity,
    @Relation(parentColumn = "id", entityColumn = "drawerId") val apps: List<DrawerAppEntity>,
)

@Dao
abstract class DrawerDao {
    @Transaction
    @Query("SELECT * FROM drawer ORDER BY position")
    abstract fun observe(): Flow<List<DrawerWithApps>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM drawer")
    abstract suspend fun nextPosition(): Int

    @Insert abstract suspend fun insert(drawer: DrawerEntity): Long
    @Insert abstract suspend fun insertApps(apps: List<DrawerAppEntity>)
    @Query("UPDATE drawer SET label = :label WHERE id = :id") abstract suspend fun rename(id: Long, label: String)
    @Query("DELETE FROM drawer WHERE id = :id") abstract suspend fun delete(id: Long)
    @Query("UPDATE drawer SET position = :position WHERE id = :id") abstract suspend fun setPosition(id: Long, position: Int)
    @Query("DELETE FROM drawer_app WHERE userSerial = :userSerial AND substr(componentName, 1, length(:packageName) + 1) = :packageName || '/'")
    abstract suspend fun removePackage(packageName: String, userSerial: Long)
    @Query("SELECT * FROM drawer_app") abstract suspend fun allApps(): List<DrawerAppEntity>
    @Delete abstract suspend fun deleteApps(apps: List<DrawerAppEntity>)
    @Query("DELETE FROM drawer_app WHERE drawerId = :id") abstract suspend fun clearApps(id: Long)

    @Transaction
    open suspend fun create(label: String, apps: List<AppId>) {
        insertApps(toEntities(insert(DrawerEntity(label = label, position = nextPosition())), apps))
    }

    @Transaction
    open suspend fun prune(installed: Set<AppId>, userSerials: Set<Long>) {
        deleteApps(allApps().filter { row ->
            row.userSerial in userSerials &&
                ComponentName.unflattenFromString(row.componentName)?.let { AppId(it, row.userSerial) } !in installed
        })
    }

    @Transaction
    open suspend fun setApps(id: Long, apps: List<AppId>) {
        clearApps(id)
        insertApps(toEntities(id, apps))
    }

    @Transaction
    open suspend fun setOrder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setPosition(id, index) }
    }
}

@Database(entities = [DrawerEntity::class, DrawerAppEntity::class], version = 1, exportSchema = true)
abstract class SaffDatabase : RoomDatabase() {
    abstract fun drawerDao(): DrawerDao
}

private fun toEntities(drawerId: Long, apps: List<AppId>) =
    apps.mapIndexed { index, app -> DrawerAppEntity(drawerId, app.component.flattenToString(), app.userSerial, index) }

private fun DrawerWithApps.toContent() = DrawerContent(
    drawer.id,
    drawer.label,
    apps.sortedBy { it.position }.mapNotNull { row ->
        ComponentName.unflattenFromString(row.componentName)?.let { AppId(it, row.userSerial) }
    },
)

class RoomDrawersService(context: Context) : DrawersService {
    private val dao = Room.databaseBuilder(context, SaffDatabase::class.java, "saff.db").build().drawerDao()

    override fun drawers(): Flow<List<DrawerContent>> = dao.observe().map { rows -> rows.map { it.toContent() } }
    override suspend fun create(label: String, apps: List<AppId>) = dao.create(label, apps)
    override suspend fun rename(id: Long, label: String) = dao.rename(id, label)
    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun setApps(id: Long, apps: List<AppId>) = dao.setApps(id, apps)
    override suspend fun removePackage(packageName: String, userSerial: Long) = dao.removePackage(packageName, userSerial)
    override suspend fun prune(installed: Set<AppId>, userSerials: Set<Long>) = dao.prune(installed, userSerials)
    override suspend fun setOrder(ids: List<Long>) = dao.setOrder(ids)
}
