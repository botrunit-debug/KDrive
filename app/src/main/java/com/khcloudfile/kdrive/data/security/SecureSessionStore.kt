package com.khcloudfile.kdrive.data.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.khcloudfile.kdrive.core.AppLanguage
import com.khcloudfile.kdrive.core.AppSortOrder
import com.khcloudfile.kdrive.core.AutoLockTimeout
import com.khcloudfile.kdrive.core.FontSizeOption
import com.khcloudfile.kdrive.core.NetworkRule
import com.khcloudfile.kdrive.core.StorageBackendMode
import com.khcloudfile.kdrive.core.TelegramAccountSlot
import com.khcloudfile.kdrive.core.ThemeMode
import com.khcloudfile.kdrive.core.UploadPhotoQuality
import com.khcloudfile.kdrive.core.UploadVideoResolution
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class SecureSessionStore(context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private val _themeMode = MutableStateFlow(loadEnum(KEY_THEME_MODE, ThemeMode.DARK))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _amoledBlack = MutableStateFlow(prefs.getBoolean(KEY_AMOLED_BLACK, false))
    val amoledBlack: StateFlow<Boolean> = _amoledBlack.asStateFlow()

    private val _defaultSortOrder = MutableStateFlow(loadEnum(KEY_DEFAULT_SORT, AppSortOrder.DATE))
    val defaultSortOrder: StateFlow<AppSortOrder> = _defaultSortOrder.asStateFlow()

    private val _gridColumns = MutableStateFlow(prefs.getInt(KEY_GRID_COLUMNS, 2).coerceIn(2, 4))
    val gridColumns: StateFlow<Int> = _gridColumns.asStateFlow()

    private val _appLanguage = MutableStateFlow(loadEnum(KEY_APP_LANGUAGE, AppLanguage.EN))
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _fontSizeOption = MutableStateFlow(loadEnum(KEY_FONT_SIZE, FontSizeOption.NORMAL))
    val fontSizeOption: StateFlow<FontSizeOption> = _fontSizeOption.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK_ENABLED, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _autoLockTimeout = MutableStateFlow(loadEnum(KEY_AUTO_LOCK_TIMEOUT, AutoLockTimeout.IMMEDIATE))
    val autoLockTimeout: StateFlow<AutoLockTimeout> = _autoLockTimeout.asStateFlow()

    private val _storageMode = MutableStateFlow(loadEnum(KEY_STORAGE_MODE, StorageBackendMode.SAVED_MESSAGES))
    val storageMode: StateFlow<StorageBackendMode> = _storageMode.asStateFlow()

    private val _cloudForumChatId = MutableStateFlow(prefs.getLong(KEY_CLOUD_FORUM_CHAT_ID, 0L))
    val cloudForumChatId: StateFlow<Long> = _cloudForumChatId.asStateFlow()

    private val _lastSyncEpoch = MutableStateFlow(prefs.getLong(KEY_LAST_SYNC_EPOCH, 0L))
    val lastSyncEpoch: StateFlow<Long> = _lastSyncEpoch.asStateFlow()

    private val _cameraBackupEnabled = MutableStateFlow(prefs.getBoolean(KEY_CAMERA_BACKUP_ENABLED, false))
    val cameraBackupEnabled: StateFlow<Boolean> = _cameraBackupEnabled.asStateFlow()

    private val _cameraBackupRule = MutableStateFlow(loadEnum(KEY_CAMERA_BACKUP_RULE, NetworkRule.WIFI_ONLY))
    val cameraBackupRule: StateFlow<NetworkRule> = _cameraBackupRule.asStateFlow()

    private val _cameraBackupTreeUri = MutableStateFlow(prefs.getString(KEY_CAMERA_BACKUP_TREE_URI, null))
    val cameraBackupTreeUri: StateFlow<String?> = _cameraBackupTreeUri.asStateFlow()

    private val _autoDownloadRule = MutableStateFlow(loadEnum(KEY_AUTO_DOWNLOAD_RULE, NetworkRule.WIFI_ONLY))
    val autoDownloadRule: StateFlow<NetworkRule> = _autoDownloadRule.asStateFlow()

    private val _batterySaverEnabled = MutableStateFlow(prefs.getBoolean(KEY_BATTERY_SAVER, true))
    val batterySaverEnabled: StateFlow<Boolean> = _batterySaverEnabled.asStateFlow()

    private val _uploadPhotoQuality = MutableStateFlow(loadEnum(KEY_UPLOAD_PHOTO_QUALITY, UploadPhotoQuality.ORIGINAL))
    val uploadPhotoQuality: StateFlow<UploadPhotoQuality> = _uploadPhotoQuality.asStateFlow()

    private val _uploadVideoResolution = MutableStateFlow(loadEnum(KEY_UPLOAD_VIDEO_RES, UploadVideoResolution.ORIGINAL))
    val uploadVideoResolution: StateFlow<UploadVideoResolution> = _uploadVideoResolution.asStateFlow()

    private val _customDownloadTreeUri = MutableStateFlow(prefs.getString(KEY_DOWNLOAD_TREE_URI, null))
    val customDownloadTreeUri: StateFlow<String?> = _customDownloadTreeUri.asStateFlow()

    private val _localIndexOnly = MutableStateFlow(prefs.getBoolean(KEY_LOCAL_INDEX_ONLY, false))
    val localIndexOnly: StateFlow<Boolean> = _localIndexOnly.asStateFlow()

    private val _accounts = MutableStateFlow(loadAccounts())
    val accounts: StateFlow<List<TelegramAccountSlot>> = _accounts.asStateFlow()

    private val _activeAccountId = MutableStateFlow(prefs.getString(KEY_ACTIVE_ACCOUNT_ID, DEFAULT_ACCOUNT_SLOT) ?: DEFAULT_ACCOUNT_SLOT)
    val activeAccountId: StateFlow<String> = _activeAccountId.asStateFlow()

    private val _playerShortcutsVisible = MutableStateFlow(prefs.getBoolean(KEY_PLAYER_SHORTCUTS_VISIBLE, true))
    val playerShortcutsVisible: StateFlow<Boolean> = _playerShortcutsVisible.asStateFlow()

    private val _enabledPlayerShortcuts = MutableStateFlow(loadEnabledShortcuts())
    val enabledPlayerShortcuts: StateFlow<Set<String>> = _enabledPlayerShortcuts.asStateFlow()

    private val _anonymousStoryView = MutableStateFlow(prefs.getBoolean(KEY_ANONYMOUS_STORY_VIEW, false))
    val anonymousStoryView: StateFlow<Boolean> = _anonymousStoryView.asStateFlow()

    private val _ghostMode = MutableStateFlow(prefs.getBoolean(KEY_GHOST_MODE, false))
    val ghostMode: StateFlow<Boolean> = _ghostMode.asStateFlow()

    private val _doodleWallpaperEnabled = MutableStateFlow(prefs.getBoolean(KEY_DOODLE_WALLPAPER, true))
    val doodleWallpaperEnabled: StateFlow<Boolean> = _doodleWallpaperEnabled.asStateFlow()

    private val _gradientBubblesEnabled = MutableStateFlow(prefs.getBoolean(KEY_GRADIENT_BUBBLES, true))
    val gradientBubblesEnabled: StateFlow<Boolean> = _gradientBubblesEnabled.asStateFlow()

    private val _chatAnimationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_CHAT_ANIMATIONS, true))
    val chatAnimationsEnabled: StateFlow<Boolean> = _chatAnimationsEnabled.asStateFlow()

    private val _accountMuted = MutableStateFlow(prefs.getBoolean(KEY_ACCOUNT_MUTED, false))
    val accountMuted: StateFlow<Boolean> = _accountMuted.asStateFlow()

    private val _accountTurnedOff = MutableStateFlow(prefs.getBoolean(KEY_ACCOUNT_TURNED_OFF, false))
    val accountTurnedOff: StateFlow<Boolean> = _accountTurnedOff.asStateFlow()

    private val _customApiId = MutableStateFlow(prefs.getInt(KEY_CUSTOM_API_ID, 0))
    val customApiId: StateFlow<Int> = _customApiId.asStateFlow()

    private val _customApiHash = MutableStateFlow(prefs.getString(KEY_CUSTOM_API_HASH, "") ?: "")
    val customApiHash: StateFlow<String> = _customApiHash.asStateFlow()

    private val _accountHidden = MutableStateFlow(prefs.getBoolean(KEY_ACCOUNT_HIDDEN, false))
    val accountHidden: StateFlow<Boolean> = _accountHidden.asStateFlow()

    private val _powerSavingAnimationsDisabled = MutableStateFlow(prefs.getBoolean(KEY_POWER_SAVING_NO_ANIM, false))
    val powerSavingAnimationsDisabled: StateFlow<Boolean> = _powerSavingAnimationsDisabled.asStateFlow()

    private val _lastSeenPrivacy = MutableStateFlow(prefs.getString(KEY_LAST_SEEN_PRIVACY, "EVERYBODY") ?: "EVERYBODY")
    val lastSeenPrivacy: StateFlow<String> = _lastSeenPrivacy.asStateFlow()

    private val _hasValidSession = MutableStateFlow(prefs.getBoolean(KEY_HAS_VALID_SESSION, false))
    val hasValidSession: StateFlow<Boolean> = _hasValidSession.asStateFlow()

    /** True when the user chose "Skip" on the login screen and is browsing
     *  as a guest. Telegram-backed screens stay locked until they log in. */
    private val _guestMode = MutableStateFlow(prefs.getBoolean(KEY_GUEST_MODE, false))
    val guestMode: StateFlow<Boolean> = _guestMode.asStateFlow()

    private val _showNsfwContent = MutableStateFlow(prefs.getBoolean(KEY_SHOW_NSFW_CONTENT, false))
    val showNsfwContent: StateFlow<Boolean> = _showNsfwContent.asStateFlow()

    private val _selectedCs3ProviderId = MutableStateFlow(
        prefs.getString(KEY_SELECTED_CS3_PROVIDER, "none") ?: "none"
    )
    val selectedCs3ProviderId: StateFlow<String> = _selectedCs3ProviderId.asStateFlow()

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                PREFS_FILE_NAME,
                masterKeyAlias,
                context.applicationContext,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.applicationContext.getSharedPreferences(PREFS_FILE_NAME_FALLBACK, Context.MODE_PRIVATE)
        }
    }

    private inline fun <reified T : Enum<T>> loadEnum(key: String, default: T): T {
        val raw = prefs.getString(key, default.name) ?: default.name
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    fun getOrCreateDatabaseEncryptionKey(): ByteArray {
        val existing = prefs.getString(KEY_TDLIB_DB_KEY, null)
        if (!existing.isNullOrBlank()) {
            return Base64.decode(existing, Base64.NO_WRAP)
        }
        val key = ByteArray(32)
        SecureRandom().nextBytes(key)
        prefs.edit().putString(KEY_TDLIB_DB_KEY, Base64.encodeToString(key, Base64.NO_WRAP)).apply()
        return key
    }

    // Strict Single-Account Management
    private fun loadAccounts(): List<TelegramAccountSlot> {
        val activeId = prefs.getString(KEY_ACTIVE_ACCOUNT_ID, DEFAULT_ACCOUNT_SLOT) ?: DEFAULT_ACCOUNT_SLOT
        val raw = prefs.getString(KEY_ACCOUNTS_JSON, null)
        if (raw.isNullOrBlank()) {
            return listOf(TelegramAccountSlot(slotId = activeId, displayName = "Current Account"))
        }
        val parsed = runCatching { json.decodeFromString<List<TelegramAccountSlot>>(raw) }.getOrNull().orEmpty()
        val matched = parsed.firstOrNull { it.slotId == activeId } ?: parsed.firstOrNull()
        return listOf(matched ?: TelegramAccountSlot(slotId = activeId, displayName = "Current Account"))
    }

    private fun saveAccounts(list: List<TelegramAccountSlot>) {
        prefs.edit().putString(KEY_ACCOUNTS_JSON, json.encodeToString(list)).apply()
        _accounts.value = list
    }

    fun setSingleActiveAccount(slot: TelegramAccountSlot) {
        saveAccounts(listOf(slot))
        setActiveAccountId(slot.slotId)
    }

    fun upsertAccountSlot(slot: TelegramAccountSlot) {
        setSingleActiveAccount(slot)
    }

    fun setActiveAccountId(slotId: String) {
        prefs.edit().putString(KEY_ACTIVE_ACCOUNT_ID, slotId).apply()
        _activeAccountId.value = slotId
    }

    fun removeAccountSlot(slotId: String) {
        val remaining = _accounts.value.filterNot { it.slotId == slotId }
        val updated = remaining.ifEmpty { listOf(TelegramAccountSlot(slotId = DEFAULT_ACCOUNT_SLOT, displayName = "Current Account")) }
        saveAccounts(updated)
        if (_activeAccountId.value == slotId) {
            setActiveAccountId(updated.first().slotId)
        }
    }

    // Appearance & General
    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setAmoledBlack(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AMOLED_BLACK, enabled).apply()
        _amoledBlack.value = enabled
    }

    fun setDefaultSortOrder(order: AppSortOrder) {
        prefs.edit().putString(KEY_DEFAULT_SORT, order.name).apply()
        _defaultSortOrder.value = order
    }

    fun setGridColumns(cols: Int) {
        val safe = cols.coerceIn(2, 4)
        prefs.edit().putInt(KEY_GRID_COLUMNS, safe).apply()
        _gridColumns.value = safe
    }

    fun setAppLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.name).apply()
        _appLanguage.value = language
    }

    fun setFontSizeOption(option: FontSizeOption) {
        prefs.edit().putString(KEY_FONT_SIZE, option.name).apply()
        _fontSizeOption.value = option
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
        _notificationsEnabled.value = enabled
    }

    // Storage & Transfers
    fun setStorageMode(mode: StorageBackendMode) {
        prefs.edit().putString(KEY_STORAGE_MODE, mode.name).apply()
        _storageMode.value = mode
    }

    fun setCloudForumChatId(chatId: Long) {
        prefs.edit().putLong(KEY_CLOUD_FORUM_CHAT_ID, chatId).apply()
        _cloudForumChatId.value = chatId
    }

    fun setSavedMessagesChatId(chatId: Long) {
        prefs.edit().putLong("${KEY_SAVED_MESSAGES_CHAT_ID}_${_activeAccountId.value}", chatId).apply()
    }

    fun getSavedMessagesChatId(): Long =
        prefs.getLong("${KEY_SAVED_MESSAGES_CHAT_ID}_${_activeAccountId.value}", 0L)

    fun setLastSyncEpoch(epochMillis: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_EPOCH, epochMillis).apply()
        _lastSyncEpoch.value = epochMillis
    }

    fun setCameraBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CAMERA_BACKUP_ENABLED, enabled).apply()
        _cameraBackupEnabled.value = enabled
    }

    fun setCameraBackupRule(rule: NetworkRule) {
        prefs.edit().putString(KEY_CAMERA_BACKUP_RULE, rule.name).apply()
        _cameraBackupRule.value = rule
    }

    fun setCameraBackupTreeUri(uriString: String?) {
        prefs.edit().putString(KEY_CAMERA_BACKUP_TREE_URI, uriString).apply()
        _cameraBackupTreeUri.value = uriString
    }

    fun getLastCameraBackupScanEpoch(): Long = prefs.getLong(KEY_LAST_CAMERA_BACKUP_EPOCH, 0L)

    fun setLastCameraBackupScanEpoch(epochMillis: Long) {
        prefs.edit().putLong(KEY_LAST_CAMERA_BACKUP_EPOCH, epochMillis).apply()
    }

    fun setAutoDownloadRule(rule: NetworkRule) {
        prefs.edit().putString(KEY_AUTO_DOWNLOAD_RULE, rule.name).apply()
        _autoDownloadRule.value = rule
    }

    fun setBatterySaverEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BATTERY_SAVER, enabled).apply()
        _batterySaverEnabled.value = enabled
    }

    fun setUploadPhotoQuality(quality: UploadPhotoQuality) {
        prefs.edit().putString(KEY_UPLOAD_PHOTO_QUALITY, quality.name).apply()
        _uploadPhotoQuality.value = quality
    }

    fun setUploadVideoResolution(res: UploadVideoResolution) {
        prefs.edit().putString(KEY_UPLOAD_VIDEO_RES, res.name).apply()
        _uploadVideoResolution.value = res
    }

    fun setCustomDownloadTreeUri(uriString: String?) {
        prefs.edit().putString(KEY_DOWNLOAD_TREE_URI, uriString).apply()
        _customDownloadTreeUri.value = uriString
    }

    fun setLocalIndexOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_INDEX_ONLY, enabled).apply()
        _localIndexOnly.value = enabled
    }

    // Security & App Lock & Auto-Lock
    fun hasPinConfigured(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun setAppLockPin(pin: String, enableBiometric: Boolean) {
        savePinHash(pin)
        prefs.edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, true)
            .putBoolean(KEY_BIOMETRIC_ENABLED, enableBiometric)
            .apply()
        _appLockEnabled.value = true
        _biometricEnabled.value = enableBiometric
    }

    fun setSecretVaultPinOnly(pin: String) {
        savePinHash(pin)
    }

    private fun savePinHash(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val actual = pbkdf2(pin, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        _biometricEnabled.value = enabled
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        prefs.edit().putString(KEY_AUTO_LOCK_TIMEOUT, timeout.name).apply()
        _autoLockTimeout.value = timeout
    }

    fun recordBackgroundTimestamp(epochMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_BACKGROUND_EPOCH, epochMillis).apply()
    }

    fun shouldAutoLockNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!_appLockEnabled.value) return false
        val bg = prefs.getLong(KEY_LAST_BACKGROUND_EPOCH, 0L)
        if (bg <= 0L) return false
        val timeout = _autoLockTimeout.value
        if (timeout == AutoLockTimeout.NEVER) return false
        return (nowMillis - bg) >= timeout.millis
    }

    fun disableAppLock() {
        prefs.edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, false)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .apply()
        _appLockEnabled.value = false
        _biometricEnabled.value = false
    }

    private fun loadEnabledShortcuts(): Set<String> {
        val raw = prefs.getStringSet(KEY_ENABLED_PLAYER_SHORTCUTS, null)
        return raw ?: DEFAULT_PLAYER_SHORTCUTS
    }

    fun setPlayerShortcutsVisible(visible: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYER_SHORTCUTS_VISIBLE, visible).apply()
        _playerShortcutsVisible.value = visible
    }

    fun setPlayerShortcutEnabled(id: String, enabled: Boolean) {
        val next = _enabledPlayerShortcuts.value.toMutableSet()
        if (enabled) next.add(id) else next.remove(id)
        prefs.edit().putStringSet(KEY_ENABLED_PLAYER_SHORTCUTS, next).apply()
        _enabledPlayerShortcuts.value = next
    }

    fun setAnonymousStoryView(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANONYMOUS_STORY_VIEW, enabled).apply()
        _anonymousStoryView.value = enabled
    }

    fun setGhostMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GHOST_MODE, enabled).apply()
        _ghostMode.value = enabled
    }

    fun setDoodleWallpaperEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DOODLE_WALLPAPER, enabled).apply()
        _doodleWallpaperEnabled.value = enabled
    }

    fun setGradientBubblesEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GRADIENT_BUBBLES, enabled).apply()
        _gradientBubblesEnabled.value = enabled
    }

    fun setChatAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHAT_ANIMATIONS, enabled).apply()
        _chatAnimationsEnabled.value = enabled
    }

    fun setAccountMuted(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ACCOUNT_MUTED, enabled).apply()
        _accountMuted.value = enabled
    }

    fun setAccountTurnedOff(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ACCOUNT_TURNED_OFF, enabled).apply()
        _accountTurnedOff.value = enabled
    }

    fun setAccountHidden(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ACCOUNT_HIDDEN, enabled).apply()
        _accountHidden.value = enabled
    }

    fun setPowerSavingAnimationsDisabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POWER_SAVING_NO_ANIM, enabled).apply()
        _powerSavingAnimationsDisabled.value = enabled
    }

    fun setLastSeenPrivacy(mode: String) {
        prefs.edit().putString(KEY_LAST_SEEN_PRIVACY, mode).apply()
        _lastSeenPrivacy.value = mode
    }

    fun setHasValidSession(valid: Boolean) {
        prefs.edit().putBoolean(KEY_HAS_VALID_SESSION, valid).apply()
        _hasValidSession.value = valid
    }

    fun setGuestMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_MODE, enabled).apply()
        _guestMode.value = enabled
    }

    fun setShowNsfwContent(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_NSFW_CONTENT, enabled).apply()
        _showNsfwContent.value = enabled
    }

    fun setSelectedCs3ProviderId(providerId: String) {
        prefs.edit().putString(KEY_SELECTED_CS3_PROVIDER, providerId).apply()
        _selectedCs3ProviderId.value = providerId
    }

    fun setCustomApiCredentials(apiId: Int, apiHash: String) {
        val cleanedHash = apiHash.trim()
        prefs.edit()
            .putInt(KEY_CUSTOM_API_ID, apiId)
            .putString(KEY_CUSTOM_API_HASH, cleanedHash)
            .apply()
        _customApiId.value = apiId
        _customApiHash.value = cleanedHash
    }

    fun clearCustomApiCredentials() {
        prefs.edit()
            .remove(KEY_CUSTOM_API_ID)
            .remove(KEY_CUSTOM_API_HASH)
            .apply()
        _customApiId.value = 0
        _customApiHash.value = ""
    }

    fun wipeOnLogout() {
        val currentTheme = loadEnum(KEY_THEME_MODE, ThemeMode.DARK)
        val currentLang = loadEnum(KEY_APP_LANGUAGE, AppLanguage.EN)
        val currentAmoled = prefs.getBoolean(KEY_AMOLED_BLACK, false)
        val savedApiId = _customApiId.value
        val savedApiHash = _customApiHash.value
        prefs.edit().clear().apply()
        prefs.edit()
            .putString(KEY_THEME_MODE, currentTheme.name)
            .putString(KEY_APP_LANGUAGE, currentLang.name)
            .putBoolean(KEY_AMOLED_BLACK, currentAmoled)
            .apply {
                if (savedApiId > 0 && savedApiHash.isNotBlank()) {
                    putInt(KEY_CUSTOM_API_ID, savedApiId)
                    putString(KEY_CUSTOM_API_HASH, savedApiHash)
                }
            }
            .apply()
        _hasValidSession.value = false
        _appLockEnabled.value = false
        _biometricEnabled.value = false
        _storageMode.value = StorageBackendMode.SAVED_MESSAGES
        _cloudForumChatId.value = 0L
        _lastSyncEpoch.value = 0L
        _cameraBackupEnabled.value = false
        _accountMuted.value = false
        _accountTurnedOff.value = false
        _accountHidden.value = false
        _activeAccountId.value = DEFAULT_ACCOUNT_SLOT
        _accounts.value = loadAccounts()
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 12_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    companion object {
        const val DEFAULT_ACCOUNT_SLOT = "default"
        private const val PREFS_FILE_NAME = "kdrive_secure_session"
        private const val PREFS_FILE_NAME_FALLBACK = "kdrive_secure_session_fallback"
        private const val KEY_TDLIB_DB_KEY = "tdlib_db_key"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AMOLED_BLACK = "amoled_black"
        private const val KEY_DEFAULT_SORT = "default_sort"
        private const val KEY_GRID_COLUMNS = "grid_columns"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_STORAGE_MODE = "storage_mode"
        private const val KEY_CLOUD_FORUM_CHAT_ID = "cloud_forum_chat_id"
        private const val KEY_SAVED_MESSAGES_CHAT_ID = "saved_messages_chat_id"
        private const val KEY_LAST_SYNC_EPOCH = "last_sync_epoch"
        private const val KEY_CAMERA_BACKUP_ENABLED = "camera_backup_enabled"
        private const val KEY_CAMERA_BACKUP_RULE = "camera_backup_rule"
        private const val KEY_CAMERA_BACKUP_TREE_URI = "camera_backup_tree_uri"
        private const val KEY_LAST_CAMERA_BACKUP_EPOCH = "last_camera_backup_epoch"
        private const val KEY_AUTO_DOWNLOAD_RULE = "auto_download_rule"
        private const val KEY_BATTERY_SAVER = "battery_saver"
        private const val KEY_UPLOAD_PHOTO_QUALITY = "upload_photo_quality"
        private const val KEY_UPLOAD_VIDEO_RES = "upload_video_res"
        private const val KEY_DOWNLOAD_TREE_URI = "download_tree_uri"
        private const val KEY_LOCAL_INDEX_ONLY = "local_index_only"
        private const val KEY_ACCOUNTS_JSON = "accounts_json"
        private const val KEY_ACTIVE_ACCOUNT_ID = "active_account_id"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_AUTO_LOCK_TIMEOUT = "auto_lock_timeout"
        private const val KEY_LAST_BACKGROUND_EPOCH = "last_background_epoch"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PLAYER_SHORTCUTS_VISIBLE = "player_shortcuts_visible"
        private const val KEY_ENABLED_PLAYER_SHORTCUTS = "enabled_player_shortcuts"
        private const val KEY_ANONYMOUS_STORY_VIEW = "anonymous_story_view"
        private const val KEY_GHOST_MODE = "ghost_mode"
        private const val KEY_DOODLE_WALLPAPER = "doodle_wallpaper"
        private const val KEY_GRADIENT_BUBBLES = "gradient_bubbles"
        private const val KEY_CHAT_ANIMATIONS = "chat_animations"
        private const val KEY_ACCOUNT_MUTED = "account_muted"
        private const val KEY_ACCOUNT_TURNED_OFF = "account_turned_off"
        private const val KEY_ACCOUNT_HIDDEN = "account_hidden"
        private const val KEY_POWER_SAVING_NO_ANIM = "power_saving_no_anim"
        private const val KEY_LAST_SEEN_PRIVACY = "last_seen_privacy"
        private const val KEY_HAS_VALID_SESSION = "tdlib_has_valid_session"
        private const val KEY_GUEST_MODE = "guest_mode"
        private const val KEY_CUSTOM_API_ID = "custom_telegram_api_id"
        private const val KEY_CUSTOM_API_HASH = "custom_telegram_api_hash"
        private const val KEY_SHOW_NSFW_CONTENT = "show_nsfw_content"
        private const val KEY_SELECTED_CS3_PROVIDER = "selected_cs3_provider"

        val DEFAULT_PLAYER_SHORTCUTS = setOf(
            "NIGHT_MODE",
            "SHUFFLE",
            "LOOP",
            "MUTE",
            "SLEEP_TIMER",
            "AB_REPEAT",
            "EQUALIZER",
            "SPEED",
            "CUSTOMISE_ITEMS",
            "BACKGROUND_PLAY",
            "SCREEN_ROTATION",
            "SERVERS",
            "QUALITY"
        )
    }
}
