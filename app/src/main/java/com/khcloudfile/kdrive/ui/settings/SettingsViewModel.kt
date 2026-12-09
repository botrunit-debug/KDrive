package com.khcloudfile.kdrive.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.core.AppLanguage
import com.khcloudfile.kdrive.core.AppSortOrder
import com.khcloudfile.kdrive.core.AutoLockTimeout
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.FontSizeOption
import com.khcloudfile.kdrive.core.NetworkRule
import com.khcloudfile.kdrive.core.StorageBackendMode
import com.khcloudfile.kdrive.core.TelegramAccountSlot
import com.khcloudfile.kdrive.core.ThemeMode
import com.khcloudfile.kdrive.core.UploadPhotoQuality
import com.khcloudfile.kdrive.core.UploadVideoResolution
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.FolderEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.telegram.ChatFolderUi
import com.khcloudfile.kdrive.data.telegram.MessagesRepository
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import com.khcloudfile.kdrive.data.telegram.TelegramFullProfileInfo
import com.khcloudfile.kdrive.data.telegram.TelegramSessionInfo
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.data.telegram.TelegramUserProfile
import com.khcloudfile.kdrive.worker.TransferScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi

data class StorageBreakdown(
    val totalBytes: Long = 0L,
    val totalCount: Int = 0,
    val photosBytes: Long = 0L,
    val photosCount: Int = 0,
    val videosBytes: Long = 0L,
    val videosCount: Int = 0,
    val docsBytes: Long = 0L,
    val docsCount: Int = 0,
    val otherBytes: Long = 0L,
    val otherCount: Int = 0
)

data class SettingsUiState(
    val profile: TelegramUserProfile? = null,
    val fullProfileInfo: TelegramFullProfileInfo = TelegramFullProfileInfo(),
    val accounts: List<TelegramAccountSlot> = emptyList(),
    val activeAccountId: String = SecureSessionStore.DEFAULT_ACCOUNT_SLOT,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val amoledBlack: Boolean = false,
    val doodleWallpaperEnabled: Boolean = true,
    val gradientBubblesEnabled: Boolean = true,
    val chatAnimationsEnabled: Boolean = true,
    val defaultSortOrder: AppSortOrder = AppSortOrder.DATE,
    val gridColumns: Int = 2,
    val appLanguage: AppLanguage = AppLanguage.EN,
    val fontSizeOption: FontSizeOption = FontSizeOption.NORMAL,
    val notificationsEnabled: Boolean = true,
    val accountMuted: Boolean = false,
    val accountTurnedOff: Boolean = false,
    val accountHidden: Boolean = false,
    val powerSavingAnimationsDisabled: Boolean = false,
    val lastSeenPrivacy: String = "EVERYBODY",
    val chatFolders: List<ChatFolderUi> = emptyList(),
    val storageMode: StorageBackendMode = StorageBackendMode.SAVED_MESSAGES,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val hasPinConfigured: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val cameraBackupEnabled: Boolean = false,
    val cameraBackupRule: NetworkRule = NetworkRule.WIFI_ONLY,
    val cameraBackupFolderLabel: String = "Not selected",
    val autoDownloadRule: NetworkRule = NetworkRule.WIFI_ONLY,
    val batterySaverEnabled: Boolean = true,
    val uploadPhotoQuality: UploadPhotoQuality = UploadPhotoQuality.ORIGINAL,
    val uploadVideoResolution: UploadVideoResolution = UploadVideoResolution.ORIGINAL,
    val downloadLocationLabel: String = "Internal/Downloads/KDrive (Default)",
    val localIndexOnly: Boolean = false,
    val storageBreakdown: StorageBreakdown = StorageBreakdown(),
    val trashFiles: List<CloudFileEntity> = emptyList(),
    val secretFiles: List<CloudFileEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val activeSessions: List<TelegramSessionInfo> = emptyList(),
    val isLoadingSessions: Boolean = false,
    val localCacheBytes: Long = 0L,
    val statusMessage: String? = null
)

class SettingsViewModel(
    private val tdLibManager: TdLibManager,
    private val sessionStore: SecureSessionStore,
    private val storageRepository: TelegramStorageRepository,
    private val messagesRepository: MessagesRepository,
    private val deviceStorageHelper: DeviceStorageHelper,
    private val transferScheduler: TransferScheduler
) : ViewModel() {

    private val cacheBytes = MutableStateFlow(deviceStorageHelper.getCacheSizeBytes())
    private val statusMsg = MutableStateFlow<String?>(null)
    private val sessionsList = MutableStateFlow<List<TelegramSessionInfo>>(emptyList())
    private val loadingSessions = MutableStateFlow(false)

    init {
        refreshProfileDetails()
    }

    private val accountFlow = combine(
        tdLibManager.userProfile,
        tdLibManager.fullProfileInfo,
        sessionStore.accounts,
        sessionStore.activeAccountId,
        sessionStore.storageMode,
        sessionStore.localIndexOnly
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        AccountSlice(
            profile = values[0] as TelegramUserProfile?,
            fullProfile = values[1] as TelegramFullProfileInfo,
            accounts = values[2] as List<TelegramAccountSlot>,
            activeId = values[3] as String,
            mode = values[4] as StorageBackendMode,
            localOnly = values[5] as Boolean
        )
    }

    private val securityFlow = combine(
        sessionStore.appLockEnabled,
        sessionStore.biometricEnabled,
        sessionStore.autoLockTimeout,
        sessionsList,
        loadingSessions,
        sessionStore.lastSeenPrivacy
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SecuritySlice(
            lock = values[0] as Boolean,
            bio = values[1] as Boolean,
            timeout = values[2] as AutoLockTimeout,
            sessions = values[3] as List<TelegramSessionInfo>,
            loading = values[4] as Boolean,
            lastSeenPrivacy = values[5] as String
        )
    }

    private val transferPrefsFlow = combine(
        sessionStore.cameraBackupEnabled,
        sessionStore.cameraBackupRule,
        sessionStore.cameraBackupTreeUri,
        sessionStore.autoDownloadRule,
        sessionStore.batterySaverEnabled
    ) { camOn, camRule, camTree, dlRule, bat ->
        TransferPrefsSlice(camOn, camRule, camTree, dlRule, bat)
    }

    private val qualityAndUiFlow = combine(
        sessionStore.uploadPhotoQuality,
        sessionStore.uploadVideoResolution,
        sessionStore.customDownloadTreeUri,
        sessionStore.themeMode,
        sessionStore.amoledBlack
    ) { photoQ, vidRes, dlTree, theme, amoled ->
        QualityUiSlice(photoQ, vidRes, dlTree, theme, amoled)
    }

    private val turboUiFlow = combine(
        sessionStore.doodleWallpaperEnabled,
        sessionStore.gradientBubblesEnabled,
        sessionStore.chatAnimationsEnabled,
        sessionStore.accountMuted,
        sessionStore.accountTurnedOff,
        sessionStore.accountHidden,
        sessionStore.powerSavingAnimationsDisabled,
        messagesRepository.chatFolders
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        TurboUiSlice(
            doodle = values[0] as Boolean,
            gradients = values[1] as Boolean,
            animations = values[2] as Boolean,
            muted = values[3] as Boolean,
            turnedOff = values[4] as Boolean,
            hidden = values[5] as Boolean,
            powerSavingNoAnim = values[6] as Boolean,
            chatFolders = values[7] as List<ChatFolderUi>
        )
    }

    private val generalFlow = combine(
        sessionStore.defaultSortOrder,
        sessionStore.gridColumns,
        sessionStore.appLanguage,
        sessionStore.fontSizeOption,
        sessionStore.notificationsEnabled
    ) { sort, cols, lang, font, notif ->
        GeneralSlice(sort, cols, lang, font, notif)
    }

    private val dataFlow = combine(
        storageRepository.allFiles,
        storageRepository.trashFiles,
        storageRepository.secretFiles,
        storageRepository.allFolders,
        cacheBytes,
        statusMsg
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<CloudFileEntity>
        @Suppress("UNCHECKED_CAST")
        val trash = values[1] as List<CloudFileEntity>
        @Suppress("UNCHECKED_CAST")
        val secret = values[2] as List<CloudFileEntity>
        @Suppress("UNCHECKED_CAST")
        val folders = values[3] as List<FolderEntity>
        val cache = values[4] as Long
        val msg = values[5] as String?
        DataSlice(all, trash, secret, folders, cache, msg)
    }

    private val prefsCombinedFlow = combine(
        transferPrefsFlow,
        qualityAndUiFlow,
        generalFlow,
        turboUiFlow
    ) { tr, qui, gen, turbo ->
        SettingsPrefsCombined(tr, qui, gen, turbo)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        accountFlow,
        securityFlow,
        prefsCombinedFlow,
        dataFlow
    ) { acc, sec, prefs, dat ->
        val tr = prefs.tr
        val qui = prefs.qui
        val gen = prefs.gen
        val turbo = prefs.turbo

        var pBytes = 0L; var pCount = 0
        var vBytes = 0L; var vCount = 0
        var dBytes = 0L; var dCount = 0
        var oBytes = 0L; var oCount = 0
        dat.allFiles.forEach { f ->
            when (f.category) {
                FileCategory.IMAGE.name -> { pBytes += f.sizeBytes; pCount++ }
                FileCategory.VIDEO.name -> { vBytes += f.sizeBytes; vCount++ }
                FileCategory.PDF.name, FileCategory.DOCUMENT.name -> { dBytes += f.sizeBytes; dCount++ }
                else -> { oBytes += f.sizeBytes; oCount++ }
            }
        }

        SettingsUiState(
            profile = acc.profile,
            fullProfileInfo = acc.fullProfile,
            accounts = acc.accounts,
            activeAccountId = acc.activeId,
            themeMode = qui.theme,
            amoledBlack = qui.amoled,
            doodleWallpaperEnabled = turbo.doodle,
            gradientBubblesEnabled = turbo.gradients,
            chatAnimationsEnabled = turbo.animations,
            defaultSortOrder = gen.sort,
            gridColumns = gen.cols,
            appLanguage = gen.lang,
            fontSizeOption = gen.font,
            notificationsEnabled = gen.notif,
            accountMuted = turbo.muted,
            accountTurnedOff = turbo.turnedOff,
            accountHidden = turbo.hidden,
            powerSavingAnimationsDisabled = turbo.powerSavingNoAnim,
            lastSeenPrivacy = sec.lastSeenPrivacy,
            chatFolders = turbo.chatFolders,
            storageMode = acc.mode,
            appLockEnabled = sec.lock,
            biometricEnabled = sec.bio,
            hasPinConfigured = sessionStore.hasPinConfigured(),
            autoLockTimeout = sec.timeout,
            cameraBackupEnabled = tr.camOn,
            cameraBackupRule = tr.camRule,
            cameraBackupFolderLabel = if (tr.camTree.isNullOrBlank()) "Tap to choose Camera/DCIM folder" else deviceStorageHelper.formatTreeUriLabel(tr.camTree),
            autoDownloadRule = tr.dlRule,
            batterySaverEnabled = tr.bat,
            uploadPhotoQuality = qui.photoQ,
            uploadVideoResolution = qui.vidRes,
            downloadLocationLabel = deviceStorageHelper.formatTreeUriLabel(qui.dlTree),
            localIndexOnly = acc.localOnly,
            storageBreakdown = StorageBreakdown(
                totalBytes = dat.allFiles.sumOf { it.sizeBytes },
                totalCount = dat.allFiles.size,
                photosBytes = pBytes,
                photosCount = pCount,
                videosBytes = vBytes,
                videosCount = vCount,
                docsBytes = dBytes,
                docsCount = dCount,
                otherBytes = oBytes,
                otherCount = oCount
            ),
            trashFiles = dat.trashFiles,
            secretFiles = dat.secretFiles,
            folders = dat.folders,
            activeSessions = sec.sessions,
            isLoadingSessions = sec.loading,
            localCacheBytes = dat.cacheBytes,
            statusMessage = dat.msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    // 1. Account & Profile
    fun refreshProfileDetails() {
        viewModelScope.launch {
            tdLibManager.fetchCurrentUser()
            tdLibManager.fetchCurrentUserFullProfile()
            val privacy = tdLibManager.getLastSeenPrivacy()
            sessionStore.setLastSeenPrivacy(privacy)
        }
    }

    fun addNewAccount() {
        viewModelScope.launch { tdLibManager.addNewAccount() }
    }

    fun setProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            val staged = runCatching { deviceStorageHelper.stageContentUri(uri) }.getOrNull()
            if (staged == null) {
                statusMsg.value = "Could not read selected image"
                return@launch
            }
            tdLibManager.setProfilePhoto(staged.file.absolutePath)
                .onSuccess { statusMsg.value = "Profile photo updated" }
                .onFailure { statusMsg.value = it.message ?: "Failed to update photo" }
        }
    }

    fun updateProfileInfo(firstName: String, lastName: String, bio: String, username: String) {
        viewModelScope.launch {
            val cleanFirst = firstName.trim()
            if (cleanFirst.isEmpty()) {
                statusMsg.value = "First name cannot be empty"
                return@launch
            }
            val current = uiState.value.profile
            val currentBio = uiState.value.fullProfileInfo.bio
            var hadError: String? = null

            if (current?.firstName != cleanFirst || current.lastName != lastName.trim()) {
                tdLibManager.updateName(cleanFirst, lastName.trim())
                    .onFailure { hadError = it.message ?: "Could not update name" }
            }
            if (currentBio != bio.trim()) {
                tdLibManager.updateBio(bio.trim())
                    .onFailure { hadError = it.message ?: "Could not update bio" }
            }
            val cleanUser = username.trim().removePrefix("@")
            if (cleanUser != current?.username.orEmpty()) {
                tdLibManager.updateUsername(cleanUser)
                    .onFailure { hadError = it.message ?: "Could not update username" }
            }
            statusMsg.value = hadError ?: "Profile updated"
        }
    }

    // Account Quick Controls (Sound / Mute Popup)
    fun toggleAccountMuted() {
        val next = !sessionStore.accountMuted.value
        sessionStore.setAccountMuted(next)
        viewModelScope.launch {
            tdLibManager.setGlobalMuteAllScopes(next)
                .onSuccess {
                    statusMsg.value = if (next) "Account notifications muted" else "Account notifications unmuted"
                }
                .onFailure {
                    statusMsg.value = if (next) "Account muted locally" else "Account unmuted"
                }
        }
    }

    fun toggleAccountTurnedOff() {
        val next = !sessionStore.accountTurnedOff.value
        sessionStore.setAccountTurnedOff(next)
        statusMsg.value = if (next) "Account background notifications turned off" else "Account active"
    }

    fun toggleAccountHidden() {
        val next = !sessionStore.accountHidden.value
        sessionStore.setAccountHidden(next)
        statusMsg.value = if (next) "Account preview hidden" else "Account visible"
    }

    fun setScopeMuted(scope: TdApi.NotificationSettingsScope, mute: Boolean) {
        viewModelScope.launch {
            tdLibManager.setScopeMuted(scope, mute)
                .onSuccess { statusMsg.value = if (mute) "Scope muted" else "Scope unmuted" }
                .onFailure { statusMsg.value = it.message ?: "Could not update notification scope" }
        }
    }

    fun setLastSeenPrivacy(mode: String) {
        viewModelScope.launch {
            tdLibManager.setLastSeenPrivacy(mode)
                .onSuccess { statusMsg.value = "Last seen privacy updated" }
                .onFailure { statusMsg.value = it.message ?: "Could not update privacy rule" }
        }
    }

    // Chat Folders CRUD
    fun createChatFolder(
        title: String,
        includeContacts: Boolean,
        includeNonContacts: Boolean,
        includeBots: Boolean,
        includeGroups: Boolean,
        includeChannels: Boolean,
        excludeMuted: Boolean
    ) {
        viewModelScope.launch {
            messagesRepository.createChatFolder(
                title = title,
                includeContacts = includeContacts,
                includeNonContacts = includeNonContacts,
                includeBots = includeBots,
                includeGroups = includeGroups,
                includeChannels = includeChannels,
                excludeMuted = excludeMuted
            )
                .onSuccess { statusMsg.value = "Folder '$title' created" }
                .onFailure { statusMsg.value = it.message ?: "Could not create folder" }
        }
    }

    fun editChatFolder(
        folderId: Int,
        title: String,
        includeContacts: Boolean,
        includeNonContacts: Boolean,
        includeBots: Boolean,
        includeGroups: Boolean,
        includeChannels: Boolean,
        excludeMuted: Boolean
    ) {
        viewModelScope.launch {
            messagesRepository.editChatFolder(
                folderId = folderId,
                title = title,
                includeContacts = includeContacts,
                includeNonContacts = includeNonContacts,
                includeBots = includeBots,
                includeGroups = includeGroups,
                includeChannels = includeChannels,
                excludeMuted = excludeMuted
            )
                .onSuccess { statusMsg.value = "Folder '$title' updated" }
                .onFailure { statusMsg.value = it.message ?: "Could not update folder" }
        }
    }

    fun deleteChatFolder(folderId: Int) {
        viewModelScope.launch {
            messagesRepository.deleteChatFolder(folderId)
                .onSuccess { statusMsg.value = "Folder deleted" }
                .onFailure { statusMsg.value = it.message ?: "Could not delete folder" }
        }
    }

    fun enableAppLockPin(pin: String, enableBiometric: Boolean) {
        sessionStore.setAppLockPin(pin, enableBiometric)
        statusMsg.value = "App lock enabled"
    }

    fun setBiometricEnabled(enabled: Boolean) = sessionStore.setBiometricEnabled(enabled)

    fun disableAppLock() {
        sessionStore.disableAppLock()
        statusMsg.value = "App lock disabled"
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        sessionStore.setAutoLockTimeout(timeout)
        statusMsg.value = "Auto-lock set to ${timeout.label}"
    }

    fun logout(wipeAllLocalData: Boolean) {
        viewModelScope.launch {
            if (wipeAllLocalData) {
                storageRepository.clearLocalIndex()
                deviceStorageHelper.clearLocalFileCache()
            }
            tdLibManager.logout(wipeAllLocalData = wipeAllLocalData)
        }
    }

    // 2. Transfers & Sync
    fun setCameraBackupEnabled(enabled: Boolean) {
        sessionStore.setCameraBackupEnabled(enabled)
        transferScheduler.syncCameraBackupSchedule()
        statusMsg.value = if (enabled) "Camera auto-backup enabled" else "Camera auto-backup paused"
    }

    fun setCameraBackupRule(rule: NetworkRule) {
        sessionStore.setCameraBackupRule(rule)
        transferScheduler.syncCameraBackupSchedule()
    }

    fun setCameraBackupTreeUri(uri: Uri) {
        sessionStore.setCameraBackupTreeUri(uri.toString())
        sessionStore.setCameraBackupEnabled(true)
        transferScheduler.syncCameraBackupSchedule()
        statusMsg.value = "Camera backup folder updated"
    }

    fun backupCameraNow() {
        transferScheduler.triggerCameraBackupNow()
        statusMsg.value = "Scanning camera folder for new media..."
    }

    fun setAutoDownloadRule(rule: NetworkRule) = sessionStore.setAutoDownloadRule(rule)
    fun setBatterySaverEnabled(enabled: Boolean) = sessionStore.setBatterySaverEnabled(enabled)
    fun setPowerSavingAnimationsDisabled(enabled: Boolean) = sessionStore.setPowerSavingAnimationsDisabled(enabled)

    fun clearCache() {
        deviceStorageHelper.clearLocalFileCache()
        cacheBytes.value = deviceStorageHelper.getCacheSizeBytes()
        statusMsg.value = "Local cache cleared"
    }

    fun clearAppDownloads() {
        deviceStorageHelper.clearDownloadedExports()
        cacheBytes.value = deviceStorageHelper.getCacheSizeBytes()
        statusMsg.value = "Cached & temporary downloads cleared"
    }

    // 3. Storage & Files
    fun switchToSavedMessages() {
        storageRepository.switchToSavedMessages()
        statusMsg.value = "Switched storage backend to Saved Messages"
    }

    fun enableCloudForum() {
        viewModelScope.launch {
            storageRepository.enableCloudForumStorage()
                .onSuccess { statusMsg.value = "Using dedicated 'KDrive Cloud' Telegram forum" }
                .onFailure { statusMsg.value = it.message ?: "Could not create forum chat" }
        }
    }

    fun setUploadPhotoQuality(quality: UploadPhotoQuality) = sessionStore.setUploadPhotoQuality(quality)
    fun setUploadVideoResolution(res: UploadVideoResolution) = sessionStore.setUploadVideoResolution(res)

    fun setCustomDownloadTreeUri(uri: Uri?) {
        sessionStore.setCustomDownloadTreeUri(uri?.toString())
        statusMsg.value = if (uri == null) "Download location reset to Downloads/KDrive" else "Custom download folder saved"
    }

    fun restoreFromTrash(files: List<CloudFileEntity>) {
        viewModelScope.launch {
            storageRepository.restoreFromTrash(files)
            statusMsg.value = "Restored ${files.size} file(s)"
        }
    }

    fun deletePermanentlyFromTrash(files: List<CloudFileEntity>) {
        viewModelScope.launch {
            storageRepository.permanentlyDeleteFiles(files, deleteFromTelegram = true)
            statusMsg.value = "Permanently deleted ${files.size} file(s)"
        }
    }

    // 4. Appearance & Chat UI
    fun setThemeMode(mode: ThemeMode) = sessionStore.setThemeMode(mode)
    fun setAmoledBlack(enabled: Boolean) = sessionStore.setAmoledBlack(enabled)
    fun setDoodleWallpaperEnabled(enabled: Boolean) = sessionStore.setDoodleWallpaperEnabled(enabled)
    fun setGradientBubblesEnabled(enabled: Boolean) = sessionStore.setGradientBubblesEnabled(enabled)
    fun setChatAnimationsEnabled(enabled: Boolean) = sessionStore.setChatAnimationsEnabled(enabled)
    fun setDefaultSortOrder(order: AppSortOrder) = sessionStore.setDefaultSortOrder(order)
    fun setGridColumns(cols: Int) = sessionStore.setGridColumns(cols)

    // 5. Privacy & Data
    fun toggleFolderHideFromRecent(folder: FolderEntity) {
        viewModelScope.launch {
            storageRepository.setFolderHiddenFromRecent(folder.id, !folder.hideFromRecent)
        }
    }

    fun setLocalIndexOnly(enabled: Boolean) = sessionStore.setLocalIndexOnly(enabled)

    fun setupOrVerifySecretPin(pin: String): Boolean {
        return if (sessionStore.hasPinConfigured()) {
            sessionStore.verifyPin(pin)
        } else {
            sessionStore.setSecretVaultPinOnly(pin)
            true
        }
    }

    fun removeFromSecretFolder(file: CloudFileEntity) {
        viewModelScope.launch {
            storageRepository.setSecret(listOf(file.id), false)
            statusMsg.value = "'${file.name}' moved back to Cloud Files"
        }
    }

    fun uploadToSecretFolder(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            transferScheduler.enqueueUploads(uris, folderId = null, isSecret = true)
            statusMsg.value = "Uploading ${uris.size} file(s) to Secret Folder"
        }
    }

    fun loadActiveSessions() {
        viewModelScope.launch {
            loadingSessions.value = true
            tdLibManager.getActiveSessions()
                .onSuccess { sessionsList.value = it }
                .onFailure { statusMsg.value = it.message ?: "Could not load active Telegram sessions" }
            loadingSessions.value = false
        }
    }

    fun terminateSession(sessionId: Long) {
        viewModelScope.launch {
            tdLibManager.terminateSession(sessionId)
                .onSuccess {
                    statusMsg.value = "Session terminated"
                    loadActiveSessions()
                }
                .onFailure { statusMsg.value = it.message ?: "Failed to terminate session" }
        }
    }

    // 6. General Settings
    fun setAppLanguage(lang: AppLanguage) = sessionStore.setAppLanguage(lang)
    fun setNotificationsEnabled(enabled: Boolean) = sessionStore.setNotificationsEnabled(enabled)
    fun setFontSizeOption(opt: FontSizeOption) = sessionStore.setFontSizeOption(opt)

    fun refreshCacheStats() {
        cacheBytes.value = deviceStorageHelper.getCacheSizeBytes()
    }

    fun clearStatusMessage() {
        statusMsg.value = null
    }
}

private data class AccountSlice(
    val profile: TelegramUserProfile?,
    val fullProfile: TelegramFullProfileInfo,
    val accounts: List<TelegramAccountSlot>,
    val activeId: String,
    val mode: StorageBackendMode,
    val localOnly: Boolean
)

private data class SecuritySlice(
    val lock: Boolean,
    val bio: Boolean,
    val timeout: AutoLockTimeout,
    val sessions: List<TelegramSessionInfo>,
    val loading: Boolean,
    val lastSeenPrivacy: String
)

private data class TransferPrefsSlice(
    val camOn: Boolean,
    val camRule: NetworkRule,
    val camTree: String?,
    val dlRule: NetworkRule,
    val bat: Boolean
)

private data class QualityUiSlice(
    val photoQ: UploadPhotoQuality,
    val vidRes: UploadVideoResolution,
    val dlTree: String?,
    val theme: ThemeMode,
    val amoled: Boolean
)

private data class TurboUiSlice(
    val doodle: Boolean,
    val gradients: Boolean,
    val animations: Boolean,
    val muted: Boolean,
    val turnedOff: Boolean,
    val hidden: Boolean,
    val powerSavingNoAnim: Boolean,
    val chatFolders: List<ChatFolderUi>
)

private data class GeneralSlice(
    val sort: AppSortOrder,
    val cols: Int,
    val lang: AppLanguage,
    val font: FontSizeOption,
    val notif: Boolean
)

private data class SettingsPrefsCombined(
    val tr: TransferPrefsSlice,
    val qui: QualityUiSlice,
    val gen: GeneralSlice,
    val turbo: TurboUiSlice
)

private data class DataSlice(
    val allFiles: List<CloudFileEntity>,
    val trashFiles: List<CloudFileEntity>,
    val secretFiles: List<CloudFileEntity>,
    val folders: List<FolderEntity>,
    val cacheBytes: Long,
    val msg: String?
)
