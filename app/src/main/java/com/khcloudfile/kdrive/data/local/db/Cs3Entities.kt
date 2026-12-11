package com.khcloudfile.kdrive.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cs3_repos")
data class Cs3RepoEntity(
    @PrimaryKey val repoUrl: String,
    val name: String,
    val description: String = "",
    val manifestVersion: Int = 1,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cs3_extensions",
    indices = [Index(value = ["repoUrl"]), Index(value = ["isEnabled"])]
)
data class Cs3ExtensionEntity(
    @PrimaryKey val id: String,
    val internalName: String,
    val name: String,
    val description: String = "",
    val repoUrl: String = "builtin://kdrive",
    val baseUrl: String = "",
    val language: String = "en",
    val version: Int = 1,
    val iconUrl: String = "",
    val categoriesCsv: String = "MOVIES",
    val isNsfw: Boolean = false,
    val isBuiltIn: Boolean = false,
    val isEnabled: Boolean = true,
    val isDownloaded: Boolean = true,
    val sizeBytes: Long = 7066L,
    val manifestJson: String = "",
    val installedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_watchlist",
    indices = [Index(value = ["addedAt"])]
)
data class WatchlistEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val providerName: String = "",
    val title: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val pageUrl: String = "",
    val directStreamUrl: String = "",
    val category: String = "MOVIES",
    val year: String = "",
    val rating: String = "",
    val plot: String = "",
    val isNsfw: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_history",
    indices = [Index(value = ["watchedAt"])]
)
data class WatchHistoryEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val providerName: String = "",
    val title: String,
    val posterUrl: String = "",
    val pageUrl: String = "",
    val streamUrl: String = "",
    val category: String = "MOVIES",
    val episodeTitle: String = "",
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isNsfw: Boolean = false,
    val watchedAt: Long = System.currentTimeMillis()
)
