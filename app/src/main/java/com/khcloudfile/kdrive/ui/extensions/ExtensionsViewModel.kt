package com.khcloudfile.kdrive.ui.extensions

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.data.local.db.Cs3RepoEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginManager
import com.khcloudfile.kdrive.data.stream.cs3.Cs3ProviderDescriptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExtensionsUiState(
    val repos: List<Cs3RepoEntity> = emptyList(),
    val providers: List<Cs3ProviderDescriptor> = emptyList(),
    val showNsfwContent: Boolean = false,
    val isInstalling: Boolean = false,
    val isAddingRepo: Boolean = false,
    val downloadingIds: Set<String> = emptySet(),
    val statusMessage: String? = null
) {
    val downloadedEnabledCount: Int
        get() = providers.count { it.isDownloaded && it.isEnabled }

    val disabledCount: Int
        get() = providers.count { it.isDownloaded && !it.isEnabled }

    val notDownloadedCount: Int
        get() = providers.count { !it.isDownloaded }

    fun downloadedCountForRepo(repoUrl: String): Int =
        providers.count { it.repoUrl == repoUrl && it.isDownloaded }

    fun totalCountForRepo(repoUrl: String): Int =
        providers.count { it.repoUrl == repoUrl }
}

private data class ExtensionsBusySlice(
    val isInstalling: Boolean,
    val isAddingRepo: Boolean,
    val downloadingIds: Set<String>,
    val statusMessage: String?
)

class ExtensionsViewModel(
    private val pluginManager: Cs3PluginManager,
    private val sessionStore: SecureSessionStore
) : ViewModel() {

    private val isInstalling = MutableStateFlow(false)
    private val isAddingRepo = MutableStateFlow(false)
    private val downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    private val statusMessage = MutableStateFlow<String?>(null)

    private val busySliceFlow = combine(
        isInstalling,
        isAddingRepo,
        downloadingIds,
        statusMessage
    ) { installing, addingRepo, downloading, msg ->
        ExtensionsBusySlice(installing, addingRepo, downloading, msg)
    }

    val uiState: StateFlow<ExtensionsUiState> = combine(
        pluginManager.reposFlow,
        pluginManager.allProvidersFlow,
        sessionStore.showNsfwContent,
        busySliceFlow
    ) { repos, providers, showNsfw, busy ->
        ExtensionsUiState(
            repos = repos,
            providers = providers,
            showNsfwContent = showNsfw,
            isInstalling = busy.isInstalling,
            isAddingRepo = busy.isAddingRepo,
            downloadingIds = busy.downloadingIds,
            statusMessage = busy.statusMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExtensionsUiState())

    fun installCs3File(uri: Uri) {
        viewModelScope.launch {
            isInstalling.value = true
            isAddingRepo.value = true
            pluginManager.installCs3FromUri(uri)
                .onSuccess { desc ->
                    statusMessage.value = "Installed '${desc.name}' v${desc.version} — ready in Watch"
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Failed to install .cs3 plugin"
                }
            isAddingRepo.value = false
            isInstalling.value = false
        }
    }

    fun addRepositoryUrl(url: String) {
        viewModelScope.launch {
            isInstalling.value = true
            isAddingRepo.value = true
            pluginManager.addRepositoryOrFeed(url)
                .onSuccess { count ->
                    statusMessage.value = if (count == 1) {
                        "Added repository (1 provider enabled in Watch)"
                    } else {
                        "Added repository ($count providers loaded — tap Download to enable)"
                    }
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Failed to load repository"
                }
            isAddingRepo.value = false
            isInstalling.value = false
        }
    }

    fun downloadExtension(providerId: String) {
        viewModelScope.launch {
            downloadingIds.update { it + providerId }
            runCatching { pluginManager.downloadExtension(providerId) }
                .onSuccess { statusMessage.value = "Extension enabled for Watch tab" }
                .onFailure { statusMessage.value = it.message ?: "Failed to enable extension" }
            downloadingIds.update { it - providerId }
        }
    }

    fun downloadAllInRepo(repoUrl: String) {
        viewModelScope.launch {
            isInstalling.value = true
            runCatching { pluginManager.downloadAllInRepo(repoUrl) }
                .onSuccess { count ->
                    statusMessage.value = if (count <= 0) {
                        "No extensions to enable in this repository"
                    } else {
                        "Enabled $count extension(s) for Watch tab"
                    }
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Failed to enable extensions"
                }
            isInstalling.value = false
        }
    }

    fun toggleProviderEnabled(providerId: String, enabled: Boolean) {
        viewModelScope.launch {
            pluginManager.setProviderEnabled(providerId, enabled)
        }
    }

    fun uninstallProvider(providerId: String) {
        viewModelScope.launch {
            pluginManager.uninstallExtension(providerId)
            statusMessage.value = "Extension removed"
        }
    }

    fun removeRepository(repoUrl: String) {
        viewModelScope.launch {
            pluginManager.removeRepository(repoUrl)
            statusMessage.value = "Repository removed"
        }
    }

    fun setShowNsfwContent(enabled: Boolean) {
        sessionStore.setShowNsfwContent(enabled)
        statusMessage.value = if (enabled) "NSFW category enabled" else "NSFW content hidden"
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
