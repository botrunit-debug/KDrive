package com.khcloudfile.kdrive.data.stream.cs3

import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import com.khcloudfile.kdrive.data.stream.Cs3StreamEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

interface Cs3ExtractorApi {
    val name: String
    val mainUrl: String
    val requiresReferer: Boolean get() = true
    fun canHandle(url: String): Boolean = url.contains(mainUrl.removePrefix("https://").removePrefix("http://"), ignoreCase = true)
    suspend fun getUrl(url: String, referer: String? = null): List<Cs3ServerSource>
}

/**
 * Unpacks Dean Edwards' P.A.C.K.E.R. JavaScript obfuscation used across StreamWish, Filemoon, VidHide, Mp4Upload.
 */
object JsPackerUnpacker {
    private val packerRegex = Regex(
        """eval\(function\(p,a,c,k,e,[dr]\)\{.*?\}\('(.*?)',(\d+),(\d+),'(.*?)'\.split\('\|'\)\)""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    fun detectAndUnpack(source: String): String {
        val match = packerRegex.find(source) ?: return source
        return runCatching {
            val payload = match.groupValues[1]
            val radix = match.groupValues[2].toIntOrNull()?.coerceIn(2, 62) ?: 36
            val count = match.groupValues[3].toIntOrNull() ?: 0
            val symtab = match.groupValues[4].split('|')
            if (symtab.size < count && symtab.isEmpty()) return source

            val tokenRegex = Regex("""\b\w+\b""")
            tokenRegex.replace(payload) { m ->
                val word = m.value
                val index = decodeBaseN(word, radix)
                if (index in symtab.indices && symtab[index].isNotEmpty()) {
                    symtab[index]
                } else {
                    word
                }
            }
        }.getOrDefault(source)
    }

    private fun decodeBaseN(value: String, radix: Int): Int {
        val alphabet = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        var result = 0
        for (ch in value) {
            val digit = alphabet.indexOf(ch)
            if (digit < 0 || digit >= radix) return -1
            result = result * radix + digit
        }
        return result
    }
}

class Cs3ExtractorRegistry(
    private val streamEngine: Cs3StreamEngine
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val extractors: List<Cs3ExtractorApi> = listOf(
        ArchiveOrgExtractor(httpClient),
        StreamWishExtractor(httpClient),
        VidHideExtractor(httpClient),
        FilemoonExtractor(httpClient),
        DoodExtractor(httpClient),
        Mp4UploadExtractor(httpClient),
        M3u8DirectExtractor(streamEngine),
        GenericHtmlEmbedExtractor(httpClient)
    )

    suspend fun extractLinks(
        url: String,
        referer: String? = null
    ): List<Cs3ServerSource> = withContext(Dispatchers.IO) {
        val clean = url.trim()
        if (clean.isBlank()) return@withContext emptyList()

        // Try matching specialized CS3 extractor first
        val matched = extractors.firstOrNull { it.canHandle(clean) }
        val primaryResults = runCatching { matched?.getUrl(clean, referer).orEmpty() }.getOrDefault(emptyList())
        if (primaryResults.isNotEmpty()) return@withContext primaryResults

        // Fallback to direct/HLS/HTML resolver
        val fallbackEngine = streamEngine.resolveNetworkOrCs3Url(clean, "CS3 Stream").getOrNull()
        if (fallbackEngine != null && fallbackEngine.servers.isNotEmpty()) {
            return@withContext fallbackEngine.servers
        }

        // Last resort HTML scraper
        GenericHtmlEmbedExtractor(httpClient).getUrl(clean, referer)
    }

    private class ArchiveOrgExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "Archive.org"
        override val mainUrl = "https://archive.org"

        override fun canHandle(url: String): Boolean =
            url.contains("archive.org/details/", ignoreCase = true) ||
                url.contains("archive.org/metadata/", ignoreCase = true) ||
                url.contains("archive.org/download/", ignoreCase = true)

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> {
            val lower = url.lowercase()
            if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".mp3") || lower.endsWith(".m3u8")) {
                return listOf(
                    Cs3ServerSource(
                        id = "archive_direct",
                        name = "Archive.org Direct",
                        streamUrl = url,
                        quality = "Original",
                        isHls = lower.contains(".m3u8")
                    )
                )
            }
            val identifier = url.substringAfter("/details/", "")
                .ifBlank { url.substringAfter("/metadata/", "") }
                .substringBefore("/")
                .substringBefore("?")
                .trim()
            if (identifier.isBlank()) return emptyList()

            val metaUrl = "https://archive.org/metadata/$identifier"
            val req = Request.Builder().url(metaUrl).header("User-Agent", UA).build()
            val body = client.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            if (body.isBlank()) return emptyList()

            val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
            val files = root.optJSONArray("files") ?: return emptyList()
            val servers = mutableListOf<Cs3ServerSource>()
            for (i in 0 until files.length()) {
                val obj = files.optJSONObject(i) ?: continue
                val fileName = obj.optString("name")
                val lName = fileName.lowercase()
                val isMedia = lName.endsWith(".mp4") || lName.endsWith(".mkv") ||
                    lName.endsWith(".webm") || lName.endsWith(".m3u8") ||
                    lName.endsWith(".mp3") || lName.endsWith(".ogg") || lName.endsWith(".m4a")
                if (!isMedia || fileName.contains("_thumb", ignoreCase = true)) continue
                val height = obj.optString("height")
                val quality = when {
                    height.isNotBlank() -> "${height}p"
                    lName.endsWith(".mp3") || lName.endsWith(".ogg") || lName.endsWith(".m4a") -> "Audio"
                    else -> "HD"
                }
                val encodedName = URI(null, null, "/download/$identifier/$fileName", null).rawPath
                val dlUrl = "https://archive.org$encodedName"
                servers.add(
                    Cs3ServerSource(
                        id = "archive_$i",
                        name = "Archive · ${fileName.substringAfterLast('/').take(28)}",
                        streamUrl = dlUrl,
                        quality = quality,
                        isHls = lName.endsWith(".m3u8")
                    )
                )
            }
            return servers.sortedByDescending {
                when {
                    it.quality.contains("1080") -> 4
                    it.quality.contains("720") -> 3
                    it.streamUrl.endsWith(".mp4", true) -> 2
                    else -> 1
                }
            }.take(10)
        }
    }

    private class StreamWishExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "StreamWish"
        override val mainUrl = "https://streamwish.to"
        private val domains = listOf("streamwish", "wishfast", "awish", "dwish", "mwish", "wishembed")

        override fun canHandle(url: String): Boolean = domains.any { url.contains(it, ignoreCase = true) }

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> =
            extractPackedOrRegex(client, name, url, referer ?: mainUrl)
    }

    private class VidHideExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "VidHide"
        override val mainUrl = "https://vidhidepro.com"
        private val domains = listOf("vidhide", "dhtpre", "peytonepre", "movearnpre", "ryderjet")

        override fun canHandle(url: String): Boolean = domains.any { url.contains(it, ignoreCase = true) }

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> =
            extractPackedOrRegex(client, name, url, referer ?: mainUrl)
    }

    private class FilemoonExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "Filemoon"
        override val mainUrl = "https://filemoon.sx"

        override fun canHandle(url: String): Boolean =
            url.contains("filemoon", ignoreCase = true) || url.contains("moonplayer", ignoreCase = true)

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> =
            extractPackedOrRegex(client, name, url, referer ?: mainUrl)
    }

    private class DoodExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "DoodStream"
        override val mainUrl = "https://dood.re"
        private val domains = listOf("dood.", "d000d", "do0od", "ds2play", "doodstream", "myvidplay")

        override fun canHandle(url: String): Boolean = domains.any { url.contains(it, ignoreCase = true) }

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> {
            val req = Request.Builder().url(url)
                .header("User-Agent", UA)
                .header("Referer", referer ?: url)
                .build()
            val html = client.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            val md5Path = Regex("""'/pass_md5/[^']+'""").find(html)?.value?.trim('\'')
            if (!md5Path.isNullOrBlank()) {
                val baseHost = url.substringBefore("/d/").substringBefore("/e/")
                val passReq = Request.Builder().url("$baseHost$md5Path")
                    .header("User-Agent", UA)
                    .header("Referer", url)
                    .build()
                val tokenUrl = client.newCall(passReq).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                if (tokenUrl.startsWith("http")) {
                    val token = md5Path.substringAfterLast('/')
                    val finalUrl = "${tokenUrl}1234567890?token=$token&expiry=${System.currentTimeMillis()}"
                    return listOf(
                        Cs3ServerSource(
                            id = "dood_1",
                            name = "DoodStream Direct",
                            streamUrl = finalUrl,
                            quality = "HD",
                            isHls = false,
                            headers = mapOf("Referer" to url, "User-Agent" to UA)
                        )
                    )
                }
            }
            return extractMediaUrlsFromText(name, html, url)
        }
    }

    private class Mp4UploadExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "Mp4Upload"
        override val mainUrl = "https://www.mp4upload.com"

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> =
            extractPackedOrRegex(client, name, url, referer ?: mainUrl)
    }

    private class M3u8DirectExtractor(private val streamEngine: Cs3StreamEngine) : Cs3ExtractorApi {
        override val name = "Direct / HLS"
        override val mainUrl = "direct"

        override fun canHandle(url: String): Boolean {
            val lower = url.lowercase()
            return lower.contains(".m3u8") || lower.endsWith(".mp4") || lower.endsWith(".mkv") ||
                lower.endsWith(".ts") || lower.endsWith(".mp3") || lower.endsWith(".m4a") ||
                lower.endsWith(".ogg") || lower.endsWith(".webm")
        }

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> {
            val resolved = streamEngine.resolveNetworkOrCs3Url(url, name).getOrNull()
            if (resolved != null && resolved.servers.isNotEmpty()) return resolved.servers
            return listOf(
                Cs3ServerSource(
                    id = "direct_fallback",
                    name = "Direct Stream",
                    streamUrl = url,
                    quality = "Auto",
                    isHls = url.contains(".m3u8", ignoreCase = true)
                )
            )
        }
    }

    private class GenericHtmlEmbedExtractor(private val client: OkHttpClient) : Cs3ExtractorApi {
        override val name = "CS3 HTML Extractor"
        override val mainUrl = "html"

        override fun canHandle(url: String): Boolean = url.startsWith("http")

        override suspend fun getUrl(url: String, referer: String?): List<Cs3ServerSource> {
            val req = Request.Builder().url(url)
                .header("User-Agent", UA)
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .build()
            val html = runCatching {
                client.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            }.getOrDefault("")
            if (html.isBlank()) return emptyList()

            val unpacked = JsPackerUnpacker.detectAndUnpack(html)
            val direct = extractMediaUrlsFromText(name, unpacked, url)
            if (direct.isNotEmpty()) return direct

            // Follow first embed iframe once if present
            val iframeSrc = Regex("""<iframe[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(unpacked)?.groupValues?.getOrNull(1)
            if (!iframeSrc.isNullOrBlank() && iframeSrc.startsWith("http") && iframeSrc != url) {
                val nestedReq = Request.Builder().url(iframeSrc)
                    .header("User-Agent", UA)
                    .header("Referer", url)
                    .build()
                val nestedHtml = runCatching {
                    client.newCall(nestedReq).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                }.getOrDefault("")
                val nestedUnpacked = JsPackerUnpacker.detectAndUnpack(nestedHtml)
                return extractMediaUrlsFromText("$name (Embed)", nestedUnpacked, iframeSrc)
            }
            return emptyList()
        }
    }

    companion object {
        private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125.0 Mobile Safari/537.36"

        private fun extractPackedOrRegex(
            client: OkHttpClient,
            label: String,
            url: String,
            referer: String
        ): List<Cs3ServerSource> {
            val req = Request.Builder().url(url)
                .header("User-Agent", UA)
                .header("Referer", referer)
                .build()
            val html = runCatching {
                client.newCall(req).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            }.getOrDefault("")
            val unpacked = JsPackerUnpacker.detectAndUnpack(html)
            return extractMediaUrlsFromText(label, unpacked, url)
        }

        private fun extractMediaUrlsFromText(
            extractorName: String,
            body: String,
            refererUrl: String
        ): List<Cs3ServerSource> {
            val pattern = Regex(
                """https?://[^\s"'<>\\]+?\.(?:m3u8|mp4|mkv|ts|mp3|m4a|ogg|webm)(?:\?[^\s"'<>\\]*)?""",
                RegexOption.IGNORE_CASE
            )
            val found = pattern.findAll(body)
                .map { it.value.replace("\\/", "/") }
                .distinct()
                .take(10)
                .toList()
            return found.mapIndexed { idx, link ->
                val quality = when {
                    link.contains("1080") -> "1080p"
                    link.contains("720") -> "720p"
                    link.contains("480") -> "480p"
                    link.contains("360") -> "360p"
                    else -> "Auto"
                }
                val isHls = link.contains(".m3u8", ignoreCase = true)
                Cs3ServerSource(
                    id = "${extractorName.lowercase().replace(" ", "_")}_$idx",
                    name = "$extractorName · ${if (isHls) "HLS" else "Mirror"} $quality",
                    streamUrl = link,
                    quality = quality,
                    isHls = isHls,
                    headers = mapOf("Referer" to refererUrl, "User-Agent" to UA)
                )
            }
        }
    }
}
