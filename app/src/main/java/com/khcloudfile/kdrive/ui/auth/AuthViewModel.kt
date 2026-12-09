package com.khcloudfile.kdrive.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.telegram.TdAuthState
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val phoneNumber: String = "",
    val countryCode: String = "+880",
    val submittedPhoneNumber: String = "",
    val otpCode: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isAppLocked: Boolean = false,
    val appLockPinError: String? = null
)

class AuthViewModel(
    private val tdLibManager: TdLibManager,
    private val sessionStore: SecureSessionStore,
    private val storageRepository: TelegramStorageRepository
) : ViewModel() {

    val tdAuthState: StateFlow<TdAuthState> = tdLibManager.authState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TdAuthState.Initializing)

    val pendingAddAuthState: StateFlow<TdAuthState?> = tdLibManager.pendingAddAuthState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val biometricEnabled: StateFlow<Boolean> = sessionStore.biometricEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val appLockEnabled: StateFlow<Boolean> = sessionStore.appLockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _uiState = MutableStateFlow(
        AuthUiState(isAppLocked = sessionStore.appLockEnabled.value)
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _pendingUiState = MutableStateFlow(AuthUiState())
    val pendingUiState: StateFlow<AuthUiState> = _pendingUiState.asStateFlow()

    init {
        tdLibManager.start()
        viewModelScope.launch {
            tdLibManager.authState.collect { auth ->
                if (auth is TdAuthState.Ready) {
                    storageRepository.syncFromTelegram()
                }
            }
        }
        viewModelScope.launch {
            var wasAdding = false
            tdLibManager.pendingAddAuthState.collect { pending ->
                if (pending != null && !wasAdding) {
                    _pendingUiState.value = AuthUiState()
                    wasAdding = true
                } else if (pending == null && wasAdding) {
                    wasAdding = false
                    _pendingUiState.value = AuthUiState()
                }
            }
        }
        viewModelScope.launch {
            combine(sessionStore.appLockEnabled, tdLibManager.authState) { lockEnabled, auth ->
                lockEnabled to auth
            }.collect { (lockEnabled, auth) ->
                if (!lockEnabled || auth !is TdAuthState.Ready) {
                    _uiState.value = _uiState.value.copy(isAppLocked = false)
                }
            }
        }
    }

    fun updateCountryCode(code: String) {
        val cleaned = if (code.startsWith("+")) code else "+$code"
        _uiState.value = _uiState.value.copy(countryCode = cleaned.take(6), errorMessage = null)
    }

    fun updatePhoneNumber(phone: String) {
        _uiState.value = _uiState.value.copy(phoneNumber = phone.filter { it.isDigit() || it == '+' }, errorMessage = null)
    }

    fun updateOtpCode(code: String) {
        _uiState.value = _uiState.value.copy(otpCode = code.filter { it.isDigit() }.take(8), errorMessage = null)
    }

    fun updatePassword(password: String) {
        _uiState.value = _uiState.value.copy(password = password, errorMessage = null)
    }

    fun submitPhoneNumber() {
        val raw = _uiState.value.phoneNumber.trim()
        if (raw.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter a valid phone number.")
            return
        }
        val fullPhone = if (raw.startsWith("+")) raw else "${_uiState.value.countryCode.trim()}$raw"
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                submittedPhoneNumber = fullPhone,
                isSubmitting = true,
                errorMessage = null,
                infoMessage = null
            )
            tdLibManager.sendPhoneNumber(fullPhone)
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Could not send verification code."
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        otpCode = "",
                        infoMessage = "Verification code sent to $fullPhone"
                    )
                }
        }
    }

    fun editPhoneNumber() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                otpCode = "",
                password = "",
                isSubmitting = false,
                errorMessage = null,
                infoMessage = null
            )
            tdLibManager.editPhoneNumber()
        }
    }

    fun submitOtpCode() {
        val code = _uiState.value.otpCode.trim()
        if (code.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter the verification code sent by Telegram.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null)
            tdLibManager.checkAuthCode(code)
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Invalid verification code."
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, otpCode = "")
                }
        }
    }

    fun resendCode() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null)
            tdLibManager.resendAuthCode()
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(isSubmitting = false, errorMessage = err.message)
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, infoMessage = "Code resent via Telegram / SMS.")
                }
        }
    }

    fun submitPassword() {
        val pwd = _uiState.value.password
        if (pwd.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter your 2FA cloud password.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null)
            tdLibManager.checkPassword(pwd)
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Incorrect 2FA password."
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, password = "")
                }
        }
    }

    // ---- Safe Single-Account Replacement Flow (+ Add Account) ----

    fun updatePendingCountryCode(code: String) {
        val cleaned = if (code.startsWith("+")) code else "+$code"
        _pendingUiState.value = _pendingUiState.value.copy(countryCode = cleaned.take(6), errorMessage = null)
    }

    fun updatePendingPhoneNumber(phone: String) {
        _pendingUiState.value = _pendingUiState.value.copy(phoneNumber = phone.filter { it.isDigit() || it == '+' }, errorMessage = null)
    }

    fun updatePendingOtpCode(code: String) {
        _pendingUiState.value = _pendingUiState.value.copy(otpCode = code.filter { it.isDigit() }.take(8), errorMessage = null)
    }

    fun updatePendingPassword(password: String) {
        _pendingUiState.value = _pendingUiState.value.copy(password = password, errorMessage = null)
    }

    fun submitPendingPhoneNumber() {
        val raw = _pendingUiState.value.phoneNumber.trim()
        if (raw.length < 6) {
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = "Enter a valid phone number.")
            return
        }
        val fullPhone = if (raw.startsWith("+")) raw else "${_pendingUiState.value.countryCode.trim()}$raw"
        viewModelScope.launch {
            _pendingUiState.value = _pendingUiState.value.copy(
                submittedPhoneNumber = fullPhone,
                isSubmitting = true,
                errorMessage = null,
                infoMessage = null
            )
            tdLibManager.pendingSendPhoneNumber(fullPhone)
                .onFailure { err ->
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Could not send verification code."
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        otpCode = "",
                        infoMessage = "Verification code sent to $fullPhone"
                    )
                }
        }
    }

    fun editPendingPhoneNumber() {
        viewModelScope.launch {
            _pendingUiState.value = _pendingUiState.value.copy(
                otpCode = "",
                password = "",
                isSubmitting = false,
                errorMessage = null,
                infoMessage = null
            )
            tdLibManager.pendingEditPhoneNumber()
        }
    }

    fun submitPendingOtpCode() {
        val code = _pendingUiState.value.otpCode.trim()
        if (code.length < 4) {
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = "Enter the verification code sent by Telegram.")
            return
        }
        viewModelScope.launch {
            _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = true, errorMessage = null)
            tdLibManager.pendingCheckAuthCode(code)
                .onFailure { err ->
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Invalid verification code."
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, otpCode = "")
                }
        }
    }

    fun resendPendingCode() {
        viewModelScope.launch {
            _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = true, errorMessage = null)
            tdLibManager.pendingResendAuthCode()
                .onFailure { err ->
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, errorMessage = err.message)
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, infoMessage = "Code resent.")
                }
        }
    }

    fun submitPendingPassword() {
        val pwd = _pendingUiState.value.password
        if (pwd.isEmpty()) {
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = "Enter your 2FA cloud password.")
            return
        }
        viewModelScope.launch {
            _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = true, errorMessage = null)
            tdLibManager.pendingCheckPassword(pwd)
                .onFailure { err ->
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Incorrect 2FA password."
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, password = "")
                }
        }
    }

    fun cancelAddAccount() {
        tdLibManager.cancelPendingAddAccountLogin()
    }

    fun lockIfEnabled() {
        if (sessionStore.appLockEnabled.value && tdAuthState.value is TdAuthState.Ready) {
            _uiState.value = _uiState.value.copy(isAppLocked = true, appLockPinError = null)
        }
    }

    fun onAppBackgrounded() {
        sessionStore.recordBackgroundTimestamp()
    }

    fun onAppForegrounded() {
        if (tdAuthState.value is TdAuthState.Ready && sessionStore.shouldAutoLockNow()) {
            _uiState.value = _uiState.value.copy(isAppLocked = true, appLockPinError = null)
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        return if (sessionStore.verifyPin(pin)) {
            _uiState.value = _uiState.value.copy(isAppLocked = false, appLockPinError = null)
            true
        } else {
            _uiState.value = _uiState.value.copy(appLockPinError = "Incorrect PIN. Try again.")
            false
        }
    }

    fun unlockWithBiometric() {
        _uiState.value = _uiState.value.copy(isAppLocked = false, appLockPinError = null)
    }

    fun retryInitialization() {
        if (tdLibManager.authState.value is TdAuthState.Error) {
            editPhoneNumber()
        } else {
            tdLibManager.start()
        }
    }
}
