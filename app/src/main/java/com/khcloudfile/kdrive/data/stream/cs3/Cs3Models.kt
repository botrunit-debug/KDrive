package com.khcloudfile.kdrive.data.stream.cs3

import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import kotlinx.serialization.Serializable

enum class Cs3Category(val label: String, val isAdult: Boolean = false) {
    ALL("All"),
    MOVIES("Movies"),
    TV_SERIES("TV Series"),
    ANIME("Anime"),
    ASIAN_DRAMAS("Asian Dramas"),
    LIVESTREAMS("Livestreams"),
    MUSIC("Music"),
    AUDIO("Audio"),
    CARTOON("Cartoon"),
    TORRENT("Torrent"),
    DOCUMENTARY("Documentary"),
    VIDEO("Video"),
    AUDIOBOOK("Audiobook"),
    PODCAST("Podcast"),
    NSFW("NSFW", isAdult = true);

    companion object {
        fun visibleCategories(showNsfw: Boolean): List<Cs3Category> =
            entries.filter { showNsfw || !it.isAdult }

        fun fromTvType(raw: String): Cs3Category {
            val clean = raw.trim().lowercase()
            return when {
                clean.contains("nsfw") || clean.contains("adult") || clean.contains("xxx") -> NSFW
                clean.contains("anime") -> ANIME
                clean.contains("asian") || clean.contains("drama") || clean.contains("kdrama") -> ASIAN_DRAMAS
                clean.contains("live") || clean.contains("tv") && clean.contains("live") || clean.contains("iptv") -> LIVESTREAMS
                clean.contains("tvseries") || clean.contains("series") || clean.contains("show") -> TV_SERIES
                clean.contains("cartoon") || clean.contains("animation") -> CARTOON
                clean.contains("doc") -> DOCUMENTARY
                clean.contains("audiobook") -> AUDIOBOOK
                clean.contains("podcast") -> PODCAST
                clean.contains("music") -> MUSIC
                clean.contains("audio") -> AUDIO
                clean.contains("torrent") || clean.contains("magnet") -> TORRENT
                clean.contains("video") -> VIDEO
                else -> MOVIES
            }
        }
    }
}

enum class Cs3SourceBackend {
    ARCHIVE_ORG,
    IPTV_M3U,
    LIBRIVOX,
    RSS_FEED,
    HTML_SCRAPER,

    /** A real CloudStream 3 extension: a .cs3 DEX archive loaded by
     *  [Cs3PluginRuntime] and driven through its MainAPI. */
    CLOUDSTREAM_PLUGIN
}

@Serializable
data class Cs3PluginManifest(
    val id: String = "",
    val internalName: String = "",
    val name: String = "",
    val description: String = "",
    val version: Int = 1,
    val url: String = "",
    val baseUrl: String = "",
    val lang: String = "en",
    val tvTypes: List<String> = listOf("Movie", "TvSeries"),
    val iconUrl: String = "",
    val isNsfw: Boolean = false,
    val apiType: String = "HTML_SCRAPER",
    val m3uUrl: String = "",
    val rssUrl: String = "",
    val archiveCollection: String = "",
    val searchUrlTemplate: String = "",
    val homeUrl: String = "",
    val itemRegex: String = "",
    val linkRegex: String = "",
    val streamRegex: String = "",
    val defaultDownloaded: Boolean = true,
    val sizeBytes: Long = 7066L
)

@Serializable
data class Cs3RepoManifest(
    val name: String = "Custom CS3 Repository",
    val description: String = "",
    val manifestVersion: Int = 1,
    val pluginLists: List<String> = emptyList()
)

data class Cs3ProviderDescriptor(
    val id: String,
    val internalName: String,
    val name: String,
    val description: String,
    val repoUrl: String,
    val baseUrl: String,
    val language: String,
    val version: Int,
    val iconUrl: String,
    val categories: List<Cs3Category>,
    val isNsfw: Boolean,
    val isBuiltIn: Boolean,
    val isEnabled: Boolean,
    val isDownloaded: Boolean = true,
    val sizeBytes: Long = 7066L,
    val backend: Cs3SourceBackend,
    val manifest: Cs3PluginManifest
) {
    val flagEmoji: String
        get() = when (language.lowercase()) {
            "bn", "bd" -> "\uD83C\uDDE7\uD83C\uDDE9"
            "hi", "in", "ta", "te", "ml" -> "\uD83C\uDDEE\uD83C\uDDF3"
            "en-gb", "uk", "gb" -> "\uD83C\uDDEC\uD83C\uDDE7"
            "en", "us" -> "\uD83C\uDDFA\uD83C\uDDF8"
            "ja", "jp" -> "\uD83C\uDDEF\uD83C\uDDF5"
            "ko", "kr" -> "\uD83C\uDDF0\uD83C\uDDF7"
            "it" -> "\uD83C\uDDEE\uD83C\uDDF9"
            "es" -> "\uD83C\uDDEA\uD83C\uDDF8"
            "fr" -> "\uD83C\uDDEB\uD83C\uDDF7"
            else -> "\uD83C\uDF10"
        }

    val languageDisplayName: String
        get() = when (language.lowercase()) {
            "en", "us" -> "English"
            "en-gb", "uk", "gb" -> "English (UK)"
            "bn", "bd" -> "Bengali"
            "hi", "in" -> "Hindi"
            "ja", "jp" -> "Japanese"
            "ko", "kr" -> "Korean"
            "it" -> "Italian"
            "es" -> "Spanish"
            "fr" -> "French"
            "multi" -> "Multi"
            else -> language.replaceFirstChar { it.uppercase() }
        }

    val formattedSize: String
        get() = if (sizeBytes >= 1024 * 1024) {
            String.format(java.util.Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
        } else {
            String.format(java.util.Locale.US, "%.1f kB", (sizeBytes.coerceAtLeast(1024L)) / 1024.0)
        }
}

data class Cs3MediaItem(
    val id: String,
    val providerId: String,
    val providerName: String,
    val title: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val pageUrl: String = "",
    val directStreamUrl: String = "",
    val category: Cs3Category = Cs3Category.MOVIES,
    val year: String = "",
    val rating: String = "",
    val qualityBadge: String = "HD",
    val plot: String = "",
    val isNsfw: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
    val backend: Cs3SourceBackend? = null
)

data class Cs3HomeSection(
    val id: String,
    val title: String,
    val category: Cs3Category,
    val items: List<Cs3MediaItem>
)

data class Cs3MediaDetail(
    val item: Cs3MediaItem,
    val plot: String,
    val genres: List<String>,
    val episodes: List<Cs3Episode>,
    val directServers: List<Cs3ServerSource>,
    val isInWatchlist: Boolean = false
)
