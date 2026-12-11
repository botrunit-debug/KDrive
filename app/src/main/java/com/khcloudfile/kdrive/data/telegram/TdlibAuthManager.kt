package com.khcloudfile.kdrive.data.telegram

import com.khcloudfile.kdrive.data.security.SecureSessionStore
import kotlinx.coroutines.flow.StateFlow

data class AuthActionError(
    val userMessage: String,
    val floodWaitSeconds: Int? = null
)

class TdlibAuthManager(
    private val tdLibManager: TdLibManager,
    private val sessionStore: SecureSessionStore
) {
    val authState: StateFlow<TdAuthState> = tdLibManager.authState
    val pendingAddAuthState: StateFlow<TdAuthState?> = tdLibManager.pendingAddAuthState
    val hasValidSession: StateFlow<Boolean> = sessionStore.hasValidSession

    fun start() {
        tdLibManager.start()
    }

    suspend fun restartWithUpdatedCredentials() {
        tdLibManager.restartWithUpdatedCredentials()
    }

    suspend fun sendPhoneNumber(phone: String): Result<Unit> =
        tdLibManager.sendPhoneNumber(phone)

    suspend fun checkAuthCode(code: String): Result<Unit> =
        tdLibManager.checkAuthCode(code)

    suspend fun resendAuthCode(): Result<Unit> =
        tdLibManager.resendAuthCode()

    suspend fun setAuthEmailAddress(email: String): Result<Unit> =
        tdLibManager.setAuthEmailAddress(email)

    suspend fun checkEmailCode(code: String): Result<Unit> =
        tdLibManager.checkEmailCode(code)

    suspend fun checkPassword(password: String): Result<Unit> =
        tdLibManager.checkPassword(password)

    suspend fun editPhoneNumber() {
        tdLibManager.editPhoneNumber()
    }

    suspend fun pendingSendPhoneNumber(phone: String): Result<Unit> =
        tdLibManager.pendingSendPhoneNumber(phone)

    suspend fun pendingCheckAuthCode(code: String): Result<Unit> =
        tdLibManager.pendingCheckAuthCode(code)

    suspend fun pendingResendAuthCode(): Result<Unit> =
        tdLibManager.pendingResendAuthCode()

    suspend fun pendingSetAuthEmailAddress(email: String): Result<Unit> =
        tdLibManager.pendingSetAuthEmailAddress(email)

    suspend fun pendingCheckEmailCode(code: String): Result<Unit> =
        tdLibManager.pendingCheckEmailCode(code)

    suspend fun pendingCheckPassword(password: String): Result<Unit> =
        tdLibManager.pendingCheckPassword(password)

    suspend fun pendingEditPhoneNumber() {
        tdLibManager.pendingEditPhoneNumber()
    }

    fun cancelPendingAddAccountLogin() {
        tdLibManager.cancelPendingAddAccountLogin()
    }

    fun mapError(error: Throwable, context: AuthStepContext): AuthActionError {
        val raw = error.message.orEmpty().trim()
        val upper = raw.uppercase()

        val floodRegex = Regex("""FLOOD_WAIT[_\s:]*(\d+)""")
        val floodMatch = floodRegex.find(upper)
        if (floodMatch != null) {
            val sec = floodMatch.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 60
            return AuthActionError(
                userMessage = "Too many attempts. Please wait ${sec}s before trying again.",
                floodWaitSeconds = sec
            )
        }

        if (upper.contains("PHONE_CODE_EMPTY")) {
            return AuthActionError("Please enter the verification code.")
        }
        if (upper.contains("PHONE_CODE_INVALID") || upper.contains("CODE_INVALID")) {
            return AuthActionError("Invalid verification code. Please check the latest code in Telegram or SMS and try again.")
        }
        if (upper.contains("PHONE_CODE_EXPIRED")) {
            return AuthActionError("Verification code expired. Tap Resend Code to get a new one.")
        }
        if (upper.contains("PHONE_NUMBER_INVALID")) {
            return AuthActionError("Invalid phone number format. Include your country code.")
        }
        if (upper.contains("PHONE_NUMBER_BANNED")) {
            return AuthActionError("This phone number is restricted by Telegram.")
        }
        if (upper.contains("EMAIL_INVALID") || upper.contains("EMAIL_NOT_ALLOWED")) {
            return AuthActionError("Please enter a valid email address supported by Telegram.")
        }
        if (upper.contains("PASSWORD_HASH_INVALID")) {
            return AuthActionError("Incorrect password. Please try again.")
        }
        if (upper.contains("NETWORK") || upper.contains("TIMEOUT") || upper.contains("CONNECTION") || upper.contains("HOST")) {
            return AuthActionError("Network error. Please check your internet connection.")
        }

        val fallback = when (context) {
            AuthStepContext.PHONE -> "Could not send verification code. Please check your number."
            AuthStepContext.OTP -> "Verification failed. Please check your code and try again."
            AuthStepContext.RESEND -> "Could not resend code right now. Please try again shortly."
            AuthStepContext.EMAIL -> "Could not verify email right now. Please try again."
            AuthStepContext.PASSWORD -> "Incorrect 2FA password. Please try again."
        }
        return AuthActionError(raw.ifBlank { fallback })
    }
}

enum class AuthStepContext {
    PHONE,
    OTP,
    RESEND,
    EMAIL,
    PASSWORD
}
