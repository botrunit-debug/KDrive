package com.khcloudfile.kdrive.data.stream.cs3

import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.Cs3Dao
import com.khcloudfile.kdrive.data.local.db.WatchHistoryEntity
import com.khcloudfile.kdrive.data.local.db.WatchlistEntity
import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ResolvedPlayback
import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import com.khcloudfile.kdrive.data.stream.Cs3StreamEngine
import com.khcloudfile.kdrive.data.stream.VideoQualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class Cs3FeedResult(
    val heroItems: List<Cs3MediaItem>,
    val sections: List<Cs3HomeSection>
)

class Cs3CatalogRepository(
    private val cs3Dao: Cs3Dao,
    private val pluginManager: Cs3PluginManager,
    private val extractorRegistry: Cs3ExtractorRegistry,
    private val streamEngine: Cs3StreamEngine,
    private val pluginBridge: Cs3PluginBridge
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val feedCache = ConcurrentHashMap<String, Cs3FeedResult>()

    private suspend fun providerFor(item: Cs3MediaItem): Cs3ProviderDescriptor? =
        pluginManager.allProvidersFlow.value.firstOrNull { it.id == item.providerId }
            ?: pluginManager.getProvidersOnce().firstOrNull { it.id == item.providerId }

    val watchlistFlow: Flow<List<WatchlistEntity>> = cs3Dao.observeWatchlist()
    val watchHistoryFlow: Flow<List<WatchHistoryEntity>> = cs3Dao.observeWatchHistory()

    suspend fun loadHomeFeed(
        provider: Cs3ProviderDescriptor,
        category: Cs3Category,
        includeNsfw: Boolean,
        forceRefresh: Boolean = false
    ): Result<Cs3FeedResult> = withContext(Dispatchers.IO) {
        if (category.isAdult && !includeNsfw) {
            return@withContext Result.success(Cs3FeedResult(emptyList(), emptyList()))
        }
        val cacheKey = "${provider.id}_${category.name}_$includeNsfw"
        if (!forceRefresh) {
            feedCache[cacheKey]?.let { cached ->
                if (cached.sections.isNotEmpty() || cached.heroItems.isNotEmpty()) {
                    return@withContext Result.success(cached)
                }
            }
        }

        runCatching {
            val result = when (provider.backend) {
                Cs3SourceBackend.CLOUDSTREAM_PLUGIN -> {
                    pluginManager.ensurePluginInstalled(provider.id)
                    pluginBridge.homeFeed(provider, category, includeNsfw)
                }
                Cs3SourceBackend.IPTV_M3U -> loadIptvFeed(provider, category)
                Cs3SourceBackend.LIBRIVOX -> loadLibriVoxAndAudioFeed(provider, category)
                Cs3SourceBackend.RSS_FEED -> loadRssFeed(provider, category)
                Cs3SourceBackend.HTML_SCRAPER -> loadHtmlScraperFeed(provider, category)
                Cs3SourceBackend.ARCHIVE_ORG -> loadArchiveFeed(provider, category, includeNsfw)
            }
            val filteredHero = result.heroItems.filter { includeNsfw || !it.isNsfw }.take(8)
            val filteredSections = result.sections.mapNotNull { sec ->
                val safeItems = sec.items.filter { includeNsfw || !it.isNsfw }
                if (safeItems.isEmpty()) null else sec.copy(items = safeItems)
            }
            val finalResult = Cs3FeedResult(filteredHero, filteredSections)
            if (finalResult.sections.isNotEmpty() || finalResult.heroItems.isNotEmpty()) {
                feedCache[cacheKey] = finalResult
            }
            finalResult
        }
    }

    suspend fun globalSearch(
        query: String,
        includeNsfw: Boolean
    ): List<Cs3MediaItem> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()
        val providers = pluginManager.enabledProvidersFlow.value
            .filter { includeNsfw || !it.isNsfw }
            .take(8)

        coroutineScope {
            providers.map { provider ->
                async {
                    runCatching {
                        searchSingleProvider(provider, cleanQuery, includeNsfw)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }.distinctBy { "${it.providerId}:${it.id}" }
    }

    suspend fun loadMediaDetail(item: Cs3MediaItem): Result<Cs3MediaDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val isSaved = cs3Dao.isInWatchlist(item.id)
            val provider = providerFor(item)
            if (provider?.backend == Cs3SourceBackend.CLOUDSTREAM_PLUGIN) {
                pluginManager.ensurePluginInstalled(provider.id)
                return@runCatching pluginBridge.loadDetail(provider, item)
                    .copy(isInWatchlist = isSaved)
            }
            val episodes = when {
                item.directStreamUrl.isNotBlank() -> {
                    listOf(
                        Cs3Episode(
                            id = "${item.id}_ep1",
                            title = item.title,
                            episodeNumber = 1,
                            networkUrl = item.directStreamUrl,
                            servers = listOf(
                                Cs3ServerSource(
                                    id = "direct_primary",
                                    name = "${item.providerName} · ${item.qualityBadge}",
                                    streamUrl = item.directStreamUrl,
                                    quality = item.qualityBadge,
                                    isHls = item.directStreamUrl.contains(".m3u8", ignoreCase = true),
                                    headers = item.headers
                                )
                            )
                        )
                    )
                }
                item.pageUrl.contains("archive.org/details/", ignoreCase = true) -> {
                    fetchArchiveEpisodes(item)
                }
                item.pageUrl.contains("librivox.org", ignoreCase = true) -> {
                    fetchLibriVoxEpisodes(item)
                }
                item.pageUrl.startsWith("http") -> {
                    val servers = extractorRegistry.extractLinks(item.pageUrl, item.headers["Referer"])
                    if (servers.isNotEmpty()) {
                        listOf(
                            Cs3Episode(
                                id = "${item.id}_ep1",
                                title = item.title,
                                episodeNumber = 1,
                                networkUrl = servers.first().streamUrl,
                                servers = servers
                            )
                        )
                    } else {
                        listOf(
                            Cs3Episode(
                                id = "${item.id}_ep1",
                                title = item.title,
                                episodeNumber = 1,
                                networkUrl = item.pageUrl,
                                servers = emptyList()
                            )
                        )
                    }
                }
                else -> emptyList()
            }

            Cs3MediaDetail(
                item = item,
                plot = item.plot.ifBlank { "${item.title} · Streamed via ${item.providerName} CS3 Engine" },
                genres = listOfNotNull(item.category.label, item.year.takeIf { it.isNotBlank() }, item.providerName),
                episodes = episodes,
                directServers = episodes.firstOrNull()?.servers.orEmpty(),
                isInWatchlist = isSaved
            )
        }
    }

    suspend fun resolveEpisodePlayback(
        episode: Cs3Episode,
        item: Cs3MediaItem
    ): Result<Cs3ResolvedPlayback> = withContext(Dispatchers.IO) {
        runCatching {
            val preServers = episode.servers
            val resolvedServers = if (preServers.isNotEmpty() && preServers.first().streamUrl.isNotBlank()) {
                val first = preServers.first().streamUrl
                if (first.contains(".m3u8", ignoreCase = true)) {
                    val hlsResolved = streamEngine.resolveNetworkOrCs3Url(first, episode.title).getOrNull()
                    val combined = (hlsResolved?.servers.orEmpty() + preServers).distinctBy { it.streamUrl }
                    combined
                } else {
                    preServers
                }
            } else if (providerFor(item)?.backend == Cs3SourceBackend.CLOUDSTREAM_PLUGIN) {
                val provider = providerFor(item)
                val dataUrl = episode.networkUrl?.takeIf { it.isNotBlank() } ?: item.pageUrl
                if (provider == null) emptyList()
                else {
                    pluginManager.ensurePluginInstalled(provider.id)
                    pluginBridge.loadServers(
                        providerId = provider.id,
                        dataUrl = dataUrl,
                        referer = item.headers["Referer"] ?: item.pageUrl
                    )
                }
            } else {
                val urlToScrape = episode.networkUrl?.takeIf { it.isNotBlank() } ?: item.pageUrl
                extractorRegistry.extractLinks(urlToScrape, item.headers["Referer"] ?: item.pageUrl)
            }

            require(resolvedServers.isNotEmpty()) {
                "No playable stream links extracted for ${episode.title}"
            }

            val primary = resolvedServers.first()
            Cs3ResolvedPlayback(
                episodeTitle = episode.title,
                activeUrl = primary.streamUrl,
                mimeType = streamEngine.inferStreamMimeType(primary.streamUrl),
                headers = primary.headers.ifEmpty { item.headers },
                servers = resolvedServers,
                qualityVariants = VideoQualityOption.entries
            )
        }
    }

    suspend fun toggleWatchlist(item: Cs3MediaItem): Boolean {
        val exists = cs3Dao.isInWatchlist(item.id)
        if (exists) {
            cs3Dao.removeFromWatchlist(item.id)
            return false
        } else {
            cs3Dao.upsertWatchlist(
                WatchlistEntity(
                    id = item.id,
                    providerId = item.providerId,
                    providerName = item.providerName,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    backdropUrl = item.backdropUrl,
                    pageUrl = item.pageUrl,
                    directStreamUrl = item.directStreamUrl,
                    category = item.category.name,
                    year = item.year,
                    rating = item.rating,
                    plot = item.plot,
                    isNsfw = item.isNsfw,
                    addedAt = System.currentTimeMillis()
                )
            )
            return true
        }
    }

    suspend fun removeFromWatchlist(id: String) {
        cs3Dao.removeFromWatchlist(id)
    }

    suspend fun recordWatchHistory(
        item: Cs3MediaItem,
        episodeTitle: String,
        streamUrl: String,
        positionMs: Long = 0L,
        durationMs: Long = 0L
    ) {
        cs3Dao.upsertWatchHistory(
            WatchHistoryEntity(
                id = "${item.providerId}_${item.id}",
                providerId = item.providerId,
                providerName = item.providerName,
                title = item.title,
                posterUrl = item.posterUrl,
                pageUrl = item.pageUrl,
                streamUrl = streamUrl,
                category = item.category.name,
                episodeTitle = episodeTitle,
                lastPositionMs = positionMs,
                durationMs = durationMs,
                isNsfw = item.isNsfw,
                watchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistoryItem(id: String) = cs3Dao.deleteWatchHistoryItem(id)
    suspend fun clearWatchHistory() = cs3Dao.clearWatchHistory()

    fun toPlayerEntity(
        item: Cs3MediaItem,
        episode: Cs3Episode,
        resolved: Cs3ResolvedPlayback
    ): CloudFileEntity {
        val urlExt = resolved.activeUrl
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('.', "")
            .lowercase()
        val knownExts = setOf(
            "mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "ts",
            "mp3", "m4a", "ogg", "flac", "aac", "wav", "opus",
            "m3u8", "pdf", "zip", "rar", "7z", "epub", "txt", "srt"
        )
        val isAudioCategory = item.category in setOf(
            Cs3Category.MUSIC,
            Cs3Category.AUDIO,
            Cs3Category.AUDIOBOOK,
            Cs3Category.PODCAST
        )
        val guessedExt = when {
            urlExt in knownExts -> urlExt
            isAudioCategory -> "mp3"
            resolved.activeUrl.contains(".m3u8", true) -> "m3u8"
            else -> "mp4"
        }
        val rawTitle = if (episode.title.equals(item.title, ignoreCase = true) || episode.title.isBlank()) {
            item.title
        } else {
            "${item.title} - ${episode.title}"
        }
        val cleanTitle = rawTitle
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(120)
            .ifBlank { "watch_media" }
        val fileName = if (cleanTitle.endsWith(".$guessedExt", ignoreCase = true)) {
            cleanTitle
        } else {
            "$cleanTitle.$guessedExt"
        }
        val inferredMime = when {
            !resolved.mimeType.isNullOrBlank() -> resolved.mimeType
            guessedExt == "m3u8" -> "application/x-mpegURL"
            else -> Formatters.guessMimeType(
                fileName,
                if (isAudioCategory) "audio/mpeg" else "video/mp4"
            )
        }
        val category = when {
            guessedExt == "m3u8" -> FileCategory.VIDEO
            isAudioCategory -> FileCategory.AUDIO
            else -> Formatters.categorizeFile(fileName, inferredMime)
        }
        val now = System.currentTimeMillis()
        return CloudFileEntity(
            id = "cs3_${item.providerId}_${episode.id}",
            telegramChatId = 0L,
            telegramMessageId = 0L,
            telegramFileId = 0,
            remoteFileId = resolved.activeUrl,
            name = fileName,
            mimeType = inferredMime,
            sizeBytes = 0L,
            category = category.name,
            createdAt = now,
            updatedAt = now,
            thumbnailPath = item.posterUrl.takeIf { it.isNotBlank() }
        )
    }

    // --- Backend Scrapers ---

    private fun loadArchiveFeed(
        provider: Cs3ProviderDescriptor,
        category: Cs3Category,
        includeNsfw: Boolean
    ): Cs3FeedResult {
        val sections = mutableListOf<Cs3HomeSection>()
        val primaryCat = provider.categories.firstOrNull { it != Cs3Category.ALL } ?: Cs3Category.MOVIES
        val queriesForCategory = when (category) {
            Cs3Category.ALL -> when (primaryCat) {
                Cs3Category.ANIME, Cs3Category.CARTOON -> listOf(
                    "${provider.name} · Anime & Animation" to ("animationandcartoons" to Cs3Category.ANIME),
                    "Featured Cinema" to ("feature_films" to Cs3Category.MOVIES),
                    "TV & Classic Series" to ("television" to Cs3Category.TV_SERIES)
                )
                Cs3Category.MUSIC, Cs3Category.AUDIO, Cs3Category.AUDIOBOOK, Cs3Category.PODCAST -> listOf(
                    "${provider.name} · Audio & Music" to (provider.manifest.archiveCollection.ifBlank { "audio_music" } to primaryCat),
                    "Free Audiobooks" to ("librivoxaudio" to Cs3Category.AUDIOBOOK),
                    "Podcasts & Radio" to ("podcasts" to Cs3Category.PODCAST)
                )
                Cs3Category.DOCUMENTARY -> listOf(
                    "${provider.name} · Documentaries" to ("documentary_films" to Cs3Category.DOCUMENTARY),
                    "Science & Nature" to ("prelinger" to Cs3Category.DOCUMENTARY),
                    "Featured Cinema" to ("feature_films" to Cs3Category.MOVIES)
                )
                else -> listOf(
                    "Trending on ${provider.name}" to (provider.manifest.archiveCollection.ifBlank { "feature_films" } to Cs3Category.MOVIES),
                    "TV & Classic Series" to ("television" to Cs3Category.TV_SERIES),
                    "Documentaries" to ("documentary_films" to Cs3Category.DOCUMENTARY),
                    "Anime & Cartoons" to ("animationandcartoons" to Cs3Category.ANIME)
                )
            }
            Cs3Category.MOVIES -> listOf(
                "Featured Movies" to ("feature_films" to Cs3Category.MOVIES),
                "Sci-Fi & Thrillers" to ("SciFi_Horror" to Cs3Category.MOVIES),
                "Classic Cinema" to ("moviesandfilms" to Cs3Category.MOVIES)
            )
            Cs3Category.TV_SERIES -> listOf(
                "Classic TV Series" to ("television" to Cs3Category.TV_SERIES),
                "Serials & Episodics" to ("classic_tv" to Cs3Category.TV_SERIES)
            )
            Cs3Category.ANIME -> listOf(
                "Anime & OVA Vault" to ("anime" to Cs3Category.ANIME),
                "Animated Classics" to ("animationandcartoons" to Cs3Category.CARTOON)
            )
            Cs3Category.ASIAN_DRAMAS -> listOf(
                "Asian Cinema & Dramas" to ("asian_cinema OR korean OR japanese" to Cs3Category.ASIAN_DRAMAS)
            )
            Cs3Category.CARTOON -> listOf(
                "Cartoons & Animation" to ("animationandcartoons" to Cs3Category.CARTOON)
            )
            Cs3Category.DOCUMENTARY -> listOf(
                "Documentaries & History" to ("documentary_films" to Cs3Category.DOCUMENTARY),
                "Science & Nature" to ("prelinger" to Cs3Category.DOCUMENTARY)
            )
            Cs3Category.TORRENT -> listOf(
                "Open BitTorrent Releases" to ("moviesandfilms" to Cs3Category.TORRENT)
            )
            Cs3Category.VIDEO -> listOf(
                "Open Video Shorts & Clips" to ("opensource_movies" to Cs3Category.VIDEO)
            )
            Cs3Category.MUSIC -> listOf(
                "Live Concerts & Music" to ("audio_music" to Cs3Category.MUSIC)
            )
            Cs3Category.AUDIO -> listOf(
                "Open Audio Library" to ("opensource_audio" to Cs3Category.AUDIO)
            )
            Cs3Category.AUDIOBOOK -> listOf(
                "Free Audiobooks" to ("librivoxaudio" to Cs3Category.AUDIOBOOK)
            )
            Cs3Category.PODCAST -> listOf(
                "Podcasts & Radio" to ("podcasts" to Cs3Category.PODCAST)
            )
            Cs3Category.LIVESTREAMS -> listOf(
                "Live Event Archives" to ("etree" to Cs3Category.LIVESTREAMS)
            )
            Cs3Category.NSFW -> if (includeNsfw) {
                listOf("Mature Archive" to ("adult" to Cs3Category.NSFW))
            } else {
                emptyList()
            }
        }

        queriesForCategory.forEachIndexed { idx, (secTitle, pair) ->
            val (collectionOrQuery, secCategory) = pair
            val items = queryArchiveOrg(
                provider = provider,
                collectionOrQuery = collectionOrQuery,
                category = secCategory,
                rows = if (idx == 0) 14 else 12
            )
            if (items.isNotEmpty()) {
                sections.add(
                    Cs3HomeSection(
                        id = "${provider.id}_sec_$idx",
                        title = secTitle,
                        category = secCategory,
                        items = items
                    )
                )
            }
        }
        val hero = sections.firstOrNull()?.items?.take(6).orEmpty()
        return Cs3FeedResult(hero, sections)
    }

    private fun queryArchiveOrg(
        provider: Cs3ProviderDescriptor,
        collectionOrQuery: String,
        category: Cs3Category,
        rows: Int = 14,
        isKeywordSearch: Boolean = false
    ): List<Cs3MediaItem> {
        val mediatype = when (category) {
            Cs3Category.MUSIC, Cs3Category.AUDIO, Cs3Category.AUDIOBOOK, Cs3Category.PODCAST -> "audio"
            else -> "movies"
        }
        val rawQ = if (isKeywordSearch) {
            "(${collectionOrQuery}) AND mediatype:(movies OR audio)"
        } else if (collectionOrQuery.contains(" OR ")) {
            "($collectionOrQuery) AND mediatype:$mediatype"
        } else {
            "collection:($collectionOrQuery) AND mediatype:$mediatype"
        }
        val encodedQ = URLEncoder.encode(rawQ, "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encodedQ" +
            "&fl[]=identifier,title,year,description,downloads&sort[]=downloads+desc&rows=$rows&page=1&output=json"
        val body = fetchText(url)
        if (body.isBlank()) return emptyList()

        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val items = mutableListOf<Cs3MediaItem>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val identifier = doc.optString("identifier").trim()
            val title = doc.optString("title").trim()
            if (identifier.isBlank() || title.isBlank()) continue
            val year = doc.optString("year").take(4)
            val desc = doc.optString("description").replace(Regex("<[^>]+>"), " ").trim()
            val downloads = doc.optLong("downloads", 0L)
            val rating = if (downloads > 10_000) "★ 4.8" else if (downloads > 1_000) "★ 4.4" else "★ 4.1"
            val img = "https://archive.org/services/img/$identifier"
            items.add(
                Cs3MediaItem(
                    id = identifier,
                    providerId = provider.id,
                    providerName = provider.name,
                    title = title,
                    posterUrl = img,
                    backdropUrl = img,
                    pageUrl = "https://archive.org/details/$identifier",
                    category = category,
                    year = year,
                    rating = rating,
                    qualityBadge = if (category == Cs3Category.TORRENT) "WebSeed/MP4" else "HD",
                    plot = desc.take(360),
                    isNsfw = provider.isNsfw || category.isAdult
                )
            )
        }
        return items
    }

    private fun fetchArchiveEpisodes(item: Cs3MediaItem): List<Cs3Episode> {
        val identifier = item.id.ifBlank { item.pageUrl.substringAfter("/details/").substringBefore("/") }
        val metaUrl = "https://archive.org/metadata/$identifier"
        val body = fetchText(metaUrl)
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val files = root.optJSONArray("files") ?: return emptyList()
        val mediaFiles = mutableListOf<Pair<String, String>>()
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val name = f.optString("name")
            val lName = name.lowercase()
            if (name.contains("_thumb", true)) continue
            if (lName.endsWith(".mp4") || lName.endsWith(".mkv") || lName.endsWith(".webm") ||
                lName.endsWith(".m3u8") || lName.endsWith(".mp3") || lName.endsWith(".m4a") || lName.endsWith(".ogg")
            ) {
                val height = f.optString("height")
                val qual = if (height.isNotBlank()) "${height}p" else if (lName.endsWith(".mp3")) "MP3" else "HD"
                mediaFiles.add(name to qual)
            }
        }
        if (mediaFiles.isEmpty()) return emptyList()

        // Group into episodes (if <=3 files and different qualities of same file, treat as 1 episode with multiple server mirrors)
        val isMultiEpisode = mediaFiles.size > 3 || mediaFiles.any { (n, _) ->
            Regex("""(?:ep|episode|part|chapter|s\d+e\d+|\d{2})""", RegexOption.IGNORE_CASE).containsMatchIn(n)
        }
        return if (isMultiEpisode) {
            mediaFiles.take(30).mapIndexed { idx, (fileName, qual) ->
                val url = "https://archive.org/download/$identifier/${fileName.replace(" ", "%20")}"
                Cs3Episode(
                    id = "${identifier}_ep_$idx",
                    title = fileName.substringAfterLast('/').substringBeforeLast('.'),
                    episodeNumber = idx + 1,
                    networkUrl = url,
                    servers = listOf(
                        Cs3ServerSource(
                            id = "arc_ep_$idx",
                            name = "Archive Direct ($qual)",
                            streamUrl = url,
                            quality = qual,
                            isHls = url.endsWith(".m3u8", true)
                        )
                    )
                )
            }
        } else {
            val servers = mediaFiles.mapIndexed { idx, (fileName, qual) ->
                val url = "https://archive.org/download/$identifier/${fileName.replace(" ", "%20")}"
                Cs3ServerSource(
                    id = "arc_srv_$idx",
                    name = "Archive Server #${idx + 1} ($qual)",
                    streamUrl = url,
                    quality = qual,
                    isHls = url.endsWith(".m3u8", true)
                )
            }
            listOf(
                Cs3Episode(
                    id = "${identifier}_main",
                    title = item.title,
                    episodeNumber = 1,
                    networkUrl = servers.first().streamUrl,
                    servers = servers
                )
            )
        }
    }

    private fun loadIptvFeed(provider: Cs3ProviderDescriptor, category: Cs3Category): Cs3FeedResult {
        val m3uSource = provider.manifest.m3uUrl.ifBlank {
            when (category) {
                Cs3Category.MUSIC, Cs3Category.AUDIO -> "https://iptv-org.github.io/iptv/categories/music.m3u"
                Cs3Category.ANIME, Cs3Category.CARTOON -> "https://iptv-org.github.io/iptv/categories/animation.m3u"
                Cs3Category.DOCUMENTARY -> "https://iptv-org.github.io/iptv/categories/documentary.m3u"
                else -> "https://iptv-org.github.io/iptv/categories/movies.m3u"
            }
        }
        val m3uText = if (m3uSource.trimStart().startsWith("#EXTM3U")) m3uSource else fetchText(m3uSource)
        if (m3uText.isBlank()) return Cs3FeedResult(emptyList(), emptyList())

        val channels = parseM3uChannels(provider, m3uText, category).take(80)
        val grouped = channels.groupBy { it.year.ifBlank { "Live Channels" } }
        val sections = grouped.entries.take(5).mapIndexed { idx, (groupName, chList) ->
            Cs3HomeSection(
                id = "${provider.id}_iptv_$idx",
                title = groupName,
                category = Cs3Category.LIVESTREAMS,
                items = chList.take(20)
            )
        }
        return Cs3FeedResult(channels.take(6), sections)
    }

    private fun parseM3uChannels(
        provider: Cs3ProviderDescriptor,
        m3uText: String,
        fallbackCategory: Cs3Category
    ): List<Cs3MediaItem> {
        val lines = m3uText.lines()
        val result = mutableListOf<Cs3MediaItem>()
        var pendingName = ""
        var pendingLogo = ""
        var pendingGroup = "Live TV"
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                pendingName = line.substringAfterLast(',').trim().ifBlank { "Live Channel" }
                pendingLogo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.getOrNull(1).orEmpty()
                pendingGroup = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.getOrNull(1).orEmpty()
                    .ifBlank { "Live TV" }
            } else if (line.startsWith("http://", true) || line.startsWith("https://", true)) {
                val title = pendingName.ifBlank { "Live Stream #${result.size + 1}" }
                result.add(
                    Cs3MediaItem(
                        id = "live_${line.hashCode().toUInt()}",
                        providerId = provider.id,
                        providerName = provider.name,
                        title = title,
                        posterUrl = pendingLogo,
                        backdropUrl = pendingLogo,
                        pageUrl = line,
                        directStreamUrl = line,
                        category = if (fallbackCategory == Cs3Category.ALL) Cs3Category.LIVESTREAMS else fallbackCategory,
                        year = pendingGroup,
                        rating = "LIVE",
                        qualityBadge = "LIVE HLS",
                        plot = "$title · $pendingGroup live stream via ${provider.name}",
                        isNsfw = provider.isNsfw
                    )
                )
                pendingName = ""
                pendingLogo = ""
            }
        }
        return result
    }

    private fun loadLibriVoxAndAudioFeed(provider: Cs3ProviderDescriptor, category: Cs3Category): Cs3FeedResult {
        if (category == Cs3Category.PODCAST || category == Cs3Category.MUSIC) {
            val queryCol = if (category == Cs3Category.PODCAST) "podcasts" else "audio_music"
            val items = queryArchiveOrg(provider, queryCol, category, rows = 14)
            val sec = if (items.isNotEmpty()) {
                listOf(Cs3HomeSection("${provider.id}_audio_sec", category.label, category, items))
            } else emptyList()
            return Cs3FeedResult(items.take(5), sec)
        }

        val url = "https://librivox.org/api/feed/audiobooks/?format=json&limit=24&extended=1"
        val body = fetchText(url)
        val root = runCatching { JSONObject(body) }.getOrNull()
        val booksArr = root?.optJSONArray("books")
        val bookItems = mutableListOf<Cs3MediaItem>()
        if (booksArr != null) {
            for (i in 0 until booksArr.length()) {
                val b = booksArr.optJSONObject(i) ?: continue
                val id = b.optString("id")
                val title = b.optString("title").trim()
                if (id.isBlank() || title.isBlank()) continue
                val desc = b.optString("description").replace(Regex("<[^>]+>"), " ").trim()
                val rssUrl = b.optString("url_rss")
                val zipUrl = b.optString("url_zip_file")
                val archiveId = b.optString("url_iarchive").substringAfterLast('/').trim()
                val cover = if (archiveId.isNotBlank()) "https://archive.org/services/img/$archiveId" else ""
                bookItems.add(
                    Cs3MediaItem(
                        id = "lv_$id",
                        providerId = provider.id,
                        providerName = provider.name,
                        title = title,
                        posterUrl = cover,
                        backdropUrl = cover,
                        pageUrl = rssUrl.ifBlank { b.optString("url_librivox") },
                        directStreamUrl = "",
                        category = Cs3Category.AUDIOBOOK,
                        year = b.optString("copyright_year"),
                        rating = b.optString("totaltime").ifBlank { "Audiobook" },
                        qualityBadge = "MP3",
                        plot = desc.ifBlank { zipUrl }.take(350)
                    )
                )
            }
        }
        val sections = if (bookItems.isNotEmpty()) {
            listOf(
                Cs3HomeSection("${provider.id}_lv_top", "Featured Audiobooks", Cs3Category.AUDIOBOOK, bookItems.take(12)),
                Cs3HomeSection("${provider.id}_lv_more", "Classics & Literature", Cs3Category.AUDIO, bookItems.drop(12))
            ).filter { it.items.isNotEmpty() }
        } else emptyList()
        return Cs3FeedResult(bookItems.take(5), sections)
    }

    private fun fetchLibriVoxEpisodes(item: Cs3MediaItem): List<Cs3Episode> {
        val rssBody = if (item.pageUrl.contains("rss", true)) fetchText(item.pageUrl) else ""
        if (rssBody.isBlank()) return emptyList()
        return parseRssEnclosuresToEpisodes(item.id, rssBody)
    }

    private fun loadRssFeed(provider: Cs3ProviderDescriptor, category: Cs3Category): Cs3FeedResult {
        val url = provider.manifest.rssUrl.ifBlank { provider.baseUrl }
        val body = fetchText(url)
        val items = parseRssFeedToMediaItems(provider, body, category)
        val sec = if (items.isNotEmpty()) {
            listOf(Cs3HomeSection("${provider.id}_rss", provider.name, category, items))
        } else emptyList()
        return Cs3FeedResult(items.take(5), sec)
    }

    private fun loadHtmlScraperFeed(provider: Cs3ProviderDescriptor, category: Cs3Category): Cs3FeedResult {
        val targetUrl = provider.manifest.homeUrl.ifBlank { provider.baseUrl }
        val html = fetchText(targetUrl)
        if (html.isBlank()) {
            // Fall back to Archive collection if upstream site is unreachable
            return loadArchiveFeed(provider, category, includeNsfw = provider.isNsfw)
        }
        val linkRegex = Regex("""<a[^>]+href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val items = mutableListOf<Cs3MediaItem>()
        for (match in linkRegex.findAll(html)) {
            val href = match.groupValues[1].trim()
            if (href.startsWith("#") || href.startsWith("javascript")) continue
            val innerHtml = match.groupValues[2]
            val title = innerHtml.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            if (title.length < 4 || title.length > 90) continue
            val img = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(innerHtml)?.groupValues?.getOrNull(1).orEmpty()
            val absHref = resolveUrl(provider.baseUrl, href)
            val absImg = if (img.isNotBlank()) resolveUrl(provider.baseUrl, img) else ""
            items.add(
                Cs3MediaItem(
                    id = "html_${absHref.hashCode().toUInt()}",
                    providerId = provider.id,
                    providerName = provider.name,
                    title = title,
                    posterUrl = absImg,
                    backdropUrl = absImg,
                    pageUrl = absHref,
                    category = if (category == Cs3Category.ALL) provider.categories.firstOrNull() ?: Cs3Category.MOVIES else category,
                    isNsfw = provider.isNsfw
                )
            )
            if (items.size >= 24) break
        }
        val deduped = items.distinctBy { it.pageUrl }
        if (deduped.isEmpty()) {
            return loadArchiveFeed(provider, category, includeNsfw = provider.isNsfw)
        }
        val sections = listOf(Cs3HomeSection("${provider.id}_html", "${provider.name} Catalog", category, deduped))
        return Cs3FeedResult(deduped.take(5), sections)
    }

    private suspend fun searchSingleProvider(
        provider: Cs3ProviderDescriptor,
        query: String,
        includeNsfw: Boolean
    ): List<Cs3MediaItem> {
        if (provider.isNsfw && !includeNsfw) return emptyList()
        if (provider.backend == Cs3SourceBackend.CLOUDSTREAM_PLUGIN) {
            pluginManager.ensurePluginInstalled(provider.id)
            return pluginBridge.search(provider, query, includeNsfw)
        }
        return when (provider.backend) {
            Cs3SourceBackend.IPTV_M3U -> {
                val url = provider.manifest.m3uUrl.ifBlank { "https://iptv-org.github.io/iptv/categories/movies.m3u" }
                val text = if (url.trimStart().startsWith("#EXTM3U")) url else fetchText(url)
                parseM3uChannels(provider, text, Cs3Category.LIVESTREAMS)
                    .filter { it.title.contains(query, ignoreCase = true) }
                    .take(15)
            }
            Cs3SourceBackend.LIBRIVOX -> {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val body = fetchText("https://librivox.org/api/feed/audiobooks/?title=^$encoded&format=json&limit=12")
                val books = runCatching { JSONObject(body).optJSONArray("books") }.getOrNull() ?: return emptyList()
                (0 until books.length()).mapNotNull { idx ->
                    val b = books.optJSONObject(idx) ?: return@mapNotNull null
                    val title = b.optString("title").trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val archiveId = b.optString("url_iarchive").substringAfterLast('/').trim()
                    val cover = if (archiveId.isNotBlank()) "https://archive.org/services/img/$archiveId" else ""
                    Cs3MediaItem(
                        id = "lv_${b.optString("id")}",
                        providerId = provider.id,
                        providerName = provider.name,
                        title = title,
                        posterUrl = cover,
                        backdropUrl = cover,
                        pageUrl = b.optString("url_rss").ifBlank { b.optString("url_librivox") },
                        category = Cs3Category.AUDIOBOOK,
                        rating = "Audiobook"
                    )
                }
            }
            Cs3SourceBackend.RSS_FEED -> {
                val text = fetchText(provider.manifest.rssUrl.ifBlank { provider.baseUrl })
                parseRssFeedToMediaItems(provider, text, Cs3Category.PODCAST)
                    .filter { it.title.contains(query, ignoreCase = true) }
            }
            Cs3SourceBackend.HTML_SCRAPER -> {
                val tmpl = provider.manifest.searchUrlTemplate
                if (tmpl.isNotBlank()) {
                    val url = tmpl.replace("{query}", URLEncoder.encode(query, "UTF-8"))
                    loadHtmlScraperFeed(provider.copy(manifest = provider.manifest.copy(homeUrl = url)), Cs3Category.MOVIES)
                        .sections.flatMap { it.items }
                } else emptyList()
            }
            Cs3SourceBackend.CLOUDSTREAM_PLUGIN -> emptyList()

            Cs3SourceBackend.ARCHIVE_ORG -> {
                queryArchiveOrg(
                    provider = provider,
                    collectionOrQuery = query,
                    category = provider.categories.firstOrNull() ?: Cs3Category.MOVIES,
                    rows = 12,
                    isKeywordSearch = true
                )
            }
        }
    }

    private fun parseRssFeedToMediaItems(
        provider: Cs3ProviderDescriptor,
        xml: String,
        category: Cs3Category
    ): List<Cs3MediaItem> {
        val itemBlocks = Regex("""<item>(.*?)</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(xml)
        return itemBlocks.take(30).mapIndexedNotNull { idx, match ->
            val block = match.groupValues[1]
            val title = Regex("""<title>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</title>""", RegexOption.DOT_MATCHES_ALL)
                .find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val enclosure = Regex("""<enclosure[^>]+url=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1).orEmpty()
            val img = Regex("""<itunes:image[^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1).orEmpty()
            if (title.isBlank() || enclosure.isBlank()) return@mapIndexedNotNull null
            Cs3MediaItem(
                id = "rss_${provider.id}_$idx",
                providerId = provider.id,
                providerName = provider.name,
                title = title,
                posterUrl = img,
                backdropUrl = img,
                pageUrl = enclosure,
                directStreamUrl = enclosure,
                category = category,
                qualityBadge = "RSS Stream",
                isNsfw = provider.isNsfw
            )
        }.toList()
    }

    private fun parseRssEnclosuresToEpisodes(itemId: String, xml: String): List<Cs3Episode> {
        val itemBlocks = Regex("""<item>(.*?)</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(xml)
        return itemBlocks.take(50).mapIndexedNotNull { idx, match ->
            val block = match.groupValues[1]
            val title = Regex("""<title>(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?</title>""", RegexOption.DOT_MATCHES_ALL)
                .find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .ifBlank { "Chapter ${idx + 1}" }
            val enclosure = Regex("""<enclosure[^>]+url=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1).orEmpty()
            if (enclosure.isBlank()) return@mapIndexedNotNull null
            Cs3Episode(
                id = "${itemId}_ch_$idx",
                title = title,
                episodeNumber = idx + 1,
                networkUrl = enclosure,
                servers = listOf(
                    Cs3ServerSource(
                        id = "rss_ch_$idx",
                        name = "LibriVox MP3",
                        streamUrl = enclosure,
                        quality = "MP3",
                        isHls = false
                    )
                )
            )
        }.toList()
    }

    private fun resolveUrl(baseUrl: String, relative: String): String {
        if (relative.startsWith("http://", true) || relative.startsWith("https://", true)) return relative
        val cleanBase = baseUrl.trimEnd('/')
        return if (relative.startsWith("/")) {
            val schemeEnd = cleanBase.indexOf("://")
            val hostEnd = if (schemeEnd > 0) cleanBase.indexOf('/', schemeEnd + 3).takeIf { it > 0 } ?: cleanBase.length else cleanBase.length
            cleanBase.substring(0, hostEnd) + relative
        } else {
            "$cleanBase/$relative"
        }
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KDrive-CS3/1.4 (Android)")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
        }.getOrDefault("")
    }
}
