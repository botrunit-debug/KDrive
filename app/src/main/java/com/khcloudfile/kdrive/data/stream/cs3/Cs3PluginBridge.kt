@file:OptIn(com.lagradost.cloudstream3.InternalAPI::class)

package com.khcloudfile.kdrive.data.stream.cs3

import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.HomePageList
import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LiveStreamLoadResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TorrentLoadResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.utils.ExtractorLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Translates the CloudStream `MainAPI` world into KDrive's Watch models.
 *
 * Everything here runs a REAL extension: home rows come from `getMainPage`,
 * search from `search`, a title from `load` and playable streams from
 * `loadLinks` — the same call order CloudStream uses. The previous catalog
 * repository scraped Archive.org/RSS instead because the DEX was never loaded.
 */
class Cs3PluginBridge(private val runtime: Cs3PluginRuntime) {

    suspend fun homeFeed(
        provider: Cs3ProviderDescriptor,
        category: Cs3Category,
        includeNsfw: Boolean
    ): Cs3FeedResult = withContext(Dispatchers.IO) {
        val api = runtime.apiFor(provider.id) ?: return@withContext Cs3FeedResult(emptyList(), emptyList())
        val pages = runCatching { api.mainPage }.getOrDefault(emptyList())
        if (pages.isEmpty()) {
            return@withContext Cs3FeedResult(emptyList(), emptyList())
        }

        val rowsPerPage: List<List<HomePageList>> = coroutineScope {
            pages.take(MAX_HOME_PAGES).map { page ->
                async {
                    runCatching {
                        withTimeoutOrNull(HOME_TIMEOUT_MS) {
                            api.getMainPage(
                                1,
                                MainPageRequest(page.name, page.data, page.horizontalImages)
                            )
                        }
                    }.getOrNull()?.items.orEmpty()
                }
            }.awaitAll()
        }

        val sections = ArrayList<Cs3HomeSection>()
        val hero = ArrayList<Cs3MediaItem>()
        rowsPerPage.forEach { rows ->
            rows.forEach { row ->
                val items = row.list.orEmpty()
                    .mapNotNull { it.toMediaItem(provider) }
                    .filter { includeNsfw || !it.isNsfw }
                    .filter { category == Cs3Category.ALL || it.category == category }
                    .distinctBy { it.id }
                if (items.isEmpty()) return@forEach
                if (hero.isEmpty()) hero.addAll(items.take(8))
                sections.add(
                    Cs3HomeSection(
                        id = "${provider.id}:${row.name}",
                        title = row.name.ifBlank { provider.name },
                        category = items.first().category,
                        items = items
                    )
                )
            }
        }

        Cs3FeedResult(
            heroItems = hero.take(8),
            sections = sections.take(MAX_HOME_ROWS).distinctBy { it.title to it.items.first().id }
        )
    }

    suspend fun search(
        provider: Cs3ProviderDescriptor,
        query: String,
        includeNsfw: Boolean
    ): List<Cs3MediaItem> = withContext(Dispatchers.IO) {
        val api = runtime.apiFor(provider.id) ?: return@withContext emptyList()
        val responses = searchItems(api, query)
        responses.mapNotNull { it.toMediaItem(provider) }
            .filter { includeNsfw || !it.isNsfw }
            .distinctBy { it.id }
    }

    suspend fun loadDetail(
        provider: Cs3ProviderDescriptor,
        item: Cs3MediaItem
    ): Cs3MediaDetail = withContext(Dispatchers.IO) {
        val api = runtime.apiFor(provider.id)
            ?: error(runtime.lastError ?: "Extension is not loaded: ${provider.name}")
        val response = withTimeoutOrNull(DETAIL_TIMEOUT_MS) { api.load(item.pageUrl) }
            ?: error("${provider.name} did not answer for ${item.title}")

        val canonicalUrl = response.url.takeIf { it.isNotBlank() } ?: item.pageUrl
        val episodes = episodesOf(response, item)
        val updatedItem = item.copy(
            title = response.name.ifBlank { item.title },
            posterUrl = response.posterUrl ?: item.posterUrl,
            pageUrl = canonicalUrl,
            year = response.year?.toString().orEmpty(),
            rating = response.score?.let { runCatching { it.toString() }.getOrNull() }.orEmpty(),
            plot = response.plot ?: item.plot,
            category = categoryOf(response.type, item.category),
            isNsfw = response.type == TvType.NSFW || item.isNsfw
        )

        Cs3MediaDetail(
            item = updatedItem,
            plot = response.plot ?: item.plot,
            genres = response.tags.orEmpty().ifEmpty {
                listOfNotNull(updatedItem.category.label, updatedItem.year.takeIf { it.isNotBlank() })
            },
            episodes = episodes,
            directServers = episodes.firstOrNull()?.servers.orEmpty()
        )
    }

    suspend fun loadServers(
        providerId: String,
        dataUrl: String,
        referer: String?
    ): List<Cs3ServerSource> = withContext(Dispatchers.IO) {
        if (dataUrl.isBlank()) return@withContext emptyList()
        val api = runtime.apiFor(providerId) ?: return@withContext emptyList()
        val links = CopyOnWriteArrayList<ExtractorLink>()
        val subtitles = CopyOnWriteArrayList<com.lagradost.cloudstream3.SubtitleFile>()
        runCatching {
            withTimeoutOrNull(LINKS_TIMEOUT_MS) {
                api.loadLinks(
                    dataUrl,
                    false,
                    { subtitle -> subtitles.add(subtitle) },
                    { link -> links.add(link) }
                )
            }
        }
        links.mapNotNull { link ->
            val url = link.url
            if (url.isBlank()) return@mapNotNull null
            Cs3ServerSource(
                id = "${providerId}_${url.hashCode().toUInt()}",
                name = link.name.ifBlank { "Server" },
                streamUrl = url,
                quality = qualityLabel(link.quality),
                isHls = link.isM3u8 || url.contains(".m3u8", ignoreCase = true),
                headers = buildMap {
                    link.headers?.forEach { (key, value) -> put(key, value) }
                    val linkReferer = link.referer
                    if (!linkReferer.isNullOrBlank()) put("Referer", linkReferer)
                    else if (!referer.isNullOrBlank()) put("Referer", referer)
                }
            )
        }.distinctBy { it.streamUrl }
    }

    private suspend fun searchItems(api: MainAPI, query: String): List<SearchResponse> {
        val paged = runCatching { api.search(query, 1) }.getOrNull()
        val items = paged?.items.orEmpty()
        if (items.isNotEmpty()) return items
        return runCatching { api.search(query) }.getOrNull().orEmpty()
    }

    private fun episodesOf(response: LoadResponse, item: Cs3MediaItem): List<Cs3Episode> {
        when (response) {
            is TvSeriesLoadResponse -> return response.episodes.mapIndexed { index, ep ->
                ep.toCs3Episode(item, index)
            }

            is AnimeLoadResponse -> {
                return response.episodes?.values.orEmpty().flatten().mapIndexed { index, ep ->
                    ep.toCs3Episode(item, index)
                }
            }

            is MovieLoadResponse, is LiveStreamLoadResponse -> {
                val dataUrl = when (response) {
                    is MovieLoadResponse -> response.dataUrl
                    is LiveStreamLoadResponse -> response.dataUrl
                    else -> null
                }
                if (dataUrl.isNullOrBlank()) return emptyList()
                return listOf(
                    Cs3Episode(
                        id = "${item.id}_ep1",
                        title = item.title,
                        episodeNumber = 1,
                        networkUrl = dataUrl,
                        servers = emptyList()
                    )
                )
            }

            is TorrentLoadResponse -> {
                val magnet = response.magnet ?: response.torrent
                if (magnet.isNullOrBlank()) return emptyList()
                return listOf(
                    Cs3Episode(
                        id = "${item.id}_torrent",
                        title = item.title,
                        episodeNumber = 1,
                        networkUrl = magnet,
                        servers = emptyList()
                    )
                )
            }

            else -> return emptyList()
        }
    }

    private fun Episode.toCs3Episode(item: Cs3MediaItem, index: Int): Cs3Episode {
        val season = season
        val number = episode ?: (index + 1)
        val label = name.orEmpty().ifBlank {
            if (season != null && season > 0) "S${season}E$number" else "Episode $number"
        }
        return Cs3Episode(
            id = "${item.id}_${season ?: 0}_$number",
            title = label,
            episodeNumber = number,
            networkUrl = data,
            servers = emptyList()
        )
    }

    private fun SearchResponse.toMediaItem(provider: Cs3ProviderDescriptor): Cs3MediaItem? {
        val pageUrl = url
        if (pageUrl.isBlank()) return null
        val mediaCategory = categoryOf(type, provider.categories.firstOrNull() ?: Cs3Category.MOVIES)
        return Cs3MediaItem(
            id = "${provider.id}:$pageUrl",
            providerId = provider.id,
            providerName = provider.name,
            title = name.ifBlank { provider.name },
            posterUrl = posterUrl.orEmpty(),
            pageUrl = pageUrl,
            category = mediaCategory,
            rating = score?.let { runCatching { it.toString() }.getOrNull() }.orEmpty(),
            qualityBadge = qualityLabel(quality?.name),
            isNsfw = type == TvType.NSFW || provider.isNsfw,
            backend = Cs3SourceBackend.CLOUDSTREAM_PLUGIN
        )
    }

    private fun categoryOf(type: TvType?, fallback: Cs3Category): Cs3Category = when (type) {
        null -> fallback
        TvType.Movie, TvType.AnimeMovie -> Cs3Category.MOVIES
        TvType.TvSeries, TvType.OVA -> Cs3Category.TV_SERIES
        TvType.Anime -> Cs3Category.ANIME
        TvType.Cartoon -> Cs3Category.CARTOON
        TvType.AsianDrama -> Cs3Category.ASIAN_DRAMAS
        TvType.Live -> Cs3Category.LIVESTREAMS
        TvType.Music -> Cs3Category.MUSIC
        TvType.Audio -> Cs3Category.AUDIO
        TvType.AudioBook -> Cs3Category.AUDIOBOOK
        TvType.Podcast -> Cs3Category.PODCAST
        TvType.Torrent -> Cs3Category.TORRENT
        TvType.Documentary -> Cs3Category.DOCUMENTARY
        TvType.NSFW -> Cs3Category.NSFW
        else -> fallback
    }

    private fun qualityLabel(quality: Int): String = when {
        quality <= 0 -> "Auto"
        quality >= 2160 -> "4K"
        quality >= 1440 -> "1440p"
        quality >= 1080 -> "1080p"
        quality >= 720 -> "720p"
        quality >= 480 -> "480p"
        quality >= 360 -> "360p"
        else -> "${quality}p"
    }

    private fun qualityLabel(quality: String?): String = when {
        quality.isNullOrBlank() -> "HD"
        quality.equals("FourK", true) -> "4K"
        quality.length <= 4 -> quality.uppercase()
        else -> quality
    }

    companion object {
        private const val MAX_HOME_PAGES = 4
        private const val MAX_HOME_ROWS = 14
        private const val HOME_TIMEOUT_MS = 90_000L
        private const val DETAIL_TIMEOUT_MS = 60_000L
        private const val LINKS_TIMEOUT_MS = 120_000L
    }
}
