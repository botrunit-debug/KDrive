package com.khcloudfile.kdrive.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.telegram.AuthStepContext
import com.khcloudfile.kdrive.data.telegram.TdAuthState
import com.khcloudfile.kdrive.data.telegram.TdlibAuthManager
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CountryDialOption(
    val name: String,
    val iso: String,
    val dialCode: String,
    val flag: String
)

val SUPPORTED_COUNTRIES = listOf(
    CountryDialOption("Bangladesh", "BD", "+880", "🇧🇩"),
    CountryDialOption("United States", "US", "+1", "🇺🇸"),
    CountryDialOption("United Kingdom", "GB", "+44", "🇬🇧"),
    CountryDialOption("India", "IN", "+91", "🇮🇳"),
    CountryDialOption("Pakistan", "PK", "+92", "🇵🇰"),
    CountryDialOption("United Arab Emirates", "AE", "+971", "🇦🇪"),
    CountryDialOption("Saudi Arabia", "SA", "+966", "🇸🇦"),
    CountryDialOption("Malaysia", "MY", "+60", "🇲🇾"),
    CountryDialOption("Singapore", "SG", "+65", "🇸🇬"),
    CountryDialOption("Indonesia", "ID", "+62", "🇮🇩"),
    CountryDialOption("Canada", "CA", "+1", "🇨🇦"),
    CountryDialOption("Australia", "AU", "+61", "🇦🇺"),
    CountryDialOption("Germany", "DE", "+49", "🇩🇪"),
    CountryDialOption("France", "FR", "+33", "🇫🇷"),
    CountryDialOption("Italy", "IT", "+39", "🇮🇹"),
    CountryDialOption("Turkey", "TR", "+90", "🇹🇷"),
    CountryDialOption("Qatar", "QA", "+974", "🇶🇦"),
    CountryDialOption("Kuwait", "KW", "+965", "🇰🇼"),
    CountryDialOption("Oman", "OM", "+968", "🇴🇲"),
    CountryDialOption("Japan", "JP", "+81", "🇯🇵"),
    CountryDialOption("South Korea", "KR", "+82", "🇰🇷"),
    CountryDialOption("Brazil", "BR", "+55", "🇧🇷"),
    CountryDialOption("Russia", "RU", "+7", "🇷🇺")
)

data class AuthUiState(
    val phoneNumber: String = "",
    val countryCode: String = "+880",
    val countryIso: String = "BD",
    val countryFlag: String = "🇧🇩",
    val submittedPhoneNumber: String = "",
    val otpCode: String = "",
    val emailAddress: String = "",
    val emailCode: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val snackbarMessage: String? = null,
    val isAppLocked: Boolean = false,
    val appLockPinError: String? = null
)

class AuthViewModel(
    private val tdlibAuthManager: TdlibAuthManager,
    private val sessionStore: SecureSessionStore,
    private val storageRepository: TelegramStorageRepository
) : ViewModel() {

    val tdAuthState: StateFlow<TdAuthState> = tdlibAuthManager.authState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TdAuthState.Initializing)

    val pendingAddAuthState: StateFlow<TdAuthState?> = tdlibAuthManager.pendingAddAuthState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val hasSavedSession: StateFlow<Boolean> = tdlibAuthManager.hasValidSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), sessionStore.hasValidSession.value)

    val biometricEnabled: StateFlow<Boolean> = sessionStore.biometricEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val appLockEnabled: StateFlow<Boolean> = sessionStore.appLockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _uiState = MutableStateFlow(
        AuthUiState(
            isAppLocked = sessionStore.appLockEnabled.value
        )
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _pendingUiState = MutableStateFlow(AuthUiState())
    val pendingUiState: StateFlow<AuthUiState> = _pendingUiState.asStateFlow()

    init {
        tdlibAuthManager.start()
        viewModelScope.launch {
            tdlibAuthManager.authState.collect { auth ->
                if (auth is TdAuthState.Ready) {
                    storageRepository.syncFromTelegram()
                }
            }
        }
        viewModelScope.launch {
            var wasAdding = false
            tdlibAuthManager.pendingAddAuthState.collect { pending ->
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
            combine(sessionStore.appLockEnabled, tdlibAuthManager.authState) { lockEnabled, auth ->
                lockEnabled to auth
            }.collect { (lockEnabled, auth) ->
                if (!lockEnabled || auth !is TdAuthState.Ready) {
                    _uiState.value = _uiState.value.copy(isAppLocked = false)
                }
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }

    fun consumePendingSnackbar() {
        _pendingUiState.value = _pendingUiState.value.copy(snackbarMessage = null)
    }

    fun selectCountry(option: CountryDialOption) {
        _uiState.value = _uiState.value.copy(
            countryCode = option.dialCode,
            countryIso = option.iso,
            countryFlag = option.flag,
            errorMessage = null
        )
    }

    fun updateCountryCode(code: String) {
        val digits = code.filter { it.isDigit() }.take(5)
        val cleaned = if (digits.isEmpty()) "+" else "+$digits"
        val matched = SUPPORTED_COUNTRIES.firstOrNull { it.dialCode == cleaned }
        _uiState.value = _uiState.value.copy(
            countryCode = cleaned,
            countryIso = matched?.iso ?: "GL",
            countryFlag = matched?.flag ?: "🌐",
            errorMessage = null
        )
    }

    fun updatePhoneNumber(phone: String) {
        val normalized = buildString {
            phone.forEach { ch ->
                when {
                    ch == '+' && isEmpty() -> append('+')
                    ch.isDigit() -> {
                        val v = Character.getNumericValue(ch)
                        if (v in 0..9) append(('0'.code + v).toChar())
                    }
                }
            }
        }.take(16)
        _uiState.value = _uiState.value.copy(
            phoneNumber = normalized,
            errorMessage = null
        )
    }

    fun updateOtpCode(code: String) {
        val waitState = tdlibAuthManager.authState.value as? TdAuthState.WaitCode
        val cleaned = normalizeOtpInput(code, waitState?.isAlphanumeric == true, waitState?.expectedLength ?: 6)
        _uiState.value = _uiState.value.copy(
            otpCode = cleaned,
            errorMessage = null
        )
    }

    fun updateEmailAddress(email: String) {
        _uiState.value = _uiState.value.copy(emailAddress = email, errorMessage = null)
    }

    fun updateEmailCode(code: String) {
        _uiState.value = _uiState.value.copy(emailCode = code.trim().take(12), errorMessage = null)
    }

    fun updatePassword(password: String) {
        _uiState.value = _uiState.value.copy(password = password, errorMessage = null)
    }

    fun submitPhoneNumber() {
        if (_uiState.value.isSubmitting) return
        val raw = _uiState.value.phoneNumber.trim()
        val dial = _uiState.value.countryCode.trim()
        val digitsCount = raw.count { it.isDigit() }
        if (digitsCount < 6 || (!raw.startsWith("+") && dial.count { it.isDigit() } == 0)) {
            val msg = "Invalid phone number format. Check your country code and number."
            _uiState.value = _uiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        val fullPhone = if (raw.startsWith("+")) raw else "$dial$raw"
        _uiState.value = _uiState.value.copy(
            submittedPhoneNumber = fullPhone,
            isSubmitting = true,
            errorMessage = null,
            infoMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.sendPhoneNumber(fullPhone)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.PHONE)
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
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
                emailAddress = "",
                emailCode = "",
                password = "",
                isSubmitting = false,
                errorMessage = null,
                infoMessage = null,
                snackbarMessage = null
            )
            tdlibAuthManager.editPhoneNumber()
        }
    }

    fun submitOtpCode() {
        if (_uiState.value.isSubmitting) return
        val code = _uiState.value.otpCode.trim()
        if (code.isBlank()) {
            val msg = "Please enter the verification code."
            _uiState.value = _uiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _uiState.value = _uiState.value.copy(
            isSubmitting = true,
            errorMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.checkAuthCode(code)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.OTP)
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, otpCode = "")
                }
        }
    }

    fun resendCode() {
        if (_uiState.value.isSubmitting) return
        _uiState.value = _uiState.value.copy(
            isSubmitting = true,
            errorMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.resendAuthCode()
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.RESEND)
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        otpCode = "",
                        infoMessage = "New code requested via Telegram / SMS."
                    )
                }
        }
    }

    fun submitEmailAddress() {
        if (_uiState.value.isSubmitting) return
        val email = _uiState.value.emailAddress.trim()
        if (email.isBlank() || !email.contains("@")) {
            val msg = "Enter a valid email address."
            _uiState.value = _uiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, snackbarMessage = null)
        viewModelScope.launch {
            tdlibAuthManager.setAuthEmailAddress(email)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.EMAIL)
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, emailCode = "")
                }
        }
    }

    fun submitEmailCode() {
        if (_uiState.value.isSubmitting) return
        val code = _uiState.value.emailCode.trim()
        if (code.isBlank()) {
            val msg = "Enter the email verification code."
            _uiState.value = _uiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _uiState.value = _uiState.value.copy(isSubmitting = true, errorMessage = null, snackbarMessage = null)
        viewModelScope.launch {
            tdlibAuthManager.checkEmailCode(code)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.EMAIL)
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, emailCode = "")
                }
        }
    }

    fun submitPassword() {
        if (_uiState.value.isSubmitting) return
        val pwd = _uiState.value.password
        if (pwd.isEmpty()) {
            val msg = "Enter your 2FA cloud password."
            _uiState.value = _uiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _uiState.value = _uiState.value.copy(
            isSubmitting = true,
            errorMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.checkPassword(pwd)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.PASSWORD)
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isSubmitting = false, password = "")
                }
        }
    }

    // ---- Safe Single-Account Replacement Flow (+ Add Account) ----

    fun selectPendingCountry(option: CountryDialOption) {
        _pendingUiState.value = _pendingUiState.value.copy(
            countryCode = option.dialCode,
            countryIso = option.iso,
            countryFlag = option.flag,
            errorMessage = null
        )
    }

    fun updatePendingCountryCode(code: String) {
        val digits = code.filter { it.isDigit() }.take(5)
        val cleaned = if (digits.isEmpty()) "+" else "+$digits"
        val matched = SUPPORTED_COUNTRIES.firstOrNull { it.dialCode == cleaned }
        _pendingUiState.value = _pendingUiState.value.copy(
            countryCode = cleaned,
            countryIso = matched?.iso ?: "GL",
            countryFlag = matched?.flag ?: "🌐",
            errorMessage = null
        )
    }

    fun updatePendingPhoneNumber(phone: String) {
        val normalized = buildString {
            phone.forEach { ch ->
                when {
                    ch == '+' && isEmpty() -> append('+')
                    ch.isDigit() -> {
                        val v = Character.getNumericValue(ch)
                        if (v in 0..9) append(('0'.code + v).toChar())
                    }
                }
            }
        }.take(16)
        _pendingUiState.value = _pendingUiState.value.copy(
            phoneNumber = normalized,
            errorMessage = null
        )
    }

    fun updatePendingOtpCode(code: String) {
        val waitState = tdlibAuthManager.pendingAddAuthState.value as? TdAuthState.WaitCode
        val cleaned = normalizeOtpInput(code, waitState?.isAlphanumeric == true, waitState?.expectedLength ?: 6)
        _pendingUiState.value = _pendingUiState.value.copy(
            otpCode = cleaned,
            errorMessage = null
        )
    }

    fun updatePendingEmailAddress(email: String) {
        _pendingUiState.value = _pendingUiState.value.copy(emailAddress = email, errorMessage = null)
    }

    fun updatePendingEmailCode(code: String) {
        _pendingUiState.value = _pendingUiState.value.copy(emailCode = code.trim().take(12), errorMessage = null)
    }

    fun updatePendingPassword(password: String) {
        _pendingUiState.value = _pendingUiState.value.copy(password = password, errorMessage = null)
    }

    fun submitPendingPhoneNumber() {
        if (_pendingUiState.value.isSubmitting) return
        val raw = _pendingUiState.value.phoneNumber.trim()
        val dial = _pendingUiState.value.countryCode.trim()
        if (raw.count { it.isDigit() } < 6) {
            val msg = "Invalid phone number format."
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        val fullPhone = if (raw.startsWith("+")) raw else "$dial$raw"
        _pendingUiState.value = _pendingUiState.value.copy(
            submittedPhoneNumber = fullPhone,
            isSubmitting = true,
            errorMessage = null,
            infoMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.pendingSendPhoneNumber(fullPhone)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.PHONE)
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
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
                emailAddress = "",
                emailCode = "",
                password = "",
                isSubmitting = false,
                errorMessage = null,
                infoMessage = null,
                snackbarMessage = null
            )
            tdlibAuthManager.pendingEditPhoneNumber()
        }
    }

    fun submitPendingOtpCode() {
        if (_pendingUiState.value.isSubmitting) return
        val code = _pendingUiState.value.otpCode.trim()
        if (code.isBlank()) {
            val msg = "Please enter the verification code."
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _pendingUiState.value = _pendingUiState.value.copy(
            isSubmitting = true,
            errorMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.pendingCheckAuthCode(code)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.OTP)
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, otpCode = "")
                }
        }
    }

    fun resendPendingCode() {
        if (_pendingUiState.value.isSubmitting) return
        _pendingUiState.value = _pendingUiState.value.copy(
            isSubmitting = true,
            errorMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.pendingResendAuthCode()
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.RESEND)
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        otpCode = "",
                        infoMessage = "New code requested."
                    )
                }
        }
    }

    fun submitPendingEmailAddress() {
        if (_pendingUiState.value.isSubmitting) return
        val email = _pendingUiState.value.emailAddress.trim()
        if (email.isBlank() || !email.contains("@")) {
            val msg = "Enter a valid email address."
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = true, errorMessage = null, snackbarMessage = null)
        viewModelScope.launch {
            tdlibAuthManager.pendingSetAuthEmailAddress(email)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.EMAIL)
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, emailCode = "")
                }
        }
    }

    fun submitPendingEmailCode() {
        if (_pendingUiState.value.isSubmitting) return
        val code = _pendingUiState.value.emailCode.trim()
        if (code.isBlank()) {
            val msg = "Enter the email verification code."
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = true, errorMessage = null, snackbarMessage = null)
        viewModelScope.launch {
            tdlibAuthManager.pendingCheckEmailCode(code)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.EMAIL)
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, emailCode = "")
                }
        }
    }

    fun submitPendingPassword() {
        if (_pendingUiState.value.isSubmitting) return
        val pwd = _pendingUiState.value.password
        if (pwd.isEmpty()) {
            val msg = "Enter your 2FA cloud password."
            _pendingUiState.value = _pendingUiState.value.copy(errorMessage = msg, snackbarMessage = msg)
            return
        }
        _pendingUiState.value = _pendingUiState.value.copy(
            isSubmitting = true,
            errorMessage = null,
            snackbarMessage = null
        )
        viewModelScope.launch {
            tdlibAuthManager.pendingCheckPassword(pwd)
                .onFailure { err ->
                    val mapped = tdlibAuthManager.mapError(err, AuthStepContext.PASSWORD)
                    _pendingUiState.value = _pendingUiState.value.copy(
                        isSubmitting = false,
                        errorMessage = mapped.userMessage,
                        snackbarMessage = mapped.userMessage
                    )
                }
                .onSuccess {
                    _pendingUiState.value = _pendingUiState.value.copy(isSubmitting = false, password = "")
                }
        }
    }

    private fun normalizeOtpInput(input: String, alphanumeric: Boolean, expectedLength: Int): String {
        val maxLen = expectedLength.coerceAtLeast(8)
        if (alphanumeric) {
            return input.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(maxLen)
        }
        return buildString {
            input.forEach { ch ->
                if (ch.isDigit()) {
                    val v = Character.getNumericValue(ch)
                    if (v in 0..9) append(('0'.code + v).toChar())
                }
            }
        }.take(maxLen)
    }

    fun cancelAddAccount() {
        tdlibAuthManager.cancelPendingAddAccountLogin()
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
        if (tdlibAuthManager.authState.value is TdAuthState.Error) {
            editPhoneNumber()
        } else {
            tdlibAuthManager.start()
        }
    }
}
