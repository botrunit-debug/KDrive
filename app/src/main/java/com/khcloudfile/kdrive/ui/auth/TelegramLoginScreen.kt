package com.khcloudfile.kdrive.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.data.telegram.TdAuthState
import com.khcloudfile.kdrive.ui.components.KDriveBrandBadge
import com.khcloudfile.kdrive.ui.components.TelegramPaperPlaneBadge
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramLoginScreen(
    tdAuthState: TdAuthState,
    uiState: AuthUiState,
    hasSavedSession: Boolean = false,
    onSelectCountry: (CountryDialOption) -> Unit = {},
    onCountryCodeChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onSubmitPhone: () -> Unit,
    onEditPhoneNumber: () -> Unit,
    onOtpChange: (String) -> Unit,
    onSubmitOtp: () -> Unit,
    onResendCode: () -> Unit,
    onEmailChange: (String) -> Unit = {},
    onSubmitEmail: () -> Unit = {},
    onEmailCodeChange: (String) -> Unit = {},
    onSubmitEmailCode: () -> Unit = {},
    onPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onRetryInit: () -> Unit,
    onConsumeSnackbar: () -> Unit = {},
    onSkip: (() -> Unit)? = null,
    isAddAccountMode: Boolean = false,
    onCancelAddAccount: (() -> Unit)? = null
) {
    val kColors = LocalKDriveColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showCountrySheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onConsumeSnackbar()
        }
    }

    if (isAddAccountMode && onCancelAddAccount != null) {
        BackHandler(enabled = !uiState.isSubmitting && tdAuthState !is TdAuthState.WaitCode && tdAuthState !is TdAuthState.WaitPassword) {
            onCancelAddAccount()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.systemBars
    ) { innerPadding ->
        BoxWithConstraints(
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
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val availableHeight = maxHeight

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

            if (!isAddAccountMode && onSkip != null) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .testTag("login_skip_btn")
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .defaultMinSize(minHeight = availableHeight)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                KDriveBrandBadge(
                    size = 82.dp,
                    badgeColor = kColors.heroCardBackground,
                    cloudColor = kColors.heroCardOnBackground,
                    planeColor = kColors.telegramAccent
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (isAddAccountMode) "Switch Account" else "KDrive",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isAddAccountMode) {
                        "Sign in with another Telegram number to replace the active account."
                    } else {
                        "Unlimited encrypted cloud drive powered by Telegram"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(26.dp))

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
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Text(
                                        text = when {
                                            state is TdAuthState.LoggingOut -> "Signing out & wiping local session..."
                                            hasSavedSession -> "Restoring encrypted Telegram session..."
                                            else -> "Connecting to Telegram..."
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                TdAuthState.MissingApiCredentials -> {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = "Connection unavailable",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Service Unavailable",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Telegram client configuration is unavailable in this build. Please contact support or reinstall.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Button(
                                        onClick = onRetryInit,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = kColors.telegramAccent,
                                            contentColor = Color(0xFF061320)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                    ) {
                                        Text("Retry Connection", style = MaterialTheme.typography.labelLarge)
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
                                            text = "Phone Sign In",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Enter your phone number to log in",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(enabled = !uiState.isSubmitting) { showCountrySheet = true }
                                            .testTag("country_picker_button")
                                    ) {
                                        val selectedName = SUPPORTED_COUNTRIES.firstOrNull {
                                            it.dialCode == uiState.countryCode
                                        }?.name ?: "Custom Country Code"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(text = uiState.countryFlag, fontSize = 20.sp)
                                                Text(
                                                    text = selectedName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = uiState.countryCode,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = kColors.telegramAccent
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDropDown,
                                                    contentDescription = "Choose country code",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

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
                                            keyboardActions = KeyboardActions(onDone = {
                                                if (!uiState.isSubmitting) onSubmitPhone()
                                            }),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = authTextFieldColors(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("phone_number_input")
                                        )
                                    }

                                    AuthStatusMessages(uiState)

                                    Spacer(modifier = Modifier.height(22.dp))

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
                                                text = "Next",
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
                                        text = "Verification Code",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "We sent a verification code via ${state.codeTypeHint} to:",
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
                                        label = { Text("Verification code") },
                                        placeholder = { Text("12345") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.titleLarge.copy(
                                            textAlign = TextAlign.Center,
                                            letterSpacing = if (state.isAlphanumeric) 2.sp else 6.sp
                                        ),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = if (state.isAlphanumeric) KeyboardType.Text else KeyboardType.Number,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(onDone = {
                                            if (!uiState.isSubmitting) onSubmitOtp()
                                        }),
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
                                            Text("Next", style = MaterialTheme.typography.labelLarge)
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

                                is TdAuthState.WaitEmailAddress -> {
                                    BackHandler(enabled = !uiState.isSubmitting) { onEditPhoneNumber() }
                                    Icon(
                                        imageVector = Icons.Rounded.Email,
                                        contentDescription = null,
                                        tint = kColors.telegramAccent,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Email Verification",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Enter an email address to receive your Telegram login code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    OutlinedTextField(
                                        value = uiState.emailAddress,
                                        onValueChange = onEmailChange,
                                        label = { Text("Email address") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(onDone = {
                                            if (!uiState.isSubmitting) onSubmitEmail()
                                        }),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = authTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                                    )
                                    AuthStatusMessages(uiState)
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Button(
                                        onClick = onSubmitEmail,
                                        enabled = !uiState.isSubmitting,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = kColors.telegramAccent,
                                            contentColor = Color(0xFF061320)
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(54.dp)
                                    ) {
                                        if (uiState.isSubmitting) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = Color(0xFF061320))
                                        } else {
                                            Text("Next", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }

                                is TdAuthState.WaitEmailCode -> {
                                    BackHandler(enabled = !uiState.isSubmitting) { onEditPhoneNumber() }
                                    Icon(
                                        imageVector = Icons.Rounded.Email,
                                        contentDescription = null,
                                        tint = kColors.telegramAccent,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Email Code",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (state.emailPattern.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Enter the code sent to ${state.emailPattern}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    OutlinedTextField(
                                        value = uiState.emailCode,
                                        onValueChange = onEmailCodeChange,
                                        label = { Text("Email code") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(onDone = {
                                            if (!uiState.isSubmitting) onSubmitEmailCode()
                                        }),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = authTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_email_code_input")
                                    )
                                    AuthStatusMessages(uiState)
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Button(
                                        onClick = onSubmitEmailCode,
                                        enabled = !uiState.isSubmitting,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = kColors.telegramAccent,
                                            contentColor = Color(0xFF061320)
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(54.dp)
                                    ) {
                                        if (uiState.isSubmitting) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = Color(0xFF061320))
                                        } else {
                                            Text("Next", style = MaterialTheme.typography.labelLarge)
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
                                        keyboardActions = KeyboardActions(onDone = {
                                            if (!uiState.isSubmitting) onSubmitPassword()
                                        }),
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
                                            Text("Submit", style = MaterialTheme.typography.labelLarge)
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
                                        Text("Try Again")
                                    }
                                }

                                TdAuthState.Ready -> {
                                    CircularProgressIndicator(color = kColors.telegramAccent)
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    if (showCountrySheet) {
        var searchQuery by remember { mutableStateOf("") }
        val filtered = remember(searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) SUPPORTED_COUNTRIES
            else SUPPORTED_COUNTRIES.filter {
                it.name.lowercase().contains(q) || it.dialCode.contains(q) || it.iso.lowercase().contains(q)
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showCountrySheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Select Country",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn {
                    items(filtered, key = { it.iso + it.dialCode }) { country ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCountry(country)
                                    showCountrySheet = false
                                }
                                .padding(vertical = 13.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(text = country.flag, fontSize = 20.sp)
                                Text(
                                    text = country.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = country.dialCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = kColors.telegramAccent
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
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
