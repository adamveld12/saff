package com.vdhsn.saff.launcher

import android.content.ComponentName
import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Index
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Entity(tableName = "drawer", indices = [Index(value = ["label"], unique = true)])
data class DrawerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val label: String,
    val position: Int,
    @ColumnInfo(defaultValue = "COLUMNS") val layout: DrawerLayout = DrawerLayout.COLUMNS,
    @ColumnInfo(defaultValue = "0") val pinned: Boolean = false,
    @ColumnInfo(defaultValue = "1") val showLabels: Boolean = true,
    @ColumnInfo(defaultValue = "0") val widgetsAbove: Boolean = false,
    /** The quick app as "component|userSerial". */
    @ColumnInfo(name = "quick_app") val quickApp: String? = null,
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

@Entity(
    tableName = "drawer_widget",
    foreignKeys = [ForeignKey(DrawerEntity::class, ["id"], ["drawerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("drawerId")],
)
data class DrawerWidgetEntity(
    @PrimaryKey val appWidgetId: Int,
    val drawerId: Long,
    /** The provider's flattened component name; its package says when the widget goes away. */
    val provider: String,
    val position: Int,
    val rows: Int,
)

data class DrawerWithApps(
    @Embedded val drawer: DrawerEntity,
    @Relation(parentColumn = "id", entityColumn = "drawerId") val apps: List<DrawerAppEntity>,
    @Relation(parentColumn = "id", entityColumn = "drawerId") val widgets: List<DrawerWidgetEntity>,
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
    @Query("UPDATE drawer SET layout = :layout WHERE id = :id") abstract suspend fun setLayout(id: Long, layout: DrawerLayout)
    @Query("UPDATE drawer SET pinned = :pinned WHERE id = :id") abstract suspend fun setPinned(id: Long, pinned: Boolean)
    @Query("UPDATE drawer SET quick_app = :app WHERE id = :id AND (:app IS NULL OR :app IN (SELECT componentName || '|' || userSerial FROM drawer_app WHERE drawerId = :id))")
    abstract suspend fun setQuickApp(id: Long, app: String?)
    @Query("UPDATE drawer SET quick_app = NULL WHERE substr(quick_app, 1, length(:packageName) + 1) = :packageName || '/' AND substr(quick_app, instr(quick_app, '|') + 1) = CAST(:userSerial AS TEXT)")
    abstract suspend fun clearQuickApp(packageName: String, userSerial: Long)
    @Query("UPDATE drawer SET quick_app = NULL WHERE id = :id AND quick_app NOT IN (SELECT componentName || '|' || userSerial FROM drawer_app WHERE drawerId = :id)")
    abstract suspend fun clearQuickAppIfAbsent(id: Long)
    @Query("UPDATE drawer SET showLabels = :show WHERE id = :id") abstract suspend fun setShowLabels(id: Long, show: Boolean)
    @Query("UPDATE drawer SET position = :position WHERE id = :id") abstract suspend fun setPosition(id: Long, position: Int)
    @Query("DELETE FROM drawer_app WHERE userSerial = :userSerial AND substr(componentName, 1, length(:packageName) + 1) = :packageName || '/'")
    abstract suspend fun removePackage(packageName: String, userSerial: Long)
    @Query("DELETE FROM drawer_app WHERE drawerId = :id") abstract suspend fun clearApps(id: Long)
    @Insert abstract suspend fun insertWidgets(widgets: List<DrawerWidgetEntity>)
    @Query("DELETE FROM drawer_widget WHERE drawerId = :id") abstract suspend fun clearWidgets(id: Long)
    @Query("UPDATE drawer SET widgetsAbove = :above WHERE id = :id") abstract suspend fun setWidgetsAbove(id: Long, above: Boolean)
    @Query("SELECT appWidgetId FROM drawer_widget WHERE substr(provider, 1, length(:packageName) + 1) = :packageName || '/'")
    abstract suspend fun widgetIdsOf(packageName: String): List<Int>
    @Query("DELETE FROM drawer_widget WHERE appWidgetId IN (:ids)") abstract suspend fun deleteWidgets(ids: List<Int>)

    @Transaction
    open suspend fun uninstall(packageName: String, userSerial: Long) {
        clearQuickApp(packageName, userSerial)
        removePackage(packageName, userSerial)
    }

    @Transaction
    open suspend fun setWidgets(id: Long, widgets: List<DrawerWidget>) {
        clearWidgets(id)
        insertWidgets(widgets.mapIndexed { index, w -> DrawerWidgetEntity(w.id, id, w.provider.flattenToString(), index, w.rows) })
    }

    @Transaction
    open suspend fun removeWidgetsOf(packageName: String) = widgetIdsOf(packageName).also { deleteWidgets(it) }

    @Transaction
    open suspend fun create(label: String, apps: List<AppId>) {
        insertApps(toEntities(insert(DrawerEntity(label = label, position = nextPosition())), apps))
    }

    @Transaction
    open suspend fun setApps(id: Long, apps: List<AppId>) {
        clearApps(id)
        insertApps(toEntities(id, apps))
        clearQuickAppIfAbsent(id)
    }

    @Transaction
    open suspend fun setOrder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setPosition(id, index) }
    }
}

@Entity(tableName = "chat")
data class ChatEntity(
    @PrimaryKey val id: Long,
    val startedAt: Long,
    val title: String,
    val messageCount: Int,
    @ColumnInfo(defaultValue = "0") val lastMessageAt: Long,
    /** The transcript as a JSON array, see [messagesJson]. */
    val messages: String,
)

@Dao
abstract class ChatDao {
    @Query("SELECT id, startedAt, title, messageCount, lastMessageAt FROM chat ORDER BY startedAt DESC")
    abstract fun observe(): Flow<List<ChatSummary>>

    @Query("SELECT messages FROM chat WHERE id = :id") abstract suspend fun messages(id: Long): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsert(chat: ChatEntity)
    @Query("DELETE FROM chat WHERE id = :id") abstract suspend fun delete(id: Long)
    @Query("DELETE FROM chat") abstract suspend fun deleteAll()
    @Query("DELETE FROM chat WHERE id NOT IN (SELECT id FROM chat ORDER BY startedAt DESC LIMIT :keep)") abstract suspend fun keepNewest(keep: Int)

    @Transaction
    open suspend fun save(chat: ChatEntity, keep: Int?) {
        upsert(chat)
        if (keep != null) keepNewest(keep)
    }
}

@Database(
    entities = [DrawerEntity::class, DrawerAppEntity::class, DrawerWidgetEntity::class, ChatEntity::class], version = 9, exportSchema = true,
    autoMigrations = [AutoMigration(from = 6, to = 7)],
)
abstract class SaffDatabase : RoomDatabase() {
    abstract fun drawerDao(): DrawerDao
    abstract fun chatDao(): ChatDao
}

fun saffDatabase(context: Context) =
    Room.databaseBuilder(context, SaffDatabase::class.java, "saff.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_7_8, MIGRATION_8_9).build()

/** v9: drawers can have a quick app, none by default. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE drawer ADD COLUMN quick_app TEXT")
    }
}

/** v8: saved chats remember when their last message came; existing chats take their start. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE chat ADD COLUMN lastMessageAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE chat SET lastMessageAt = startedAt")
    }
}

/** v6: drawers show app labels, by default. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE drawer ADD COLUMN showLabels INTEGER NOT NULL DEFAULT 1")
    }
}

/** v5: saved assistant chats. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `chat` (`id` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `title` TEXT NOT NULL, `messageCount` INTEGER NOT NULL, `messages` TEXT NOT NULL, PRIMARY KEY(`id`))")
    }
}

/** v4: drawers can be pinned open, not by default. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE drawer ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
    }
}

/** v3: drawers get a layout, COLUMNS by default. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE drawer ADD COLUMN layout TEXT NOT NULL DEFAULT 'COLUMNS'")
    }
}

/** v2: drawer labels are unique, ignoring case. Duplicates get " 2", " 3"… appended first. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val rows = db.query("SELECT id, label FROM drawer ORDER BY id").use { c ->
            generateSequence { if (c.moveToNext()) c.getLong(0) to c.getString(1) else null }.toList()
        }
        val taken = HashSet<String>()
        for ((id, label) in rows) {
            var unique = label
            var n = 2
            while (!taken.add(unique.lowercase())) unique = "$label ${n++}"
            if (unique != label) db.execSQL("UPDATE drawer SET label = ? WHERE id = ?", arrayOf(unique, id))
        }
        // Rebuild both tables: dropping the parent alone would cascade-delete the drawer apps.
        db.execSQL("CREATE TABLE drawer_app_bak AS SELECT * FROM drawer_app")
        db.execSQL("DROP TABLE drawer_app")
        db.execSQL("CREATE TABLE drawer_new (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `label` TEXT NOT NULL COLLATE NOCASE, `position` INTEGER NOT NULL)")
        db.execSQL("INSERT INTO drawer_new SELECT id, label, position FROM drawer")
        db.execSQL("DROP TABLE drawer")
        db.execSQL("ALTER TABLE drawer_new RENAME TO drawer")
        db.execSQL("CREATE UNIQUE INDEX `index_drawer_label` ON `drawer` (`label`)")
        db.execSQL(
            "CREATE TABLE `drawer_app` (`drawerId` INTEGER NOT NULL, `componentName` TEXT NOT NULL, `userSerial` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                "PRIMARY KEY(`drawerId`, `componentName`, `userSerial`), FOREIGN KEY(`drawerId`) REFERENCES `drawer`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("INSERT INTO drawer_app SELECT * FROM drawer_app_bak")
        db.execSQL("DROP TABLE drawer_app_bak")
    }
}

private fun toEntities(drawerId: Long, apps: List<AppId>) =
    apps.mapIndexed { index, app -> DrawerAppEntity(drawerId, app.component.flattenToString(), app.userSerial, index) }

private fun DrawerWithApps.toContent() = DrawerContent(
    drawer.id,
    drawer.label,
    apps.sortedBy { it.position }.mapNotNull { row ->
        ComponentName.unflattenFromString(row.componentName)?.let { AppId(it, row.userSerial) }
    },
    drawer.layout,
    drawer.pinned,
    drawer.showLabels,
    widgets.sortedBy { it.position }.mapNotNull { row ->
        ComponentName.unflattenFromString(row.provider)?.let { DrawerWidget(row.appWidgetId, it, row.rows) }
    },
    drawer.widgetsAbove,
    drawer.quickApp?.let { s -> ComponentName.unflattenFromString(s.substringBeforeLast('|'))?.let { AppId(it, s.substringAfterLast('|').toLongOrNull() ?: return@let null) } },
)

class RoomDrawersService(database: SaffDatabase) : DrawersService {
    private val dao = database.drawerDao()

    override fun drawers(): Flow<List<DrawerContent>> = dao.observe().map { rows -> rows.map { it.toContent() } }
    override suspend fun current() = try { drawers().first() } catch (_: SQLiteException) { null }

    private suspend fun save(block: suspend () -> Unit) = try { block(); true } catch (_: SQLiteException) { false }

    override suspend fun create(label: String, apps: List<AppId>) = try {
        dao.create(label, apps)
        SaveResult.Saved
    } catch (_: SQLiteConstraintException) {
        SaveResult.Conflict
    } catch (_: SQLiteException) {
        SaveResult.Failed
    }
    override suspend fun rename(id: Long, label: String) = try {
        dao.rename(id, label)
        SaveResult.Saved
    } catch (_: SQLiteConstraintException) {
        SaveResult.Conflict
    } catch (_: SQLiteException) {
        SaveResult.Failed
    }
    override suspend fun delete(id: Long) = save { dao.delete(id) }
    override suspend fun setLayout(id: Long, layout: DrawerLayout) = save { dao.setLayout(id, layout) }
    override suspend fun setPinned(id: Long, pinned: Boolean) = save { dao.setPinned(id, pinned) }
    override suspend fun setQuickApp(id: Long, app: AppId?) = save { dao.setQuickApp(id, app?.let { "${it.component.flattenToString()}|${it.userSerial}" }) }
    override suspend fun setShowLabels(id: Long, show: Boolean) = save { dao.setShowLabels(id, show) }
    override suspend fun setApps(id: Long, apps: List<AppId>) = save { dao.setApps(id, apps) }
    override suspend fun setWidgets(id: Long, widgets: List<DrawerWidget>) = save { dao.setWidgets(id, widgets) }
    override suspend fun setWidgetsAbove(id: Long, above: Boolean) = save { dao.setWidgetsAbove(id, above) }
    override suspend fun removeWidgetsOf(packageName: String) = try { dao.removeWidgetsOf(packageName) } catch (_: SQLiteException) { null }
    override suspend fun removePackage(packageName: String, userSerial: Long) = save { dao.uninstall(packageName, userSerial) }
    override suspend fun setOrder(ids: List<Long>) = save { dao.setOrder(ids) }
}

class RoomChatHistoryService(database: SaffDatabase) : ChatHistoryService {
    private val dao = database.chatDao()

    override fun chats(): Flow<List<ChatSummary>> = dao.observe()
    override suspend fun load(id: Long) = try { dao.messages(id)?.let(::messagesOf) } catch (_: SQLiteException) { null } catch (_: org.json.JSONException) { null }
    override suspend fun save(chat: SavedChat, limit: Int?) = write { dao.save(ChatEntity(chat.id, chat.startedAt, chat.title, messageCount(chat.messages), chat.lastMessageAt, messagesJson(chat.messages)), limit) }
    override suspend fun delete(id: Long) = write { dao.delete(id) }
    override suspend fun clear() = write { dao.deleteAll() }

    private suspend fun write(block: suspend () -> Unit) = try { block(); true } catch (_: SQLiteException) { false }
}
