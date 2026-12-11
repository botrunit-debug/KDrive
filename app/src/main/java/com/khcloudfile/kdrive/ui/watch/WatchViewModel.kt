package com.khcloudfile.kdrive.ui.watch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ResolvedPlayback
import com.khcloudfile.kdrive.data.stream.cs3.Cs3CatalogRepository
import com.khcloudfile.kdrive.data.stream.cs3.Cs3Category
import com.khcloudfile.kdrive.data.stream.cs3.Cs3HomeSection
import com.khcloudfile.kdrive.data.stream.cs3.Cs3MediaDetail
import com.khcloudfile.kdrive.data.stream.cs3.Cs3MediaItem
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginManager
import com.khcloudfile.kdrive.data.stream.cs3.Cs3ProviderDescriptor
import com.khcloudfile.kdrive.worker.TransferScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WatchPlaybackLaunch(
    val fileEntity: CloudFileEntity,
    val episodes: List<Cs3Episode>,
    val episodeIndex: Int,
    val resolvedPlayback: Cs3ResolvedPlayback
)

data class WatchUiState(
    val selectedProviderMode: String = Cs3PluginManager.PROVIDER_NONE_ID,
    val activeProvider: Cs3ProviderDescriptor? = null,
    val availableProviders: List<Cs3ProviderDescriptor> = emptyList(),
    val showNsfw: Boolean = false,
    val visibleCategories: List<Cs3Category> = Cs3Category.visibleCategories(false),
    val selectedCategory: Cs3Category = Cs3Category.ALL,
    val watchlistIds: Set<String> = emptySet(),
    val heroItems: List<Cs3MediaItem> = emptyList(),
    val sections: List<Cs3HomeSection> = emptyList(),
    val isLoadingFeed: Boolean = false,
    val feedError: String? = null,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<Cs3MediaItem> = emptyList(),
    val activeDetail: Cs3MediaDetail? = null,
    val isLoadingDetail: Boolean = false,
    val isResolvingPlayback: Boolean = false,
    val playbackLaunch: WatchPlaybackLaunch? = null,
    val statusMessage: String? = null
) {
    val isNoneSelected: Boolean
        get() = selectedProviderMode == Cs3PluginManager.PROVIDER_NONE_ID || activeProvider == null

    val isRandomSelected: Boolean
        get() = selectedProviderMode == Cs3PluginManager.PROVIDER_RANDOM_ID

    val floatingProviderLabel: String
        get() = when {
            selectedProviderMode == Cs3PluginManager.PROVIDER_NONE_ID -> "None"
            selectedProviderMode == Cs3PluginManager.PROVIDER_RANDOM_ID -> activeProvider?.name ?: "Random"
            else -> activeProvider?.name ?: "None"
        }
}

private data class WatchFeedSlice(
    val selectedCategory: Cs3Category,
    val heroItems: List<Cs3MediaItem>,
    val sections: List<Cs3HomeSection>,
    val isLoadingFeed: Boolean,
    val feedError: String?
)

private data class WatchSearchSlice(
    val isSearchOpen: Boolean,
    val searchQuery: String,
    val isSearching: Boolean,
    val searchResults: List<Cs3MediaItem>
)

private data class WatchModalSlice(
    val activeDetail: Cs3MediaDetail?,
    val isLoadingDetail: Boolean,
    val isResolvingPlayback: Boolean,
    val playbackLaunch: WatchPlaybackLaunch?,
    val statusMessage: String?
)

private data class WatchProviderPrefsSlice(
    val selectedMode: String,
    val activeProvider: Cs3ProviderDescriptor?,
    val enabledProviders: List<Cs3ProviderDescriptor>,
    val showNsfw: Boolean,
    val watchlistIds: Set<String>
)

class WatchViewModel(
    private val pluginManager: Cs3PluginManager,
    private val catalogRepository: Cs3CatalogRepository,
    private val sessionStore: SecureSessionStore,
    private val transferScheduler: TransferScheduler
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(Cs3Category.ALL)
    private val randomRollNonce = MutableStateFlow(0)
    private val heroItems = MutableStateFlow<List<Cs3MediaItem>>(emptyList())
    private val sections = MutableStateFlow<List<Cs3HomeSection>>(emptyList())
    private val isLoadingFeed = MutableStateFlow(false)
    private val feedError = MutableStateFlow<String?>(null)

    private val isSearchOpen = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val isSearching = MutableStateFlow(false)
    private val searchResults = MutableStateFlow<List<Cs3MediaItem>>(emptyList())

    private val activeDetail = MutableStateFlow<Cs3MediaDetail?>(null)
    private val isLoadingDetail = MutableStateFlow(false)
    private val isResolvingPlayback = MutableStateFlow(false)
    private val playbackLaunch = MutableStateFlow<WatchPlaybackLaunch?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    private var feedJob: Job? = null
    private var searchJob: Job? = null

    private val resolvedActiveProviderFlow = combine(
        pluginManager.selectedProviderModeFlow,
        pluginManager.enabledProvidersFlow,
        randomRollNonce
    ) { mode, enabled, nonce ->
        when (mode) {
            Cs3PluginManager.PROVIDER_NONE_ID -> null
            Cs3PluginManager.PROVIDER_RANDOM_ID -> {
                if (enabled.isEmpty()) null else enabled[nonce.mod(enabled.size)]
            }
            else -> enabled.firstOrNull { it.id == mode } ?: enabled.firstOrNull()
        }
    }

    private val feedSliceFlow = combine(
        selectedCategory,
        heroItems,
        sections,
        isLoadingFeed,
        feedError
    ) { cat, hero, secs, loading, err ->
        WatchFeedSlice(cat, hero, secs, loading, err)
    }

    private val searchSliceFlow = combine(
        isSearchOpen,
        searchQuery,
        isSearching,
        searchResults
    ) { open, q, searching, results ->
        WatchSearchSlice(open, q, searching, results)
    }

    private val modalSliceFlow = combine(
        activeDetail,
        isLoadingDetail,
        isResolvingPlayback,
        playbackLaunch,
        statusMessage
    ) { detail, loadingDetail, resolving, launch, msg ->
        WatchModalSlice(detail, loadingDetail, resolving, launch, msg)
    }

    private val providerAndPrefsFlow = combine(
        pluginManager.selectedProviderModeFlow,
        resolvedActiveProviderFlow,
        pluginManager.enabledProvidersFlow,
        sessionStore.showNsfwContent,
        catalogRepository.watchlistFlow
    ) { mode, active, enabled, showNsfw, watchlist ->
        WatchProviderPrefsSlice(
            selectedMode = mode,
            activeProvider = active,
            enabledProviders = enabled,
            showNsfw = showNsfw,
            watchlistIds = watchlist.map { it.id }.toSet()
        )
    }

    val uiState: StateFlow<WatchUiState> = combine(
        providerAndPrefsFlow,
        feedSliceFlow,
        searchSliceFlow,
        modalSliceFlow
    ) { prefs, feed, search, modal ->
        val safeCat = if (!prefs.showNsfw && feed.selectedCategory.isAdult) Cs3Category.ALL else feed.selectedCategory
        WatchUiState(
            selectedProviderMode = prefs.selectedMode,
            activeProvider = prefs.activeProvider,
            availableProviders = prefs.enabledProviders,
            showNsfw = prefs.showNsfw,
            visibleCategories = Cs3Category.visibleCategories(prefs.showNsfw),
            selectedCategory = safeCat,
            watchlistIds = prefs.watchlistIds,
            heroItems = feed.heroItems,
            sections = feed.sections,
            isLoadingFeed = feed.isLoadingFeed,
            feedError = feed.feedError,
            isSearchOpen = search.isSearchOpen,
            searchQuery = search.searchQuery,
            isSearching = search.isSearching,
            searchResults = search.searchResults,
            activeDetail = modal.activeDetail,
            isLoadingDetail = modal.isLoadingDetail,
            isResolvingPlayback = modal.isResolvingPlayback,
            playbackLaunch = modal.playbackLaunch,
            statusMessage = modal.statusMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WatchUiState())

    init {
        viewModelScope.launch {
            combine(
                pluginManager.selectedProviderModeFlow,
                resolvedActiveProviderFlow,
                selectedCategory,
                sessionStore.showNsfwContent
            ) { mode, provider, category, showNsfw ->
                Quad(mode, provider, category, showNsfw)
            }.collect { (mode, provider, category, showNsfw) ->
                if (mode == Cs3PluginManager.PROVIDER_NONE_ID) {
                    feedJob?.cancel()
                    isLoadingFeed.value = false
                    heroItems.value = emptyList()
                    sections.value = emptyList()
                    feedError.value = null
                } else if (provider != null) {
                    val effectiveCat = if (!showNsfw && category.isAdult) {
                        selectedCategory.value = Cs3Category.ALL
                        Cs3Category.ALL
                    } else category
                    loadFeed(provider, effectiveCat, showNsfw, forceRefresh = false)
                } else {
                    feedJob?.cancel()
                    isLoadingFeed.value = false
                    heroItems.value = emptyList()
                    sections.value = emptyList()
                    feedError.value = null
                }
            }
        }
    }

    fun selectProvider(providerId: String) {
        if (providerId == Cs3PluginManager.PROVIDER_RANDOM_ID) {
            randomRollNonce.value = randomRollNonce.value + 1
        }
        pluginManager.selectActiveProvider(providerId)
    }

    fun selectCategory(category: Cs3Category) {
        if (category.isAdult && !sessionStore.showNsfwContent.value) {
            statusMessage.value = "Enable 'Show NSFW Content' in Extensions menu first"
            return
        }
        selectedCategory.value = category
    }

    fun refreshFeed() {
        val provider = uiState.value.activeProvider ?: return
        loadFeed(provider, selectedCategory.value, sessionStore.showNsfwContent.value, forceRefresh = true)
    }

    private fun loadFeed(
        provider: Cs3ProviderDescriptor,
        category: Cs3Category,
        includeNsfw: Boolean,
        forceRefresh: Boolean
    ) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            isLoadingFeed.value = true
            feedError.value = null
            catalogRepository.loadHomeFeed(provider, category, includeNsfw, forceRefresh)
                .onSuccess { feed ->
                    heroItems.value = feed.heroItems
                    sections.value = feed.sections
                    if (feed.sections.isEmpty() && feed.heroItems.isEmpty()) {
                        feedError.value = "No items found for ${category.label} in ${provider.name}"
                    }
                }
                .onFailure { err ->
                    feedError.value = err.message ?: "Unable to load ${provider.name}"
                }
            isLoadingFeed.value = false
        }
    }

    fun openGlobalSearch() {
        isSearchOpen.value = true
    }

    fun closeGlobalSearch() {
        isSearchOpen.value = false
        searchQuery.value = ""
        searchResults.value = emptyList()
        searchJob?.cancel()
    }

    fun updateSearchQuery(q: String) {
        searchQuery.value = q
        if (q.isBlank()) {
            searchResults.value = emptyList()
            isSearching.value = false
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            isSearching.value = true
            val results = catalogRepository.globalSearch(q, sessionStore.showNsfwContent.value)
            searchResults.value = results
            isSearching.value = false
        }
    }

    fun submitSearchNow() {
        val q = searchQuery.value.trim()
        if (q.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            isSearching.value = true
            searchResults.value = catalogRepository.globalSearch(q, sessionStore.showNsfwContent.value)
            isSearching.value = false
        }
    }

    fun openMediaItem(item: Cs3MediaItem) {
        viewModelScope.launch {
            isLoadingDetail.value = true
            activeDetail.value = Cs3MediaDetail(
                item = item,
                plot = item.plot.ifBlank { "Fetching details & scraping stream sources via CS3..." },
                genres = listOf(item.category.label, item.providerName),
                episodes = emptyList(),
                directServers = emptyList(),
                isInWatchlist = item.id in uiState.value.watchlistIds
            )
            catalogRepository.loadMediaDetail(item)
                .onSuccess { detail ->
                    activeDetail.value = detail
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Could not load details"
                }
            isLoadingDetail.value = false
        }
    }

    fun playMediaItemDirectly(item: Cs3MediaItem) {
        viewModelScope.launch {
            isResolvingPlayback.value = true
            catalogRepository.loadMediaDetail(item)
                .onSuccess { detail ->
                    val targetEp = detail.episodes.firstOrNull()
                    if (targetEp == null) {
                        isResolvingPlayback.value = false
                        activeDetail.value = detail
                        statusMessage.value = "Select an episode or mirror"
                        return@onSuccess
                    }
                    catalogRepository.resolveEpisodePlayback(targetEp, detail.item)
                        .onSuccess { resolved ->
                            val updatedEpisodes = detail.episodes.mapIndexed { idx, ep ->
                                if (idx == 0) ep.copy(networkUrl = resolved.activeUrl, servers = resolved.servers) else ep
                            }
                            val playerEntity = catalogRepository.toPlayerEntity(detail.item, targetEp, resolved)
                            catalogRepository.recordWatchHistory(
                                item = detail.item,
                                episodeTitle = targetEp.title,
                                streamUrl = resolved.activeUrl
                            )
                            playbackLaunch.value = WatchPlaybackLaunch(
                                fileEntity = playerEntity,
                                episodes = updatedEpisodes,
                                episodeIndex = 0,
                                resolvedPlayback = resolved
                            )
                        }
                        .onFailure { err ->
                            statusMessage.value = err.message ?: "CS3 Extractor could not resolve stream"
                        }
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Unable to fetch stream sources"
                }
            isResolvingPlayback.value = false
        }
    }

    fun closeDetail() {
        activeDetail.value = null
    }

    fun toggleWatchlist(item: Cs3MediaItem) {
        viewModelScope.launch {
            val saved = catalogRepository.toggleWatchlist(item)
            activeDetail.value = activeDetail.value?.let {
                if (it.item.id == item.id) it.copy(isInWatchlist = saved) else it
            }
            statusMessage.value = if (saved) "Added to Watchlist" else "Removed from Watchlist"
        }
    }

    fun playEpisode(detail: Cs3MediaDetail, episodeIndex: Int = 0) {
        val episodes = detail.episodes
        val targetEpisode = episodes.getOrNull(episodeIndex)
        if (targetEpisode == null) {
            statusMessage.value = "No playable episodes found"
            return
        }
        viewModelScope.launch {
            isResolvingPlayback.value = true
            catalogRepository.resolveEpisodePlayback(targetEpisode, detail.item)
                .onSuccess { resolved ->
                    val updatedEpisodes = episodes.mapIndexed { idx, ep ->
                        if (idx == episodeIndex) {
                            ep.copy(networkUrl = resolved.activeUrl, servers = resolved.servers)
                        } else ep
                    }
                    val playerEntity = catalogRepository.toPlayerEntity(detail.item, targetEpisode, resolved)
                    catalogRepository.recordWatchHistory(
                        item = detail.item,
                        episodeTitle = targetEpisode.title,
                        streamUrl = resolved.activeUrl
                    )
                    playbackLaunch.value = WatchPlaybackLaunch(
                        fileEntity = playerEntity,
                        episodes = updatedEpisodes,
                        episodeIndex = episodeIndex,
                        resolvedPlayback = resolved
                    )
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "CS3 Extractor could not resolve stream"
                }
            isResolvingPlayback.value = false
        }
    }

    fun downloadMediaItem(item: Cs3MediaItem) {
        viewModelScope.launch {
            isResolvingPlayback.value = true
            catalogRepository.loadMediaDetail(item)
                .onSuccess { detail ->
                    val targetEp = detail.episodes.firstOrNull()
                    if (targetEp == null) {
                        statusMessage.value = "No downloadable sources found"
                        return@onSuccess
                    }
                    catalogRepository.resolveEpisodePlayback(targetEp, detail.item)
                        .onSuccess { resolved ->
                            val entity = catalogRepository.toPlayerEntity(detail.item, targetEp, resolved)
                            if (entity.remoteFileId.startsWith("http://", true) ||
                                entity.remoteFileId.startsWith("https://", true)
                            ) {
                                transferScheduler.enqueueWatchDownload(entity, resolved.headers)
                                statusMessage.value = "Queued in Transfers: ${entity.name}"
                            } else {
                                statusMessage.value = "No direct download URL available"
                            }
                        }
                        .onFailure { err ->
                            statusMessage.value = err.message ?: "Unable to resolve download link"
                        }
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Unable to fetch media details"
                }
            isResolvingPlayback.value = false
        }
    }

    fun downloadEpisode(detail: Cs3MediaDetail, episodeIndex: Int = 0) {
        val targetEpisode = detail.episodes.getOrNull(episodeIndex)
        if (targetEpisode == null) {
            statusMessage.value = "No downloadable episode selected"
            return
        }
        viewModelScope.launch {
            isResolvingPlayback.value = true
            catalogRepository.resolveEpisodePlayback(targetEpisode, detail.item)
                .onSuccess { resolved ->
                    val entity = catalogRepository.toPlayerEntity(detail.item, targetEpisode, resolved)
                    if (entity.remoteFileId.startsWith("http://", true) ||
                        entity.remoteFileId.startsWith("https://", true)
                    ) {
                        transferScheduler.enqueueWatchDownload(entity, resolved.headers)
                        statusMessage.value = "Queued in Transfers: ${entity.name}"
                    } else {
                        statusMessage.value = "No direct download URL available"
                    }
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Unable to resolve download link"
                }
            isResolvingPlayback.value = false
        }
    }

    fun closePlayback() {
        playbackLaunch.value = null
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
