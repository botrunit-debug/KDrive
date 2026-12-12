package com.khcloudfile.kdrive.data.stream.cs3

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.khcloudfile.kdrive.data.local.db.Cs3Dao
import com.khcloudfile.kdrive.data.local.db.Cs3ExtensionEntity
import com.khcloudfile.kdrive.data.local.db.Cs3RepoEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URI
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

class Cs3PluginManager(
    private val context: Context,
    private val cs3Dao: Cs3Dao,
    private val sessionStore: SecureSessionStore,
    val runtime: Cs3PluginRuntime = Cs3PluginRuntime(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val reposFlow: Flow<List<Cs3RepoEntity>> = cs3Dao.observeRepos()

    val allProvidersFlow: StateFlow<List<Cs3ProviderDescriptor>> = cs3Dao.observeExtensions()
        .map { rows -> rows.map(::toDescriptor) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val enabledProvidersFlow: StateFlow<List<Cs3ProviderDescriptor>> = combine(
        allProvidersFlow,
        sessionStore.showNsfwContent
    ) { providers, showNsfw ->
        providers.filter { it.isDownloaded && it.isEnabled && (showNsfw || !it.isNsfw) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /**
     * One-shot lookup used on a cold path (e.g. opening a watchlist item right
     * after process start) where [allProvidersFlow] may not have emitted yet.
     */
    suspend fun getProvidersOnce(): List<Cs3ProviderDescriptor> =
        withContext(Dispatchers.IO) { cs3Dao.getAllExtensionsOnce().map(::toDescriptor) }

    val selectedProviderModeFlow: StateFlow<String> = sessionStore.selectedCs3ProviderId

    val activeProviderFlow: StateFlow<Cs3ProviderDescriptor?> = combine(
        enabledProvidersFlow,
        sessionStore.selectedCs3ProviderId
    ) { enabled, selectedId ->
        when (selectedId) {
            PROVIDER_NONE_ID -> null
            PROVIDER_RANDOM_ID -> enabled.firstOrNull()
            else -> enabled.firstOrNull { it.id == selectedId } ?: enabled.firstOrNull()
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch {
            cleanupBuiltInProviders()
        }
    }

    private suspend fun cleanupBuiltInProviders() = withContext(Dispatchers.IO) {
        val builtInRepoUrls = listOf(BUILTIN_REPO_URL, BUILTIN_CURATED_REPO_URL)
        cs3Dao.deleteBuiltInExtensions(builtInRepoUrls)
        cs3Dao.deleteRepos(builtInRepoUrls)

        val remaining = cs3Dao.getAllExtensionsOnce()
        val currentSelection = sessionStore.selectedCs3ProviderId.value
        val isBuiltInSelection = currentSelection in LEGACY_BUILTIN_IDS ||
            (currentSelection != PROVIDER_NONE_ID &&
                currentSelection != PROVIDER_RANDOM_ID &&
                remaining.none { it.id == currentSelection && it.isDownloaded && it.isEnabled })
        if (isBuiltInSelection) {
            sessionStore.setSelectedCs3ProviderId(PROVIDER_NONE_ID)
        }
    }

    fun selectActiveProvider(providerId: String) {
        sessionStore.setSelectedCs3ProviderId(providerId)
    }

    suspend fun downloadExtension(providerId: String) = withContext(Dispatchers.IO) {
        val target = cs3Dao.getAllExtensionsOnce().firstOrNull { it.id == providerId }
        if (target != null && target.manifestJson.isNotBlank()) {
            val manifest = runCatching { json.decodeFromString<Cs3PluginManifest>(target.manifestJson) }.getOrNull()
            if (manifest != null && manifest.isCloudStreamPlugin()) {
                val pluginUrl = manifest.url.takeIf { it.startsWith("http") }
                    ?: manifest.url.takeIf { it.isNotBlank() && target.repoUrl.startsWith("http") }
                        ?.let { runCatching { resolveRelativeUrl(target.repoUrl, it) }.getOrNull() }
                val bytes = pluginUrl
                    ?.let { url -> runCatching { fetchBytes(url) }.getOrNull() }
                    ?.takeIf { it.isNotEmpty() }
                if (bytes == null) {
                    error("Could not download ${manifest.name} (${manifest.url})")
                }
                if (bytes.isNotEmpty()) {
                    // Persist the DEX archive, then actually load it: the
                    // descriptor is only "downloaded" if the plugin registers
                    // at least one provider.
                    runtime.install(providerId, bytes)
                    val apis = runtime.reload(providerId)
                    if (apis.isEmpty()) {
                        val failure = runtime.lastError
                            ?: "Extension ${manifest.name} loaded but exposed no providers"
                        android.util.Log.e("Cs3PluginManager", failure)
                        error(failure)
                    }
                    val parsed = archiveRootManifest(bytes)
                        ?: runCatching {
                            parseBytesToManifests(fileName = "${manifest.internalName}.cs3", bytes = bytes)
                                .firstOrNull()
                        }.getOrNull()
                    val merged = manifest.copy(
                        description = parsed?.description?.ifBlank { manifest.description } ?: manifest.description,
                        version = maxOf(manifest.version, parsed?.version ?: 1),
                        baseUrl = parsed?.baseUrl?.ifBlank { manifest.baseUrl } ?: manifest.baseUrl,
                        apiType = Cs3SourceBackend.CLOUDSTREAM_PLUGIN.name
                    )
                    cs3Dao.upsertExtension(
                        target.copy(
                            description = merged.description,
                            version = merged.version,
                            baseUrl = merged.baseUrl,
                            manifestJson = json.encodeToString(merged),
                            isDownloaded = true,
                            isEnabled = true
                        )
                    )
                    autoSelectProviderIfUnset(providerId)
                    return@withContext
                }
            }
        }
        cs3Dao.setExtensionDownloaded(providerId, downloaded = true, enabled = true)
        autoSelectProviderIfUnset(providerId)
    }

    /**
     * Re-downloads a plugin whose `.cs3` file vanished (app data cleared, an
     * extension marked downloaded by an older, non-executing build, etc.).
     * Cheap no-op when the archive is already on disk.
     */
    suspend fun ensurePluginInstalled(providerId: String) = withContext(Dispatchers.IO) {
        if (runtime.hasPluginFile(providerId)) return@withContext
        val target = cs3Dao.getAllExtensionsOnce().firstOrNull { it.id == providerId }
            ?: return@withContext
        if (!target.isDownloaded) return@withContext
        val manifest = runCatching {
            json.decodeFromString<Cs3PluginManifest>(target.manifestJson)
        }.getOrNull() ?: return@withContext
        if (!manifest.isCloudStreamPlugin()) return@withContext
        runCatching { downloadExtension(providerId) }
            .onFailure { err ->
                android.util.Log.w("Cs3PluginManager", "Reinstalling ${manifest.name} failed", err)
            }
    }

    /**
     * Installs every extension in [repoUrl]. A single broken plugin must not
     * abort the batch (or escape as an uncaught exception in the ViewModel's
     * coroutine), so each one is isolated; the number that actually loaded is
     * returned for the UI message.
     */
    suspend fun downloadAllInRepo(repoUrl: String): Int = withContext(Dispatchers.IO) {
        val rows = cs3Dao.getAllExtensionsOnce().filter { it.repoUrl == repoUrl && !it.isDownloaded }
        var installed = 0
        var lastFailure: String? = null
        rows.forEach { row ->
            runCatching { downloadExtension(row.id) }
                .onSuccess { installed++ }
                .onFailure { err ->
                    lastFailure = err.message
                    android.util.Log.w("Cs3PluginManager", "Installing ${row.name} failed", err)
                }
        }
        val firstId = rows.firstOrNull()?.id
            ?: cs3Dao.getAllExtensionsOnce().firstOrNull { it.repoUrl == repoUrl && it.isDownloaded }?.id
        if (firstId != null) {
            autoSelectProviderIfUnset(firstId)
        }
        if (installed == 0 && rows.isNotEmpty() && lastFailure != null) {
            error(lastFailure ?: "Extensions could not be loaded")
        }
        installed
    }

    suspend fun setProviderEnabled(providerId: String, enabled: Boolean) {
        cs3Dao.setExtensionEnabled(providerId, enabled)
        if (enabled) {
            autoSelectProviderIfUnset(providerId)
        } else if (sessionStore.selectedCs3ProviderId.value == providerId) {
            selectFallbackOrNone()
        }
    }

    suspend fun uninstallExtension(providerId: String) {
        val target = cs3Dao.getAllExtensionsOnce().firstOrNull { it.id == providerId } ?: return
        runtime.delete(providerId)
        if (target.repoUrl.startsWith("http")) {
            cs3Dao.setExtensionDownloaded(providerId, downloaded = false, enabled = false)
        } else {
            cs3Dao.deleteExtension(providerId)
        }
        if (sessionStore.selectedCs3ProviderId.value == providerId) {
            selectFallbackOrNone()
        }
    }

    suspend fun removeRepository(repoUrl: String) {
        val activeId = sessionStore.selectedCs3ProviderId.value
        val belongedToRepo = cs3Dao.getAllExtensionsOnce().any { it.id == activeId && it.repoUrl == repoUrl }
        cs3Dao.deleteExtensionsByRepo(repoUrl)
        cs3Dao.deleteRepo(repoUrl)
        if (belongedToRepo) {
            selectFallbackOrNone()
        }
    }

    private suspend fun autoSelectProviderIfUnset(providerId: String) {
        val current = sessionStore.selectedCs3ProviderId.value
        if (current == PROVIDER_NONE_ID || current == PROVIDER_RANDOM_ID) {
            if (current == PROVIDER_NONE_ID) {
                sessionStore.setSelectedCs3ProviderId(providerId)
            }
            return
        }
        val activeExists = cs3Dao.getAllExtensionsOnce().any {
            it.id == current && it.isDownloaded && it.isEnabled
        }
        if (!activeExists) {
            sessionStore.setSelectedCs3ProviderId(providerId)
        }
    }

    private suspend fun selectFallbackOrNone() {
        val next = cs3Dao.getAllExtensionsOnce().firstOrNull { it.isDownloaded && it.isEnabled }
        sessionStore.setSelectedCs3ProviderId(next?.id ?: PROVIDER_NONE_ID)
    }

    /**
     * Safely installs a .cs3 plugin descriptor file (either JSON manifest, M3U/RSS source,
     * or ZIP archive containing manifest.json / plugin.json — strictly declarative parsing, no DEX code loading).
     */
    suspend fun installCs3FromUri(uri: Uri): Result<Cs3ProviderDescriptor> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveFileName(uri).ifBlank { "custom_plugin.cs3" }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected extension file")

            val manifests = parseBytesToManifests(fileName, bytes)
            require(manifests.isNotEmpty()) {
                "No valid CloudStream3 manifest found inside $fileName"
            }

            val repoUrl = "local://cs3/${fileName.lowercase()}"
            cs3Dao.upsertRepo(
                Cs3RepoEntity(
                    repoUrl = repoUrl,
                    name = fileName.substringBeforeLast('.'),
                    description = "Imported .cs3 plugin package",
                    manifestVersion = 1,
                    addedAt = System.currentTimeMillis()
                )
            )

            val isDexPlugin = bytes.looksLikeCloudStreamArchive()
            val pluginManifests = if (isDexPlugin) {
                val root = archiveRootManifest(bytes) ?: manifests.first()
                listOf(root.copy(apiType = Cs3SourceBackend.CLOUDSTREAM_PLUGIN.name))
            } else manifests

            val savedEntities = pluginManifests.map { m ->
                toEntity(m, repoUrl = repoUrl, isDownloaded = true)
            }
            cs3Dao.upsertExtensions(savedEntities)
            if (isDexPlugin) {
                val importedId = savedEntities.first().id
                runtime.install(importedId, bytes)
                runtime.reload(importedId)
            }
            val first = toDescriptor(savedEntities.first())
            sessionStore.setSelectedCs3ProviderId(first.id)
            first
        }
    }

    /**
     * Adds a CloudStream 3 repository by URL, cloudstreamrepo:// link, GitHub repo link,
     * shortcode (e.g. "megarepo", "phisherrepo", "864", "cspr"), or direct M3U/RSS feed URL.
     */
    suspend fun addRepositoryOrFeed(rawInput: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val url = resolveRepoInputUrl(rawInput)
            val body = stripBom(fetchText(url))
            require(body.isNotBlank()) { "Repository returned empty response" }

            val lowerUrl = url.lowercase()
            val trimmedBody = body.trimStart()

            // Direct M3U playlist
            if (lowerUrl.contains(".m3u") || trimmedBody.startsWith("#EXTM3U")) {
                val title = Uri.parse(url).lastPathSegment?.substringBeforeLast('.')?.replace('_', ' ')
                    ?.replaceFirstChar { it.uppercase() } ?: "Custom Live IPTV"
                val manifest = Cs3PluginManifest(
                    id = "m3u_${url.hashCode().toUInt()}",
                    internalName = title.replace(" ", ""),
                    name = title,
                    description = "Live IPTV M3U playlist ($url)",
                    version = 1,
                    url = url,
                    baseUrl = url,
                    tvTypes = listOf("Live"),
                    apiType = Cs3SourceBackend.IPTV_M3U.name,
                    m3uUrl = url
                )
                cs3Dao.upsertRepo(Cs3RepoEntity(repoUrl = url, name = title, description = "IPTV M3U Repository"))
                cs3Dao.upsertExtension(toEntity(manifest, repoUrl = url, isDownloaded = true))
                autoSelectProviderIfUnset(manifest.id)
                return@runCatching 1
            }

            // Direct RSS / Podcast feed
            if (trimmedBody.startsWith("<rss") || trimmedBody.startsWith("<?xml") || trimmedBody.contains("<channel>")) {
                val title = Regex("<title>(?:<!\\[CDATA\\[)?([^<\\]]+)").find(trimmedBody)
                    ?.groupValues?.getOrNull(1)?.trim() ?: "Podcast RSS"
                val manifest = Cs3PluginManifest(
                    id = "rss_${url.hashCode().toUInt()}",
                    internalName = title.replace(" ", ""),
                    name = title,
                    description = "RSS Audio/Video Feed",
                    version = 1,
                    url = url,
                    baseUrl = url,
                    tvTypes = listOf("Podcast", "Audio"),
                    apiType = Cs3SourceBackend.RSS_FEED.name,
                    rssUrl = url
                )
                cs3Dao.upsertRepo(Cs3RepoEntity(repoUrl = url, name = title, description = "RSS Feed Repository"))
                cs3Dao.upsertExtension(toEntity(manifest, repoUrl = url, isDownloaded = true))
                autoSelectProviderIfUnset(manifest.id)
                return@runCatching 1
            }

            // Standard CS3 repo.json (including nested meta-repos like MegaRepo) or plugins.json
            var repoName = Uri.parse(url).host ?: "CS3 Repo"
            var repoDesc = url
            var manifestVer = 1
            val visited = Collections.synchronizedSet(mutableSetOf<String>())
            val discoveredManifests = mutableListOf<Cs3PluginManifest>()

            if (trimmedBody.startsWith("{")) {
                val obj = JSONObject(trimmedBody)
                if (obj.has("pluginLists")) {
                    repoName = obj.optString("name", repoName).ifBlank { repoName }
                    repoDesc = obj.optString("description", repoDesc).ifBlank { repoDesc }
                    manifestVer = obj.optInt("manifestVersion", 1)
                    visited.add(url)
                    discoveredManifests.addAll(
                        parsePluginListsRecursive(
                            parentUrl = url,
                            pluginLists = obj.optJSONArray("pluginLists"),
                            visited = visited,
                            depth = 1
                        )
                    )
                } else {
                    parseSinglePluginJson(obj, url)?.let { discoveredManifests.add(it) }
                }
            } else if (trimmedBody.startsWith("[")) {
                discoveredManifests.addAll(parsePluginsJsonArray(trimmedBody, url))
            }

            val deduped = discoveredManifests.distinctBy { it.id }
            require(deduped.isNotEmpty()) {
                "No compatible CS3 plugins found at this URL or shortcode"
            }

            cs3Dao.upsertRepo(
                Cs3RepoEntity(
                    repoUrl = url,
                    name = repoName,
                    description = repoDesc,
                    manifestVersion = manifestVer,
                    addedAt = System.currentTimeMillis()
                )
            )
            val autoDownload = deduped.size == 1
            val entities = deduped.map {
                toEntity(it, repoUrl = url, isDownloaded = autoDownload)
            }
            cs3Dao.upsertExtensions(entities)
            if (autoDownload && entities.isNotEmpty()) {
                autoSelectProviderIfUnset(entities.first().id)
            }
            entities.size
        }
    }

    private suspend fun parsePluginListsRecursive(
        parentUrl: String,
        pluginLists: JSONArray?,
        visited: MutableSet<String>,
        depth: Int
    ): List<Cs3PluginManifest> {
        if (pluginLists == null || depth > MAX_REPO_DEPTH) return emptyList()
        val semaphore = Semaphore(6)
        val childUrls = (0 until pluginLists.length())
            .mapNotNull { idx ->
                val raw = pluginLists.optString(idx).trim()
                if (raw.isBlank()) null else normalizeGitHubUrl(resolveRelativeUrl(parentUrl, raw))
            }
            .distinct()
            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
            .filter { visited.add(it) }

        if (childUrls.isEmpty()) return emptyList()

        return coroutineScope {
            childUrls.map { childUrl ->
                async {
                    semaphore.withPermit {
                        val childBody = runCatching { stripBom(fetchText(childUrl)).trimStart() }.getOrDefault("")
                        if (childBody.isBlank()) return@withPermit emptyList()
                        when {
                            childBody.startsWith("[") -> parsePluginsJsonArray(childBody, childUrl)
                            childBody.startsWith("{") -> {
                                val childObj = runCatching { JSONObject(childBody) }.getOrNull()
                                    ?: return@withPermit emptyList()
                                if (childObj.has("pluginLists")) {
                                    parsePluginListsRecursive(
                                        parentUrl = childUrl,
                                        pluginLists = childObj.optJSONArray("pluginLists"),
                                        visited = visited,
                                        depth = depth + 1
                                    )
                                } else {
                                    listOfNotNull(parseSinglePluginJson(childObj, childUrl))
                                }
                            }
                            else -> emptyList()
                        }
                    }
                }
            }.awaitAll().flatten()
        }
    }

    /**
     * Resolves CloudStream3 shortcodes ("megarepo", "phisherrepo", "864", "cspr"),
     * cloudstreamrepo:// deep links, cutt.ly links, owner/repo shorthands, and GitHub blob URLs
     * to a direct HTTP(S) repo.json / plugins.json URL.
     */
    private fun resolveRepoInputUrl(rawInput: String): String {
        var cleaned = rawInput.trim()
        require(cleaned.isNotBlank()) { "Enter a CloudStream repository URL or shortcode" }

        if (cleaned.startsWith("cloudstreamrepo://", ignoreCase = true)) {
            cleaned = "https://" + cleaned.substring("cloudstreamrepo://".length).trimStart('/')
        }

        // Known scheme
        if (cleaned.startsWith("http://", ignoreCase = true) || cleaned.startsWith("https://", ignoreCase = true)) {
            val normalized = normalizeGitHubUrl(cleaned)
            return if (isShortenerUrl(normalized)) resolveShortRedirect(normalized) ?: normalized else normalized
        }

        // Domain or shortener without scheme (e.g. cutt.ly/megarepo, raw.githubusercontent.com/...)
        if (cleaned.contains('.') && !cleaned.contains(' ')) {
            val withScheme = normalizeGitHubUrl("https://$cleaned")
            return if (isShortenerUrl(withScheme)) resolveShortRedirect(withScheme) ?: withScheme else withScheme
        }

        // GitHub owner/repo shorthand (e.g. phisher98/cloudstream-extensions-phisher)
        if (cleaned.contains('/') && !cleaned.contains(' ')) {
            val parts = cleaned.trim('/').split('/')
            if (parts.size == 2) {
                val (owner, repo) = parts
                val candidates = listOf(
                    "https://raw.githubusercontent.com/$owner/$repo/builds/repo.json",
                    "https://raw.githubusercontent.com/$owner/$repo/master/repo.json",
                    "https://raw.githubusercontent.com/$owner/$repo/main/repo.json"
                )
                candidates.firstOrNull { urlExists(it) }?.let { return it }
            }
        }

        // Shortcode lookup (single token like "megarepo", "phisherrepo", "864", "cspr")
        val shortcode = cleaned.lowercase().replace(Regex("\\s+"), "")
        // 1. Query official CloudStream repos-db.json
        lookupOfficialShortcodeDb(shortcode)?.let { return normalizeGitHubUrl(it) }

        // 2. Fallback curated CS3 shortcode map
        BUILTIN_SHORTCODE_MAP[shortcode]?.let { return it }

        // 3. Try CloudStream3 native cutt.ly/<shortcode> resolver
        resolveShortRedirect("https://cutt.ly/$shortcode")?.let { resolved ->
            return normalizeGitHubUrl(resolved)
        }

        throw IllegalArgumentException("Could not resolve CloudStream shortcode or URL: '$rawInput'")
    }

    private fun lookupOfficialShortcodeDb(shortcode: String): String? {
        val dbUrls = listOf(
            "https://raw.githubusercontent.com/recloudstream/cs-repos/master/repos-db.json",
            "https://codeberg.org/cloudstream/cs-repos/raw/branch/master/repos-db.json"
        )
        for (dbUrl in dbUrls) {
            val body = runCatching { stripBom(fetchText(dbUrl)).trim() }.getOrDefault("")
            if (!body.startsWith("[")) continue
            val arr = runCatching { JSONArray(body) }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val code = obj.optString("shortcode")
                    .ifBlank { obj.optString("short_code") }
                    .ifBlank { obj.optString("code") }
                    .trim()
                val name = obj.optString("name").trim()
                val url = obj.optString("url").trim()
                if (url.startsWith("http") && (
                        code.equals(shortcode, ignoreCase = true) ||
                            name.replace(" ", "").equals(shortcode, ignoreCase = true)
                        )
                ) {
                    return url
                }
            }
        }
        return null
    }

    private fun resolveShortRedirect(shortUrl: String): String? {
        val req = Request.Builder()
            .url(shortUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) KDrive-CS3/1.4")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                if (finalUrl != shortUrl && !isShortenerUrl(finalUrl) && resp.isSuccessful) {
                    return@use finalUrl
                }
                val body = resp.body?.string().orEmpty()
                if (body.trimStart().startsWith("{") || body.trimStart().startsWith("[")) {
                    return@use finalUrl
                }
                val metaRefresh = Regex("""content=["']\d+;\s*url=([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.getOrNull(1)
                if (!metaRefresh.isNullOrBlank() && metaRefresh.startsWith("http")) {
                    return@use metaRefresh
                }
                null
            }
        }.getOrNull()
    }

    private fun isShortenerUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("://cutt.ly/") ||
            lower.contains("://www.cutt.ly/") ||
            lower.contains("://bit.ly/") ||
            lower.contains("://is.gd/") ||
            lower.contains("://tinyurl.com/")
    }

    private fun normalizeGitHubUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        // github.com/owner/repo/blob/branch/path -> raw.githubusercontent.com/owner/repo/branch/path
        val blobMatch = Regex("""^https?://github\.com/([^/]+)/([^/]+)/blob/(.+)$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (blobMatch != null) {
            val (owner, repo, rest) = blobMatch.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$rest"
        }
        // github.com/owner/repo/raw/branch/path -> raw.githubusercontent.com/owner/repo/branch/path
        val rawMatch = Regex("""^https?://github\.com/([^/]+)/([^/]+)/raw/(.+)$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (rawMatch != null) {
            val (owner, repo, rest) = rawMatch.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$rest"
        }
        // Plain github.com/owner/repo -> try repo.json on builds/master/main
        val rootRepoMatch = Regex("""^https?://github\.com/([^/]+)/([^/]+)/?$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (rootRepoMatch != null) {
            val (owner, repo) = rootRepoMatch.destructured
            val candidates = listOf(
                "https://raw.githubusercontent.com/$owner/$repo/builds/repo.json",
                "https://raw.githubusercontent.com/$owner/$repo/master/repo.json",
                "https://raw.githubusercontent.com/$owner/$repo/main/repo.json"
            )
            candidates.firstOrNull { urlExists(it) }?.let { return it }
        }
        return trimmed
    }

    private fun resolveRelativeUrl(baseUrl: String, target: String): String {
        if (target.startsWith("http://", true) || target.startsWith("https://", true)) return target
        return runCatching { URI(baseUrl).resolve(target).toString() }.getOrDefault(target)
    }

    private fun urlExists(url: String): Boolean {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KDrive-CS3/1.4 (Android)")
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun parseBytesToManifests(fileName: String, bytes: ByteArray): List<Cs3PluginManifest> {
        val lower = fileName.lowercase()
        // Check if ZIP (.cs3 archives in CloudStream are ZIP containers)
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            val found = mutableListOf<Cs3PluginManifest>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val entryName = entry.name.lowercase()
                    if (!entry.isDirectory && (entryName.endsWith("manifest.json") || entryName.endsWith("plugin.json") || entryName.endsWith(".json"))) {
                        val content = stripBom(zis.readBytes().toString(Charsets.UTF_8)).trim()
                        parseJsonTextToManifests(content, fileName).forEach { found.add(it) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            if (found.isNotEmpty()) return found

            // Fallback: ZIP archive without JSON manifest (create declarative wrapper from filename)
            val cleanName = fileName.substringBeforeLast('.').ifBlank { "Custom CS3" }
            return listOf(
                Cs3PluginManifest(
                    id = "cs3_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    internalName = cleanName,
                    name = cleanName,
                    description = "Installed from $fileName",
                    version = 1,
                    baseUrl = "https://archive.org",
                    tvTypes = listOf("Movie", "TvSeries", "Video"),
                    apiType = Cs3SourceBackend.ARCHIVE_ORG.name,
                    archiveCollection = "movies"
                )
            )
        }

        val text = stripBom(bytes.toString(Charsets.UTF_8)).trim()
        if (lower.endsWith(".m3u") || lower.endsWith(".m3u8") || text.startsWith("#EXTM3U")) {
            val cleanName = fileName.substringBeforeLast('.')
            return listOf(
                Cs3PluginManifest(
                    id = "m3u_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    internalName = cleanName,
                    name = cleanName,
                    description = "Local M3U IPTV / Media Playlist",
                    version = 1,
                    baseUrl = "local://m3u",
                    tvTypes = listOf("Live", "Video"),
                    apiType = Cs3SourceBackend.IPTV_M3U.name,
                    m3uUrl = text
                )
            )
        }

        return parseJsonTextToManifests(text, fileName)
    }

    private fun parseJsonTextToManifests(text: String, fallbackName: String): List<Cs3PluginManifest> {
        val trimmed = stripBom(text).trim()
        if (trimmed.isEmpty()) return emptyList()
        return if (trimmed.startsWith("[")) {
            parsePluginsJsonArray(trimmed, fallbackName)
        } else if (trimmed.startsWith("{")) {
            val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
            listOfNotNull(parseSinglePluginJson(obj, fallbackName))
        } else {
            emptyList()
        }
    }

    private fun parsePluginsJsonArray(rawArray: String, sourceHint: String): List<Cs3PluginManifest> {
        val arr = runCatching { JSONArray(stripBom(rawArray).trim()) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<Cs3PluginManifest>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseSinglePluginJson(obj, sourceHint)?.let { list.add(it) }
        }
        return list
    }

    private fun parseSinglePluginJson(obj: JSONObject, sourceHint: String = ""): Cs3PluginManifest? {
        val classDerivedName = obj.optString("pluginClassName")
            .substringAfterLast('.')
            .removeSuffix("Plugin")
            .trim()
        val name = obj.optString("name")
            .ifBlank { obj.optString("internalName") }
            .ifBlank { classDerivedName }
            .trim()
        if (name.isBlank()) return null

        val internalName = obj.optString("internalName").ifBlank { name.replace(" ", "") }
        val url = obj.optString("url").ifBlank { obj.optString("baseUrl") }
        val baseUrl = obj.optString("baseUrl").ifBlank {
            if (url.startsWith("http") && !url.endsWith(".cs3", ignoreCase = true)) url else ""
        }
        val tvTypesArr = obj.optJSONArray("tvTypes")
        val tvTypes = mutableListOf<String>()
        if (tvTypesArr != null) {
            for (i in 0 until tvTypesArr.length()) {
                tvTypesArr.optString(i).takeIf { it.isNotBlank() }?.let { tvTypes.add(it) }
            }
        }
        if (tvTypes.isEmpty()) tvTypes.add("Movie")

        val status = obj.optInt("status", 1)
        val isNsfw = obj.optBoolean("isNsfw", false) ||
            tvTypes.any { it.equals("NSFW", ignoreCase = true) }

        val declaredApiType = obj.optString("apiType")
        // A CloudStream repository entry points at a .cs3 DEX archive (and
        // usually declares apiType=CloudStream3Plugin). That is a REAL plugin,
        // not a declarative scraper: remember it so the descriptor routes
        // through Cs3PluginBridge.
        val isDexPlugin = url.endsWith(".cs3", ignoreCase = true) ||
            declaredApiType.contains("cloudstream", ignoreCase = true) ||
            obj.optString("pluginClassName").isNotBlank()
        val rawApiType = if (isDexPlugin) {
            Cs3SourceBackend.CLOUDSTREAM_PLUGIN.name
        } else {
            declaredApiType.ifBlank {
                when {
                    obj.optString("m3uUrl").isNotBlank() || url.endsWith(".m3u", true) -> Cs3SourceBackend.IPTV_M3U.name
                    obj.optString("rssUrl").isNotBlank() -> Cs3SourceBackend.RSS_FEED.name
                    obj.optString("archiveCollection").isNotBlank() || baseUrl.contains("archive.org", true) -> Cs3SourceBackend.ARCHIVE_ORG.name
                    tvTypes.any { it.equals("Live", ignoreCase = true) } && baseUrl.isBlank() -> Cs3SourceBackend.IPTV_M3U.name
                    baseUrl.startsWith("http") -> Cs3SourceBackend.HTML_SCRAPER.name
                    else -> Cs3SourceBackend.ARCHIVE_ORG.name
                }
            }
        }

        val id = obj.optString("id").ifBlank {
            "ext_${internalName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${(url + sourceHint).hashCode().toUInt()}"
        }

        val archiveCollectionHint = obj.optString("archiveCollection").ifBlank {
            val firstCat = Cs3Category.fromTvType(tvTypes.firstOrNull().orEmpty())
            when (firstCat) {
                Cs3Category.ANIME, Cs3Category.CARTOON -> "animationandcartoons"
                Cs3Category.TV_SERIES -> "television"
                Cs3Category.DOCUMENTARY -> "documentary_films"
                Cs3Category.MUSIC, Cs3Category.AUDIO -> "audio_music"
                Cs3Category.AUDIOBOOK -> "librivoxaudio"
                Cs3Category.PODCAST -> "podcasts"
                else -> "feature_films"
            }
        }

        return Cs3PluginManifest(
            id = id,
            internalName = internalName,
            name = name,
            description = obj.optString("description").ifBlank {
                val repoHint = obj.optString("repositoryUrl").substringAfterLast('/')
                if (repoHint.isNotBlank()) "CloudStream 3 Provider · $repoHint" else "CloudStream 3 Provider"
            },
            version = obj.optInt("version", 1).coerceAtLeast(1),
            url = url,
            baseUrl = baseUrl.ifBlank { "https://archive.org" },
            lang = obj.optString("language").ifBlank { obj.optString("lang", "en") },
            tvTypes = tvTypes,
            iconUrl = obj.optString("iconUrl"),
            isNsfw = isNsfw,
            apiType = rawApiType,
            m3uUrl = obj.optString("m3uUrl"),
            rssUrl = obj.optString("rssUrl"),
            archiveCollection = archiveCollectionHint,
            searchUrlTemplate = obj.optString("searchUrlTemplate"),
            homeUrl = obj.optString("homeUrl"),
            itemRegex = obj.optString("itemRegex"),
            linkRegex = obj.optString("linkRegex"),
            streamRegex = obj.optString("streamRegex"),
            sizeBytes = obj.optLong("fileSize", 7066L).coerceAtLeast(2048L)
        ).let { if (status == 0) it.copy(description = "[Disabled upstream] ${it.description}") else it }
    }

    private fun toEntity(
        manifest: Cs3PluginManifest,
        repoUrl: String,
        isDownloaded: Boolean = true
    ): Cs3ExtensionEntity {
        val mappedCats = manifest.tvTypes.map { Cs3Category.fromTvType(it).name }.distinct().ifEmpty { listOf(Cs3Category.MOVIES.name) }
        return Cs3ExtensionEntity(
            id = manifest.id,
            internalName = manifest.internalName,
            name = manifest.name,
            description = manifest.description,
            repoUrl = repoUrl,
            baseUrl = manifest.baseUrl,
            language = manifest.lang,
            version = manifest.version,
            iconUrl = manifest.iconUrl,
            categoriesCsv = mappedCats.joinToString(","),
            isNsfw = manifest.isNsfw,
            isBuiltIn = false,
            isEnabled = isDownloaded,
            isDownloaded = isDownloaded,
            sizeBytes = manifest.sizeBytes,
            manifestJson = json.encodeToString(manifest),
            installedAt = System.currentTimeMillis()
        )
    }

    private fun toDescriptor(entity: Cs3ExtensionEntity): Cs3ProviderDescriptor {
        val manifest = runCatching {
            if (entity.manifestJson.isNotBlank()) json.decodeFromString<Cs3PluginManifest>(entity.manifestJson) else null
        }.getOrNull() ?: Cs3PluginManifest(
            id = entity.id,
            internalName = entity.internalName,
            name = entity.name,
            description = entity.description,
            version = entity.version,
            baseUrl = entity.baseUrl,
            lang = entity.language,
            iconUrl = entity.iconUrl,
            isNsfw = entity.isNsfw
        )
        val categories = entity.categoriesCsv.split(",")
            .mapNotNull { token -> runCatching { Cs3Category.valueOf(token.trim()) }.getOrNull() }
            .distinct()
            .ifEmpty { listOf(Cs3Category.MOVIES) }
        val backend = if (manifest.isCloudStreamPlugin()) {
            Cs3SourceBackend.CLOUDSTREAM_PLUGIN
        } else {
            runCatching { Cs3SourceBackend.valueOf(manifest.apiType) }
                .getOrDefault(Cs3SourceBackend.ARCHIVE_ORG)
        }

        return Cs3ProviderDescriptor(
            id = entity.id,
            internalName = entity.internalName,
            name = entity.name,
            description = entity.description,
            repoUrl = entity.repoUrl,
            baseUrl = entity.baseUrl,
            language = entity.language,
            version = entity.version,
            iconUrl = entity.iconUrl,
            categories = categories,
            isNsfw = entity.isNsfw,
            isBuiltIn = entity.isBuiltIn,
            isEnabled = entity.isEnabled,
            isDownloaded = entity.isDownloaded,
            sizeBytes = entity.sizeBytes,
            backend = backend,
            manifest = manifest
        )
    }

    private fun Cs3PluginManifest.isCloudStreamPlugin(): Boolean =
        apiType == Cs3SourceBackend.CLOUDSTREAM_PLUGIN.name ||
            url.endsWith(".cs3", ignoreCase = true)

    /** A CloudStream plugin archive is a ZIP that carries DEX bytecode. */
    /**
     * Reads the top-level `manifest.json` of a real CloudStream `.cs3` archive.
     * A plugin ZIP can also contain asset JSON files that happen to carry a
     * `name` field; those must never be mistaken for plugin descriptors.
     */
    private fun archiveRootManifest(bytes: ByteArray): Cs3PluginManifest? {
        if (bytes.size < 4 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) return null
        return runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var found: Cs3PluginManifest? = null
                var entry = zis.nextEntry
                while (entry != null && found == null) {
                    if (!entry.isDirectory && entry.name.equals("manifest.json", ignoreCase = true)) {
                        val text = stripBom(zis.readBytes().toString(Charsets.UTF_8)).trim()
                        found = parseJsonTextToManifests(text, "archive.cs3").firstOrNull()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
                found
            }
        }.getOrNull()
    }

    private fun ByteArray.looksLikeCloudStreamArchive(): Boolean {
        if (size < 4 || this[0] != 0x50.toByte() || this[1] != 0x4B.toByte()) return false
        return runCatching {
            ZipInputStream(ByteArrayInputStream(this)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory &&
                        (entry.name.endsWith(".dex", ignoreCase = true) ||
                            entry.name.equals("manifest.json", ignoreCase = true))
                    ) return@use true
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
                false
            }
        }.getOrDefault(false)
    }

    private fun stripBom(text: String): String = text.trimStart('\uFEFF')

    private fun fetchText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KDrive-CS3/1.4 (Android)")
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
    }

    private fun fetchBytes(url: String): ByteArray {
        // Plugins are DEX archives of a few MB; the repo-JSON timeouts are too
        // tight for a slow mobile connection.
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KDrive-CS3/1.4 (Android)")
            .build()
        return downloadClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return ByteArray(0)
            resp.body?.bytes() ?: ByteArray(0)
        }
    }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun resolveFileName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx).orEmpty()
            }
        }
        return uri.lastPathSegment.orEmpty()
    }

    companion object {
        const val BUILTIN_REPO_URL = "builtin://kdrive-cs3-core"
        const val BUILTIN_CURATED_REPO_URL = "builtin://kdrive-cs3-vault"
        const val PROVIDER_NONE_ID = "none"
        const val PROVIDER_RANDOM_ID = "random"
        private const val MAX_REPO_DEPTH = 3

        private val LEGACY_BUILTIN_IDS = setOf(
            "archive_cinema",
            "anime_toon_hub",
            "iptv_global_live",
            "audiobooks_librivox",
            "open_torrent_vault",
            "nasa_space_vault",
            "blender_open_movies",
            "prelinger_retro_reels"
        )

        private val BUILTIN_SHORTCODE_MAP = mapOf(
            "megarepo" to "https://raw.githubusercontent.com/self-similarity/MegaRepo/builds/repo.json",
            "phisherrepo" to "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json",
            "864" to "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json",
            "cspr" to "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json",
            "0094" to "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json",
            "hexated" to "https://raw.githubusercontent.com/hexated/cloudstream-extensions-hexated/builds/repo.json",
            "rowdy" to "https://raw.githubusercontent.com/Rowdy-Avocado/Rowdycado-Extensions/builds/repo.json",
            "rowdyrepo" to "https://raw.githubusercontent.com/Rowdy-Avocado/Rowdycado-Extensions/builds/repo.json",
            "likdev" to "https://raw.githubusercontent.com/LikDev-256/likdev256-extensions/builds/repo.json",
            "cnc" to "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/repo.json",
            "cncverse" to "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/repo.json",
            "storm" to "https://raw.githubusercontent.com/Stormunblessed/storm-ext/builds/repo.json",
            "kraptor" to "https://raw.githubusercontent.com/kraptor123/cs-kraptor/builds/repo.json"
        )
    }
}
