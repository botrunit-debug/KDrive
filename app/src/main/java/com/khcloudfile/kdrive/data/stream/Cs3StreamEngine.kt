package com.khcloudfile.kdrive.data.stream

import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class DecoderMode(val label: String, val badge: String) {
    HW("HW decoder", "HW"),
    HW_PLUS("HW+ decoder", "HW+"),
    SW("SW decoder", "SW")
}

enum class VideoQualityOption(val label: String, val maxHeight: Int, val maxBitrate: Int) {
    AUTO("Auto", Int.MAX_VALUE, Int.MAX_VALUE),
    P1080("1080p", 1080, 6_000_000),
    P720("720p", 720, 3_000_000),
    P480("480p", 480, 1_400_000),
    P360("360p", 360, 750_000)
}

data class Cs3ServerSource(
    val id: String,
    val name: String,
    val streamUrl: String,
    val quality: String = "Auto",
    val isHls: Boolean = false,
    val headers: Map<String, String> = emptyMap()
)

data class Cs3Episode(
    val id: String,
    val title: String,
    val episodeNumber: Int,
    val cloudFile: CloudFileEntity? = null,
    val networkUrl: String? = null,
    val servers: List<Cs3ServerSource> = emptyList()
)

data class Cs3ResolvedPlayback(
    val episodeTitle: String,
    val activeUrl: String,
    val mimeType: String?,
    val headers: Map<String, String>,
    val servers: List<Cs3ServerSource>,
    val qualityVariants: List<VideoQualityOption>
)

/**
 * CloudStream3 (CS3) compatible Extractor & Multi-Format Playlist Engine.
 * Supports:
 * - Direct .m3u8 (HLS master playlist variant extraction), .mp4, .mkv, .ts streams
 * - CS3 provider JSON/HTML embed & mirror link extraction
 * - Episode Playlist building across both CS3 series feeds and Telegram video folders
 */
class Cs3StreamEngine {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun buildPlaylistFromFiles(
        currentFile: CloudFileEntity,
        allFiles: List<CloudFileEntity>
    ): List<Cs3Episode> {
        val filtered = allFiles
            .filter {
                it.category == FileCategory.VIDEO.name ||
                    it.mimeType.startsWith("video/", ignoreCase = true) ||
                    it.name.lowercase().let { n ->
                        n.endsWith(".mp4") || n.endsWith(".mkv") || n.endsWith(".ts") ||
                            n.endsWith(".m3u8") || n.endsWith(".mov") || n.endsWith(".webm") ||
                            n.endsWith(".avi") || n.endsWith(".3gp") || n.endsWith(".flv")
                    }
            }
            .distinctBy { it.id }
        val videos = when {
            filtered.any { it.id == currentFile.id } -> filtered
            currentFile.id.startsWith("chat_") -> listOf(currentFile) + filtered.filter { it.telegramChatId == currentFile.telegramChatId }
            else -> listOf(currentFile) + filtered
        }

        return videos.mapIndexed { idx, file ->
            Cs3Episode(
                id = file.id,
                title = file.name,
                episodeNumber = idx + 1,
                cloudFile = file,
                servers = listOf(
                    Cs3ServerSource(
                        id = "tdlib_primary",
                        name = "Telegram Cloud Proxy (512KB)",
                        streamUrl = "",
                        quality = "Original",
                        isHls = file.name.endsWith(".m3u8", ignoreCase = true)
                    )
                )
            )
        }
    }

    suspend fun resolveNetworkOrCs3Url(
        rawUrl: String,
        title: String = "Network Stream"
    ): Result<Cs3ResolvedPlayback> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawUrl.trim()
            require(trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                "Enter a valid http:// or https:// stream URL"
            }

            val lower = trimmed.lowercase()
            if (lower.contains(".m3u8")) {
                return@runCatching resolveHlsManifest(trimmed, title)
            }
            if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".ts") || lower.endsWith(".webm")) {
                return@runCatching Cs3ResolvedPlayback(
                    episodeTitle = title,
                    activeUrl = trimmed,
                    mimeType = inferStreamMimeType(trimmed),
                    headers = emptyMap(),
                    servers = listOf(
                        Cs3ServerSource(
                            id = "direct_1",
                            name = "Direct Stream Mirror",
                            streamUrl = trimmed,
                            quality = "Auto",
                            isHls = false
                        )
                    ),
                    qualityVariants = VideoQualityOption.entries
                )
            }

            // CS3 / HTML page / JSON extractor scraping
            val req = Request.Builder()
                .url(trimmed)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                .build()

            val bodyText = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Server returned HTTP ${resp.code}")
                }
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                val text = resp.body?.string().orEmpty()
                if (contentType.contains("mpegurl") || text.trimStart().startsWith("#EXTM3U")) {
                    return@runCatching parseHlsText(trimmed, text, title)
                }
                text
            }

            val extractedUrls = extractMediaLinksFromBody(trimmed, bodyText)
            if (extractedUrls.isEmpty()) {
                return@runCatching Cs3ResolvedPlayback(
                    episodeTitle = title,
                    activeUrl = trimmed,
                    mimeType = null,
                    headers = mapOf("Referer" to trimmed),
                    servers = listOf(
                        Cs3ServerSource(
                            id = "cs3_fallback",
                            name = "CS3 Source #1",
                            streamUrl = trimmed,
                            quality = "Auto",
                            isHls = false,
                            headers = mapOf("Referer" to trimmed)
                        )
                    ),
                    qualityVariants = VideoQualityOption.entries
                )
            }

            val primary = extractedUrls.first()
            Cs3ResolvedPlayback(
                episodeTitle = title,
                activeUrl = primary.streamUrl,
                mimeType = inferStreamMimeType(primary.streamUrl),
                headers = primary.headers,
                servers = extractedUrls,
                qualityVariants = VideoQualityOption.entries
            )
        }
    }

    private fun resolveHlsManifest(url: String, title: String): Cs3ResolvedPlayback {
        val req = Request.Builder().url(url).build()
        val body = runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
        }.getOrDefault("")
        return parseHlsText(url, body, title)
    }

    private fun parseHlsText(baseUrl: String, manifest: String, title: String): Cs3ResolvedPlayback {
        val lines = manifest.lines().map { it.trim() }
        val discoveredServers = mutableListOf<Cs3ServerSource>()
        discoveredServers.add(
            Cs3ServerSource(
                id = "hls_auto",
                name = "Adaptive HLS (Auto ABR)",
                streamUrl = baseUrl,
                quality = "Auto",
                isHls = true
            )
        )

        var pendingResolution: String? = null
        lines.forEachIndexed { idx, line ->
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                val resMatch = Regex("RESOLUTION=\\d+x(\\d+)").find(line)
                pendingResolution = resMatch?.groupValues?.getOrNull(1)?.let { "${it}p" } ?: "Variant"
            } else if (line.isNotBlank() && !line.startsWith("#") && pendingResolution != null) {
                val absUrl = resolveRelativeUrl(baseUrl, line)
                discoveredServers.add(
                    Cs3ServerSource(
                        id = "hls_$idx",
                        name = "HLS Server · ${pendingResolution}",
                        streamUrl = absUrl,
                        quality = pendingResolution!!,
                        isHls = true
                    )
                )
                pendingResolution = null
            }
        }

        return Cs3ResolvedPlayback(
            episodeTitle = title,
            activeUrl = baseUrl,
            mimeType = "application/x-mpegURL",
            headers = emptyMap(),
            servers = discoveredServers,
            qualityVariants = VideoQualityOption.entries
        )
    }

    private fun extractMediaLinksFromBody(baseUrl: String, body: String): List<Cs3ServerSource> {
        val pattern = Regex("""https?://[^\s"'<>]+?\.(?:m3u8|mp4|mkv|ts)(?:\?[^\s"'<>]*)?""", RegexOption.IGNORE_CASE)
        val matches = pattern.findAll(body)
            .map { it.value.replace("\\/", "/") }
            .distinct()
            .take(10)
            .toList()

        return matches.mapIndexed { idx, url ->
            val quality = when {
                url.contains("1080") -> "1080p"
                url.contains("720") -> "720p"
                url.contains("480") -> "480p"
                url.contains("360") -> "360p"
                else -> "Auto"
            }
            val isHls = url.contains(".m3u8", ignoreCase = true)
            Cs3ServerSource(
                id = "cs3_srv_$idx",
                name = "CS3 Server #${idx + 1} (${if (isHls) "HLS" else "Direct"} $quality)",
                streamUrl = url,
                quality = quality,
                isHls = isHls,
                headers = mapOf("Referer" to baseUrl)
            )
        }
    }

    private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        if (relative.startsWith("http://", ignoreCase = true) || relative.startsWith("https://", ignoreCase = true)) {
            return relative
        }
        val prefix = baseUrl.substringBeforeLast('/')
        return if (relative.startsWith("/")) {
            val schemeEnd = baseUrl.indexOf("://")
            val hostEnd = baseUrl.indexOf('/', schemeEnd + 3).takeIf { it > 0 } ?: baseUrl.length
            baseUrl.substring(0, hostEnd) + relative
        } else {
            "$prefix/$relative"
        }
    }

    fun inferStreamMimeType(urlOrName: String): String? {
        val lower = urlOrName.lowercase()
        return when {
            lower.contains(".m3u8") -> "application/x-mpegURL"
            lower.contains(".mkv") -> "video/x-matroska"
            lower.contains(".ts") -> "video/mp2t"
            lower.contains(".mp4") -> "video/mp4"
            else -> null
        }
    }
}
