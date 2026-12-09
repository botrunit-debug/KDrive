package com.khcloudfile.kdrive.data.telegram

import android.content.Context
import android.os.Build
import android.util.Log
import com.khcloudfile.kdrive.core.TelegramAccountSlot
import com.khcloudfile.kdrive.core.TelegramConfig
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Locale
import java.util.UUID

data class TelegramUserProfile(
    val userId: Long,
    val firstName: String,
    val lastName: String,
    val username: String?,
    val phoneNumber: String,
    val profilePhotoPath: String? = null
) {
    val displayName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank {
            username?.let { "@$it" } ?: phoneNumber.ifBlank { "Telegram User" }
        }

    val initials: String
        get() = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "K"
}

data class TelegramFullProfileInfo(
    val bio: String = "",
    val birthdayLabel: String = ""
)

data class TelegramSessionInfo(
    val id: Long,
    val isCurrent: Boolean,
    val applicationName: String,
    val applicationVersion: String,
    val deviceModel: String,
    val platform: String,
    val systemVersion: String,
    val ipAddress: String,
    val location: String,
    val lastActiveDateSec: Int
)

sealed interface TdAuthState {
    data object Initializing : TdAuthState
    data object MissingApiCredentials : TdAuthState
    data object WaitPhoneNumber : TdAuthState
    data class WaitCode(val codeTypeHint: String = "Telegram / SMS") : TdAuthState
    data class WaitPassword(val hint: String = "") : TdAuthState
    data object Ready : TdAuthState
    data object LoggingOut : TdAuthState
    data class Error(val message: String) : TdAuthState
}

class TdApiException(val code: Int, override val message: String) : Exception("TDLib error $code: $message")

class TdLibManager(
    private val context: Context,
    private val sessionStore: SecureSessionStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val legacyTdlibDir: File = File(context.filesDir, "tdlib")
    private val accountsRootDir: File = File(context.filesDir, "tdlib_accounts")

    @Volatile
    private var client: Client? = null

    @Volatile
    private var wipeActiveSlotOnClose: Boolean = false

    @Volatile
    private var slotPendingSwitch: String? = null

    // Secondary temporary client used ONLY while user is adding/replacing single account
    @Volatile
    private var pendingClient: Client? = null

    @Volatile
    private var pendingSlotId: String? = null

    @Volatile
    private var onAccountReplacedCallback: (suspend () -> Unit)? = null

    private val _authState = MutableStateFlow<TdAuthState>(TdAuthState.Initializing)
    val authState: StateFlow<TdAuthState> = _authState.asStateFlow()

    private val _pendingAddAuthState = MutableStateFlow<TdAuthState?>(null)
    val pendingAddAuthState: StateFlow<TdAuthState?> = _pendingAddAuthState.asStateFlow()

    private val _userProfile = MutableStateFlow<TelegramUserProfile?>(null)
    val userProfile: StateFlow<TelegramUserProfile?> = _userProfile.asStateFlow()

    private val _fullProfileInfo = MutableStateFlow(TelegramFullProfileInfo())
    val fullProfileInfo: StateFlow<TelegramFullProfileInfo> = _fullProfileInfo.asStateFlow()

    private val _updates = MutableSharedFlow<TdApi.Update>(
        replay = 0,
        extraBufferCapacity = 1024,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val updates: SharedFlow<TdApi.Update> = _updates.asSharedFlow()

    private val _fileUpdates = MutableSharedFlow<TdApi.File>(
        replay = 0,
        extraBufferCapacity = 512,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val fileUpdates: SharedFlow<TdApi.File> = _fileUpdates.asSharedFlow()

    fun setOnAccountReplaced(callback: suspend () -> Unit) {
        onAccountReplacedCallback = callback
    }

    private fun currentSlotDir(): File {
        val slotId = sessionStore.activeAccountId.value.ifBlank { SecureSessionStore.DEFAULT_ACCOUNT_SLOT }
        val target = File(accountsRootDir, slotId)
        if (slotId == SecureSessionStore.DEFAULT_ACCOUNT_SLOT && legacyTdlibDir.exists() && !target.exists()) {
            accountsRootDir.mkdirs()
            legacyTdlibDir.renameTo(target)
        }
        return target
    }

    private fun buildTdlibParameters(slotDir: File): TdApi.SetTdlibParameters {
        val dbDir = File(slotDir, "db").apply { mkdirs() }
        val filesDir = File(slotDir, "files").apply { mkdirs() }
        return TdApi.SetTdlibParameters().apply {
            useTestDc = false
            databaseDirectory = dbDir.absolutePath
            filesDirectory = filesDir.absolutePath
            databaseEncryptionKey = sessionStore.getOrCreateDatabaseEncryptionKey()
            useFileDatabase = true
            useChatInfoDatabase = true
            useMessageDatabase = true
            useSecretChats = false
            apiId = TelegramConfig.apiId
            apiHash = TelegramConfig.apiHash
            systemLanguageCode = Locale.getDefault().language.ifBlank { "en" }
            deviceModel = Build.MODEL ?: "Android"
            systemVersion = Build.VERSION.RELEASE ?: "14"
            applicationVersion = "1.3"
        }
    }

    @Synchronized
    fun start() {
        if (!TelegramConfig.isConfigured) {
            _authState.value = TdAuthState.MissingApiCredentials
            return
        }
        if (client != null) return

        runCatching {
            Client.execute(TdApi.SetLogVerbosityLevel(1))
        }

        client = Client.create(
            { result ->
                if (result is TdApi.Update) {
                    scope.launch {
                        handleUpdate(result)
                    }
                }
            },
            { ex -> Log.e(TAG, "TDLib update exception", ex) },
            { ex -> Log.e(TAG, "TDLib default exception", ex) }
        )
    }

    private suspend fun handleUpdate(update: TdApi.Update) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthUpdate(update.authorizationState)
            is TdApi.UpdateFile -> {
                _fileUpdates.emit(update.file)
                val current = _userProfile.value
                if (current != null && update.file.local.isDownloadingCompleted && update.file.local.path.isNotBlank()) {
                    if (current.profilePhotoPath == null && update.file.local.path.contains("profile_photos")) {
                        val updatedProfile = current.copy(profilePhotoPath = update.file.local.path)
                        _userProfile.value = updatedProfile
                        persistActiveAccountSlot(updatedProfile)
                    }
                }
            }
            else -> _updates.emit(update)
        }
    }

    private suspend fun handleAuthUpdate(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                if (!TelegramConfig.isConfigured) {
                    _authState.value = TdAuthState.MissingApiCredentials
                    return
                }
                val params = buildTdlibParameters(currentSlotDir())
                runCatching { send(params) }.onFailure { err ->
                    _authState.value = TdAuthState.Error(err.message ?: "Failed to initialize TDLib parameters")
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _userProfile.value = null
                _authState.value = TdAuthState.WaitPhoneNumber
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val hint = state.codeInfo?.type?.javaClass?.simpleName
                    ?.removePrefix("AuthenticationCodeType")
                    ?: "Telegram"
                _authState.value = TdAuthState.WaitCode(hint)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TdAuthState.WaitPassword(state.passwordHint.orEmpty())
            }
            is TdApi.AuthorizationStateReady -> {
                fetchCurrentUser()
                fetchCurrentUserFullProfile()
                _authState.value = TdAuthState.Ready
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                _authState.value = TdAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosed -> {
                val previousDir = currentSlotDir()
                client = null
                _userProfile.value = null
                if (wipeActiveSlotOnClose) {
                    wipeActiveSlotOnClose = false
                    previousDir.deleteRecursively()
                }
                val nextSlot = slotPendingSwitch
                if (nextSlot != null) {
                    slotPendingSwitch = null
                    sessionStore.setActiveAccountId(nextSlot)
                }
                _authState.value = TdAuthState.Initializing
                start()
            }
            is TdApi.AuthorizationStateWaitRegistration -> {
                _authState.value = TdAuthState.Error("Please register this phone number on the official Telegram app first.")
            }
            else -> Unit
        }
    }

    // ---- Safe Single-Account Replacement Flow (+ Add Account) ----

    @Synchronized
    fun startPendingAddAccountLogin() {
        if (!TelegramConfig.isConfigured) {
            _pendingAddAuthState.value = TdAuthState.MissingApiCredentials
            return
        }
        // Clean up any stale pending client first without disturbing active client
        pendingClient?.let { stale ->
            runCatching { stale.send(TdApi.Close(), { }, { }) }
        }
        pendingSlotId?.let { staleId ->
            File(accountsRootDir, staleId).deleteRecursively()
        }

        val newSlot = "acc_${UUID.randomUUID().toString().take(8)}"
        pendingSlotId = newSlot
        _pendingAddAuthState.value = TdAuthState.Initializing

        pendingClient = Client.create(
            { result ->
                if (result is TdApi.Update) {
                    scope.launch {
                        handlePendingUpdate(result, newSlot)
                    }
                }
            },
            { ex -> Log.e(TAG, "Pending TDLib update exception", ex) },
            { ex -> Log.e(TAG, "Pending TDLib default exception", ex) }
        )
    }

    private suspend fun handlePendingUpdate(update: TdApi.Update, expectedSlot: String) {
        if (pendingSlotId != expectedSlot || pendingClient == null) return
        when (update) {
            is TdApi.UpdateAuthorizationState -> {
                when (val s = update.authorizationState) {
                    is TdApi.AuthorizationStateWaitTdlibParameters -> {
                        val pClient = pendingClient ?: return
                        val params = buildTdlibParameters(File(accountsRootDir, expectedSlot))
                        runCatching { sendToClient(pClient, params) }.onFailure { err ->
                            _pendingAddAuthState.value = TdAuthState.Error(err.message ?: "Failed to init login")
                        }
                    }
                    is TdApi.AuthorizationStateWaitPhoneNumber -> {
                        _pendingAddAuthState.value = TdAuthState.WaitPhoneNumber
                    }
                    is TdApi.AuthorizationStateWaitCode -> {
                        val hint = s.codeInfo?.type?.javaClass?.simpleName
                            ?.removePrefix("AuthenticationCodeType")
                            ?: "Telegram"
                        _pendingAddAuthState.value = TdAuthState.WaitCode(hint)
                    }
                    is TdApi.AuthorizationStateWaitPassword -> {
                        _pendingAddAuthState.value = TdAuthState.WaitPassword(s.passwordHint.orEmpty())
                    }
                    is TdApi.AuthorizationStateReady -> {
                        promotePendingAccountAsSoleActive(expectedSlot)
                    }
                    is TdApi.AuthorizationStateWaitRegistration -> {
                        _pendingAddAuthState.value = TdAuthState.Error("Please register this phone number on the official Telegram app first.")
                    }
                    else -> Unit
                }
            }
            else -> {
                // Forward updates once promoted
                if (client == pendingClient) {
                    handleUpdate(update)
                }
            }
        }
    }

    private suspend fun promotePendingAccountAsSoleActive(newSlotId: String) {
        val newClient = pendingClient ?: return
        val oldClient = client
        val oldDir = currentSlotDir()

        // Swap active client to the newly authenticated one
        client = newClient
        pendingClient = null
        pendingSlotId = null

        // Enforce single-account state & clean old Room cache
        sessionStore.setSingleActiveAccount(
            TelegramAccountSlot(slotId = newSlotId, displayName = "Current Account")
        )
        runCatching { onAccountReplacedCallback?.invoke() }

        // Cleanly log out & wipe the replaced old session in background
        if (oldClient != null && oldClient != newClient) {
            scope.launch {
                runCatching { sendToClient(oldClient, TdApi.LogOut()) }
                runCatching { oldDir.deleteRecursively() }
            }
        }

        // Load new profile and trigger fresh sync
        fetchCurrentUser()
        fetchCurrentUserFullProfile()
        _pendingAddAuthState.value = null
        _authState.value = TdAuthState.Initializing
        _authState.value = TdAuthState.Ready
    }

    @Synchronized
    fun cancelPendingAddAccountLogin() {
        val pClient = pendingClient
        val pSlot = pendingSlotId
        pendingClient = null
        pendingSlotId = null
        _pendingAddAuthState.value = null

        if (pClient != null) {
            scope.launch {
                runCatching { sendToClient(pClient, TdApi.Close()) }
                if (pSlot != null) {
                    File(accountsRootDir, pSlot).deleteRecursively()
                }
            }
        } else if (pSlot != null) {
            File(accountsRootDir, pSlot).deleteRecursively()
        }
    }

    suspend fun pendingSendPhoneNumber(phone: String): Result<Unit> = runCatching {
        val pClient = pendingClient ?: throw TdApiException(-1, "Pending login client unavailable")
        sendToClient(pClient, TdApi.SetAuthenticationPhoneNumber(phone.trim(), null))
        Unit
    }

    suspend fun pendingCheckAuthCode(code: String): Result<Unit> = runCatching {
        val pClient = pendingClient ?: throw TdApiException(-1, "Pending login client unavailable")
        sendToClient(pClient, TdApi.CheckAuthenticationCode(code.trim()))
        Unit
    }

    suspend fun pendingResendAuthCode(): Result<Unit> = runCatching {
        val pClient = pendingClient ?: throw TdApiException(-1, "Pending login client unavailable")
        sendToClient(pClient, TdApi.ResendAuthenticationCode())
        Unit
    }

    suspend fun pendingCheckPassword(password: String): Result<Unit> = runCatching {
        val pClient = pendingClient ?: throw TdApiException(-1, "Pending login client unavailable")
        sendToClient(pClient, TdApi.CheckAuthenticationPassword(password))
        Unit
    }

    suspend fun pendingEditPhoneNumber() {
        when (_pendingAddAuthState.value) {
            is TdAuthState.WaitCode -> _pendingAddAuthState.value = TdAuthState.WaitPhoneNumber
            is TdAuthState.WaitPassword, is TdAuthState.Error -> {
                startPendingAddAccountLogin()
            }
            else -> Unit
        }
    }

    private fun persistActiveAccountSlot(profile: TelegramUserProfile) {
        val activeSlotId = sessionStore.activeAccountId.value
        sessionStore.setSingleActiveAccount(
            TelegramAccountSlot(
                slotId = activeSlotId,
                userId = profile.userId,
                displayName = profile.displayName,
                phoneNumber = profile.phoneNumber,
                username = profile.username,
                profilePhotoPath = profile.profilePhotoPath
            )
        )
    }

    suspend fun fetchCurrentUser(): TelegramUserProfile? {
        return runCatching {
            val user = send(TdApi.GetMe())
            val username = user.usernames?.activeUsernames?.firstOrNull()
                ?: user.usernames?.editableUsername
            val smallPhoto = user.profilePhoto?.small
            var photoPath = smallPhoto?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
            if (photoPath == null && smallPhoto != null) {
                runCatching {
                    val downloaded = send(TdApi.DownloadFile(smallPhoto.id, 16, 0L, 0L, true))
                    if (downloaded.local.isDownloadingCompleted) {
                        photoPath = downloaded.local.path
                    }
                }
            }
            TelegramUserProfile(
                userId = user.id,
                firstName = user.firstName.orEmpty(),
                lastName = user.lastName.orEmpty(),
                username = username,
                phoneNumber = user.phoneNumber.orEmpty(),
                profilePhotoPath = photoPath
            ).also {
                _userProfile.value = it
                persistActiveAccountSlot(it)
            }
        }.getOrNull()
    }

    suspend fun fetchCurrentUserFullProfile(): TelegramFullProfileInfo {
        val userId = _userProfile.value?.userId ?: return _fullProfileInfo.value
        return runCatching {
            val full = send(TdApi.GetUserFullInfo(userId))
            val bioText = full.bio?.text.orEmpty()
            val bd = full.birthdate
            val bday = if (bd != null && bd.day > 0 && bd.month > 0) {
                val monthName = listOf(
                    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
                    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
                ).getOrElse(bd.month - 1) { "${bd.month}" }
                if (bd.year > 0) "$monthName %02d, %d".format(bd.day, bd.year)
                else "$monthName %02d".format(bd.day)
            } else ""
            TelegramFullProfileInfo(bio = bioText, birthdayLabel = bday).also {
                _fullProfileInfo.value = it
            }
        }.getOrDefault(_fullProfileInfo.value)
    }

    suspend fun setProfilePhoto(localFilePath: String): Result<Unit> = runCatching {
        send(TdApi.SetProfilePhoto(TdApi.InputChatPhotoStatic(TdApi.InputFileLocal(localFilePath)), true))
        fetchCurrentUser()
        Unit
    }

    suspend fun updateName(firstName: String, lastName: String): Result<Unit> = runCatching {
        send(TdApi.SetName(firstName.trim(), lastName.trim()))
        fetchCurrentUser()
        Unit
    }

    suspend fun updateBio(bio: String): Result<Unit> = runCatching {
        send(TdApi.SetBio(bio.trim()))
        fetchCurrentUserFullProfile()
        Unit
    }

    suspend fun updateUsername(username: String): Result<Unit> = runCatching {
        send(TdApi.SetUsername(username.trim().removePrefix("@")))
        fetchCurrentUser()
        Unit
    }

    suspend fun setScopeMuted(scope: TdApi.NotificationSettingsScope, mute: Boolean): Result<Unit> = runCatching {
        val settings = TdApi.ScopeNotificationSettings().apply {
            muteFor = if (mute) Int.MAX_VALUE else 0
            showPreview = !mute
            useDefaultMuteStories = true
        }
        send(TdApi.SetScopeNotificationSettings(scope, settings))
        Unit
    }

    suspend fun setGlobalMuteAllScopes(mute: Boolean): Result<Unit> = runCatching {
        setScopeMuted(TdApi.NotificationSettingsScopePrivateChats(), mute).getOrThrow()
        setScopeMuted(TdApi.NotificationSettingsScopeGroupChats(), mute).getOrThrow()
        setScopeMuted(TdApi.NotificationSettingsScopeChannelChats(), mute).getOrThrow()
    }

    suspend fun getLastSeenPrivacy(): String {
        return runCatching {
            val res = send(TdApi.GetUserPrivacySettingRules(TdApi.UserPrivacySettingShowStatus()))
            val first = res.rules.firstOrNull()
            when (first) {
                is TdApi.UserPrivacySettingRuleRestrictAll -> "NOBODY"
                is TdApi.UserPrivacySettingRuleAllowContacts -> "CONTACTS"
                else -> "EVERYBODY"
            }
        }.getOrDefault(sessionStore.lastSeenPrivacy.value)
    }

    suspend fun setLastSeenPrivacy(mode: String): Result<Unit> = runCatching {
        val rule: TdApi.UserPrivacySettingRule = when (mode) {
            "NOBODY" -> TdApi.UserPrivacySettingRuleRestrictAll()
            "CONTACTS" -> TdApi.UserPrivacySettingRuleAllowContacts()
            else -> TdApi.UserPrivacySettingRuleAllowAll()
        }
        send(
            TdApi.SetUserPrivacySettingRules(
                TdApi.UserPrivacySettingShowStatus(),
                TdApi.UserPrivacySettingRules(arrayOf(rule))
            )
        )
        sessionStore.setLastSeenPrivacy(mode)
        Unit
    }

    suspend fun addNewAccount() {
        startPendingAddAccountLogin()
    }

    suspend fun getActiveSessions(): Result<List<TelegramSessionInfo>> = runCatching {
        val result = send(TdApi.GetActiveSessions())
        result.sessions.map { s ->
            TelegramSessionInfo(
                id = s.id,
                isCurrent = s.isCurrent,
                applicationName = s.applicationName.orEmpty(),
                applicationVersion = s.applicationVersion.orEmpty(),
                deviceModel = s.deviceModel.orEmpty(),
                platform = s.platform.orEmpty(),
                systemVersion = s.systemVersion.orEmpty(),
                ipAddress = s.ipAddress.orEmpty(),
                location = s.location.orEmpty(),
                lastActiveDateSec = s.lastActiveDate
            )
        }
    }

    suspend fun editPhoneNumber() {
        when (_authState.value) {
            is TdAuthState.WaitCode -> _authState.value = TdAuthState.WaitPhoneNumber
            is TdAuthState.WaitPassword, is TdAuthState.Error -> resetClientToPhoneEntry()
            else -> Unit
        }
    }

    private suspend fun resetClientToPhoneEntry() {
        _authState.value = TdAuthState.Initializing
        wipeActiveSlotOnClose = false
        slotPendingSwitch = null
        if (client != null) {
            runCatching { send(TdApi.Close()) }.onFailure {
                client = null
                start()
            }
        } else {
            start()
        }
    }

    suspend fun terminateSession(sessionId: Long): Result<Unit> = runCatching {
        send(TdApi.TerminateSession(sessionId))
        Unit
    }

    suspend fun sendPhoneNumber(phone: String): Result<Unit> = runCatching {
        send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null))
        Unit
    }

    suspend fun checkAuthCode(code: String): Result<Unit> = runCatching {
        send(TdApi.CheckAuthenticationCode(code.trim()))
        Unit
    }

    suspend fun resendAuthCode(): Result<Unit> = runCatching {
        send(TdApi.ResendAuthenticationCode())
        Unit
    }

    suspend fun checkPassword(password: String): Result<Unit> = runCatching {
        send(TdApi.CheckAuthenticationPassword(password))
        Unit
    }

    suspend fun logout(wipeAllLocalData: Boolean = true) {
        _authState.value = TdAuthState.LoggingOut
        wipeActiveSlotOnClose = true
        val activeSlot = sessionStore.activeAccountId.value
        runCatching { send(TdApi.LogOut()) }
        if (wipeAllLocalData) {
            sessionStore.wipeOnLogout()
            accountsRootDir.deleteRecursively()
        } else {
            sessionStore.removeAccountSlot(activeSlot)
        }
    }

    suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): T {
        val activeClient = client ?: throw TdApiException(-1, "Telegram client is not initialized")
        return sendToClient(activeClient, function)
    }

    private suspend fun <T : TdApi.Object> sendToClient(targetClient: Client, function: TdApi.Function<T>): T {
        val deferred = CompletableDeferred<T>()
        targetClient.send(
            function,
            { result ->
                when (result) {
                    is TdApi.Error -> deferred.completeExceptionally(TdApiException(result.code, result.message.orEmpty()))
                    else -> {
                        @Suppress("UNCHECKED_CAST")
                        deferred.complete(result as T)
                    }
                }
            },
            { error -> deferred.completeExceptionally(error) }
        )
        return deferred.await()
    }

    companion object {
        private const val TAG = "TdLibManager"
    }
}
