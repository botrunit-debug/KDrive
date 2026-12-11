package com.khcloudfile.kdrive.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CloudFileEntity::class,
        FolderEntity::class,
        TransferEntity::class,
        ChatEntity::class,
        Cs3RepoEntity::class,
        Cs3ExtensionEntity::class,
        WatchlistEntity::class,
        WatchHistoryEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class KDriveDatabase : RoomDatabase() {
    abstract fun cloudFileDao(): CloudFileDao
    abstract fun folderDao(): FolderDao
    abstract fun transferDao(): TransferDao
    abstract fun chatDao(): ChatDao
    abstract fun cs3Dao(): Cs3Dao

    companion object {
        @Volatile
        private var INSTANCE: KDriveDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cloud_files ADD COLUMN isHiddenFromRecent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cloud_files ADD COLUMN isSecret INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cloud_files ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cloud_files ADD COLUMN deletedAt INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cloud_files_isDeleted ON cloud_files(isDeleted)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cloud_files_isSecret ON cloud_files(isSecret)")
                db.execSQL("ALTER TABLE folders ADD COLUMN hideFromRecent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transfers ADD COLUMN speedBytesPerSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transfers ADD COLUMN etaSeconds INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE transfers ADD COLUMN exportedUri TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chats (
                        chatId INTEGER NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL DEFAULT 'PRIVATE',
                        peerUserId INTEGER NOT NULL DEFAULT 0,
                        lastMessageId INTEGER NOT NULL DEFAULT 0,
                        lastMessagePreview TEXT NOT NULL DEFAULT '',
                        lastMessageDateSec INTEGER NOT NULL DEFAULT 0,
                        lastMessageOutgoing INTEGER NOT NULL DEFAULT 0,
                        unreadCount INTEGER NOT NULL DEFAULT 0,
                        avatarPath TEXT,
                        isOnline INTEGER NOT NULL DEFAULT 0,
                        statusText TEXT NOT NULL DEFAULT '',
                        isPinned INTEGER NOT NULL DEFAULT 0,
                        memberCount INTEGER NOT NULL DEFAULT 0,
                        phoneNumber TEXT NOT NULL DEFAULT '',
                        username TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chats_category ON chats(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chats_lastMessageDateSec ON chats(lastMessageDateSec)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN isMuted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN unreadMentionCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN lastReadOutboxMessageId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN linkedChatId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN isBot INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cs3_repos (
                        repoUrl TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        manifestVersion INTEGER NOT NULL DEFAULT 1,
                        addedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cs3_extensions (
                        id TEXT NOT NULL PRIMARY KEY,
                        internalName TEXT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        repoUrl TEXT NOT NULL DEFAULT 'builtin://kdrive',
                        baseUrl TEXT NOT NULL DEFAULT '',
                        language TEXT NOT NULL DEFAULT 'en',
                        version INTEGER NOT NULL DEFAULT 1,
                        iconUrl TEXT NOT NULL DEFAULT '',
                        categoriesCsv TEXT NOT NULL DEFAULT 'MOVIES',
                        isNsfw INTEGER NOT NULL DEFAULT 0,
                        isBuiltIn INTEGER NOT NULL DEFAULT 0,
                        isEnabled INTEGER NOT NULL DEFAULT 1,
                        manifestJson TEXT NOT NULL DEFAULT '',
                        installedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cs3_extensions_repoUrl ON cs3_extensions(repoUrl)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_cs3_extensions_isEnabled ON cs3_extensions(isEnabled)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watch_watchlist (
                        id TEXT NOT NULL PRIMARY KEY,
                        providerId TEXT NOT NULL,
                        providerName TEXT NOT NULL DEFAULT '',
                        title TEXT NOT NULL,
                        posterUrl TEXT NOT NULL DEFAULT '',
                        backdropUrl TEXT NOT NULL DEFAULT '',
                        pageUrl TEXT NOT NULL DEFAULT '',
                        directStreamUrl TEXT NOT NULL DEFAULT '',
                        category TEXT NOT NULL DEFAULT 'MOVIES',
                        year TEXT NOT NULL DEFAULT '',
                        rating TEXT NOT NULL DEFAULT '',
                        plot TEXT NOT NULL DEFAULT '',
                        isNsfw INTEGER NOT NULL DEFAULT 0,
                        addedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_watch_watchlist_addedAt ON watch_watchlist(addedAt)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watch_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        providerId TEXT NOT NULL,
                        providerName TEXT NOT NULL DEFAULT '',
                        title TEXT NOT NULL,
                        posterUrl TEXT NOT NULL DEFAULT '',
                        pageUrl TEXT NOT NULL DEFAULT '',
                        streamUrl TEXT NOT NULL DEFAULT '',
                        category TEXT NOT NULL DEFAULT 'MOVIES',
                        episodeTitle TEXT NOT NULL DEFAULT '',
                        lastPositionMs INTEGER NOT NULL DEFAULT 0,
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        isNsfw INTEGER NOT NULL DEFAULT 0,
                        watchedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_watch_history_watchedAt ON watch_history(watchedAt)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cs3_extensions ADD COLUMN isDownloaded INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE cs3_extensions ADD COLUMN sizeBytes INTEGER NOT NULL DEFAULT 7066")
            }
        }

        fun getInstance(context: Context): KDriveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KDriveDatabase::class.java,
                    "kdrive_index.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
