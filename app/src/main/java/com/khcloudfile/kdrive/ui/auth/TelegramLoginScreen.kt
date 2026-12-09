package com.khcloudfile.kdrive.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.data.telegram.TdAuthState
import com.khcloudfile.kdrive.ui.components.KDriveBrandBadge
import com.khcloudfile.kdrive.ui.components.TelegramPaperPlaneBadge
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors

@Composable
fun TelegramLoginScreen(
    tdAuthState: TdAuthState,
    uiState: AuthUiState,
    onCountryCodeChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onSubmitPhone: () -> Unit,
    onEditPhoneNumber: () -> Unit,
    onOtpChange: (String) -> Unit,
    onSubmitOtp: () -> Unit,
    onResendCode: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onRetryInit: () -> Unit,
    isAddAccountMode: Boolean = false,
    onCancelAddAccount: (() -> Unit)? = null
) {
    val kColors = LocalKDriveColors.current

    if (isAddAccountMode && onCancelAddAccount != null) {
        BackHandler(enabled = !uiState.isSubmitting && tdAuthState !is TdAuthState.WaitCode && tdAuthState !is TdAuthState.WaitPassword) {
            onCancelAddAccount()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        if (isAddAccountMode && onCancelAddAccount != null) {
            IconButton(
                onClick = onCancelAddAccount,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .testTag("cancel_add_account_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            KDriveBrandBadge(
                size = 76.dp,
                badgeColor = kColors.heroCardBackground,
                cloudColor = kColors.heroCardOnBackground,
                planeColor = kColors.telegramAccent
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = if (isAddAccountMode) "Switch Account" else "KDrive",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isAddAccountMode) {
                    "Sign in with another Telegram number to replace the active account. Press Back to keep your current account."
                } else {
                    "Unlimited encrypted cloud drive powered by Telegram MTProto"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(26.dp)
                    ),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                AnimatedContent(
                    targetState = tdAuthState,
                    label = "auth_step_transition"
                ) { state ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (state) {
                            TdAuthState.Initializing, TdAuthState.LoggingOut -> {
                                Spacer(modifier = Modifier.height(16.dp))
                                CircularProgressIndicator(
                                    color = kColors.telegramAccent,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (state is TdAuthState.LoggingOut) {
                                        "Signing out & wiping local session..."
                                    } else {
                                        "Connecting to Telegram MTProto..."
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            TdAuthState.MissingApiCredentials -> {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Credentials required",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Telegram API Credentials Required",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Cloud storage stays locked until TELEGRAM_API_ID and TELEGRAM_API_HASH are configured in the AI Studio Secrets panel and rebuilt.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = onRetryInit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("retry_tdlib_init"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Retry Connection")
                                }
                            }

                            TdAuthState.WaitPhoneNumber -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TelegramPaperPlaneBadge(
                                        size = 28.dp,
                                        backgroundColor = kColors.telegramAccent,
                                        iconColor = Color.White
                                    )
                                    Text(
                                        text = "Sign in with Telegram",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Enter your Telegram phone number. Cloud storage stays locked until authentication completes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = uiState.countryCode,
                                        onValueChange = onCountryCodeChange,
                                        label = { Text("Code") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Phone,
                                            imeAction = ImeAction.Next
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = authTextFieldColors(),
                                        modifier = Modifier
                                            .width(96.dp)
                                            .testTag("country_code_input")
                                    )

                                    OutlinedTextField(
                                        value = uiState.phoneNumber,
                                        onValueChange = onPhoneChange,
                                        label = { Text("Phone number") },
                                        placeholder = { Text("1700000000") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Phone, contentDescription = null)
                                        },
                                        trailingIcon = {
                                            if (uiState.phoneNumber.isNotEmpty()) {
                                                IconButton(onClick = { onPhoneChange("") }) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Clear phone number"
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Phone,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(onDone = { onSubmitPhone() }),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = authTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("phone_number_input")
                                    )
                                }

                                AuthStatusMessages(uiState)

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = onSubmitPhone,
                                    enabled = !uiState.isSubmitting,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = kColors.telegramAccent,
                                        contentColor = Color(0xFF061320)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("send_code_button")
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = Color(0xFF061320)
                                        )
                                    } else {
                                        Text(
                                            text = "Send Verification Code",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }

                            is TdAuthState.WaitCode -> {
                                BackHandler(enabled = !uiState.isSubmitting) {
                                    onEditPhoneNumber()
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = kColors.telegramAccent,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Enter Verification Code",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Check your ${state.codeTypeHint} messages for the 5-digit login code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                val shownPhone = uiState.submittedPhoneNumber.ifBlank {
                                    "${uiState.countryCode}${uiState.phoneNumber}"
                                }
                                if (shownPhone.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    EditablePhoneChip(
                                        phone = shownPhone,
                                        enabled = !uiState.isSubmitting,
                                        onClick = onEditPhoneNumber
                                    )
                                }
                                Spacer(modifier = Modifier.height(18.dp))

                                OutlinedTextField(
                                    value = uiState.otpCode,
                                    onValueChange = onOtpChange,
                                    label = { Text("OTP Code") },
                                    placeholder = { Text("12345") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { onSubmitOtp() }),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = authTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_code_input")
                                )

                                AuthStatusMessages(uiState)

                                Spacer(modifier = Modifier.height(18.dp))

                                Button(
                                    onClick = onSubmitOtp,
                                    enabled = !uiState.isSubmitting,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = kColors.telegramAccent,
                                        contentColor = Color(0xFF061320)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("verify_otp_button")
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = Color(0xFF061320)
                                        )
                                    } else {
                                        Text("Verify & Continue", style = MaterialTheme.typography.labelLarge)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = onEditPhoneNumber,
                                        enabled = !uiState.isSubmitting,
                                        modifier = Modifier.testTag("edit_phone_button")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Edit Number")
                                    }
                                    TextButton(
                                        onClick = onResendCode,
                                        enabled = !uiState.isSubmitting,
                                        modifier = Modifier.testTag("resend_code_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Resend Code")
                                    }
                                }
                            }

                            is TdAuthState.WaitPassword -> {
                                BackHandler(enabled = !uiState.isSubmitting) {
                                    onEditPhoneNumber()
                                }
                                var showPwd by remember { mutableStateOf(false) }
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = kColors.telegramAccent,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Two-Step Verification",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (state.hint.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Hint: ${state.hint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val shownPhone = uiState.submittedPhoneNumber.ifBlank {
                                    "${uiState.countryCode}${uiState.phoneNumber}"
                                }
                                if (shownPhone.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    EditablePhoneChip(
                                        phone = shownPhone,
                                        enabled = !uiState.isSubmitting,
                                        onClick = onEditPhoneNumber
                                    )
                                }
                                Spacer(modifier = Modifier.height(18.dp))

                                OutlinedTextField(
                                    value = uiState.password,
                                    onValueChange = onPasswordChange,
                                    label = { Text("2FA Cloud Password") },
                                    singleLine = true,
                                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showPwd = !showPwd }) {
                                            Icon(
                                                imageVector = if (showPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle password visibility"
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { onSubmitPassword() }),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = authTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("two_factor_password_input")
                                )

                                AuthStatusMessages(uiState)

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = onSubmitPassword,
                                    enabled = !uiState.isSubmitting,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = kColors.telegramAccent,
                                        contentColor = Color(0xFF061320)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("verify_password_button")
                                ) {
                                    if (uiState.isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp,
                                            color = Color(0xFF061320)
                                        )
                                    } else {
                                        Text("Unlock Cloud Drive", style = MaterialTheme.typography.labelLarge)
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = onEditPhoneNumber,
                                    enabled = !uiState.isSubmitting
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Change Phone Number")
                                }
                            }

                            is TdAuthState.Error -> {
                                BackHandler { onEditPhoneNumber() }
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = onRetryInit,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp)
                                ) {
                                    Text("Edit Phone Number")
                                }
                            }

                            TdAuthState.Ready -> {
                                CircularProgressIndicator(color = kColors.telegramAccent)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = kColors.onlineGreen,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Keystore-encrypted MTProto session · Private storage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditablePhoneChip(
    phone: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = kColors.telegramAccent.copy(alpha = 0.14f),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("editable_phone_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = phone,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit phone number",
                tint = kColors.telegramAccent,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun AuthStatusMessages(uiState: AuthUiState) {
    if (!uiState.errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = uiState.errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
    } else if (!uiState.infoMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = uiState.infoMessage,
            style = MaterialTheme.typography.bodySmall,
            color = LocalKDriveColors.current.onlineGreen,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalKDriveColors.current.telegramAccent,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
)
