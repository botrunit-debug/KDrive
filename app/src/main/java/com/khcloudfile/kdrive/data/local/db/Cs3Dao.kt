package com.khcloudfile.kdrive.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface Cs3Dao {
    // Repositories
    @Query("SELECT * FROM cs3_repos ORDER BY addedAt DESC")
    fun observeRepos(): Flow<List<Cs3RepoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRepo(repo: Cs3RepoEntity)

    @Query("DELETE FROM cs3_repos WHERE repoUrl = :repoUrl")
    suspend fun deleteRepo(repoUrl: String)

    @Query("DELETE FROM cs3_repos WHERE repoUrl IN (:repoUrls)")
    suspend fun deleteRepos(repoUrls: List<String>)

    // Extensions / Providers
    @Query("SELECT * FROM cs3_extensions ORDER BY isBuiltIn DESC, installedAt DESC, name ASC")
    fun observeExtensions(): Flow<List<Cs3ExtensionEntity>>

    @Query("SELECT * FROM cs3_extensions ORDER BY isBuiltIn DESC, installedAt DESC, name ASC")
    suspend fun getAllExtensionsOnce(): List<Cs3ExtensionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtension(ext: Cs3ExtensionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtensions(exts: List<Cs3ExtensionEntity>)

    @Query("UPDATE cs3_extensions SET isEnabled = :enabled WHERE id = :id")
    suspend fun setExtensionEnabled(id: String, enabled: Boolean)

    @Query("UPDATE cs3_extensions SET isDownloaded = :downloaded, isEnabled = :enabled WHERE id = :id")
    suspend fun setExtensionDownloaded(id: String, downloaded: Boolean, enabled: Boolean)

    @Query("DELETE FROM cs3_extensions WHERE id = :id")
    suspend fun deleteExtension(id: String)

    @Query("DELETE FROM cs3_extensions WHERE repoUrl = :repoUrl")
    suspend fun deleteExtensionsByRepo(repoUrl: String)

    @Query("DELETE FROM cs3_extensions WHERE isBuiltIn = 1 OR repoUrl IN (:repoUrls)")
    suspend fun deleteBuiltInExtensions(repoUrls: List<String>)

    // Watchlist
    @Query("SELECT * FROM watch_watchlist ORDER BY addedAt DESC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM watch_watchlist WHERE id = :id)")
    suspend fun isInWatchlist(id: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchlist(item: WatchlistEntity)

    @Query("DELETE FROM watch_watchlist WHERE id = :id")
    suspend fun removeFromWatchlist(id: String)

    // Watch History
    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC LIMIT 100")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(item: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE id = :id")
    suspend fun deleteWatchHistoryItem(id: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()
}
