package com.khcloudfile.kdrive

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khcloudfile.kdrive.data.telegram.TdAuthState
import com.khcloudfile.kdrive.di.KDriveContainer
import com.khcloudfile.kdrive.ui.KDriveAppShell
import com.khcloudfile.kdrive.ui.auth.AppLockScreen
import com.khcloudfile.kdrive.ui.auth.AuthViewModel
import com.khcloudfile.kdrive.ui.auth.TelegramLoginScreen
import com.khcloudfile.kdrive.ui.extensions.ExtensionsViewModel
import com.khcloudfile.kdrive.ui.files.FilesViewModel
import com.khcloudfile.kdrive.ui.home.HomeViewModel
import com.khcloudfile.kdrive.ui.messages.MessagesViewModel
import com.khcloudfile.kdrive.ui.settings.SettingsViewModel
import com.khcloudfile.kdrive.ui.theme.KDriveTheme
import com.khcloudfile.kdrive.ui.transfers.TransfersViewModel
import com.khcloudfile.kdrive.ui.watch.WatchViewModel

class MainActivity : AppCompatActivity() {

    private val container: KDriveContainer by lazy {
        (application as KDriveApplication).container
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KDriveApplication.mainActivity = this
        runCatching { com.lagradost.cloudstream3.CommonActivity.setActivityInstance(this) }
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val factory = KDriveViewModelFactory(container)

        setContent {
            val themeMode by container.sessionStore.themeMode.collectAsStateWithLifecycle()
            val amoledBlack by container.sessionStore.amoledBlack.collectAsStateWithLifecycle()
            val appLanguage by container.sessionStore.appLanguage.collectAsStateWithLifecycle()
            val fontSizeOption by container.sessionStore.fontSizeOption.collectAsStateWithLifecycle()

            val authViewModel: AuthViewModel = viewModel(factory = factory)
            val tdAuthState by authViewModel.tdAuthState.collectAsStateWithLifecycle()
            val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
            val pendingAddAuthState by authViewModel.pendingAddAuthState.collectAsStateWithLifecycle()
            val pendingUiState by authViewModel.pendingUiState.collectAsStateWithLifecycle()
            val hasSavedSession by authViewModel.hasSavedSession.collectAsStateWithLifecycle()
            val biometricEnabled by authViewModel.biometricEnabled.collectAsStateWithLifecycle()
            val guestMode by container.sessionStore.guestMode.collectAsStateWithLifecycle()

            // Once a real Telegram session is ready, guest mode is no longer
            // needed; leaving it false makes the normal app the default.
            LaunchedEffect(tdAuthState, guestMode) {
                if (tdAuthState is TdAuthState.Ready && guestMode) {
                    container.sessionStore.setGuestMode(false)
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, authViewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> authViewModel.onAppBackgrounded()
                        Lifecycle.Event.ON_START -> {
                            authViewModel.onAppForegrounded()
                            if (container.tdLibManager.authState.value is TdAuthState.Ready) {
                                container.messagesRepository.syncChatsAsync(force = false)
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            KDriveTheme(
                themeMode = themeMode,
                amoledBlack = amoledBlack,
                appLanguage = appLanguage,
                fontSizeOption = fontSizeOption
            ) {
                when {
                    tdAuthState !is TdAuthState.Ready && !guestMode -> {
                        TelegramLoginScreen(
                            tdAuthState = tdAuthState,
                            uiState = authUiState,
                            hasSavedSession = hasSavedSession,
                            onSelectCountry = authViewModel::selectCountry,
                            onCountryCodeChange = authViewModel::updateCountryCode,
                            onPhoneChange = authViewModel::updatePhoneNumber,
                            onSubmitPhone = authViewModel::submitPhoneNumber,
                            onEditPhoneNumber = authViewModel::editPhoneNumber,
                            onOtpChange = authViewModel::updateOtpCode,
                            onSubmitOtp = authViewModel::submitOtpCode,
                            onResendCode = authViewModel::resendCode,
                            onEmailChange = authViewModel::updateEmailAddress,
                            onSubmitEmail = authViewModel::submitEmailAddress,
                            onEmailCodeChange = authViewModel::updateEmailCode,
                            onSubmitEmailCode = authViewModel::submitEmailCode,
                            onPasswordChange = authViewModel::updatePassword,
                            onSubmitPassword = authViewModel::submitPassword,
                            onRetryInit = authViewModel::retryInitialization,
                            onConsumeSnackbar = authViewModel::consumeSnackbar,
                            onSkip = { container.sessionStore.setGuestMode(true) }
                        )
                    }

                    pendingAddAuthState != null -> {
                        TelegramLoginScreen(
                            tdAuthState = pendingAddAuthState!!,
                            uiState = pendingUiState,
                            onSelectCountry = authViewModel::selectPendingCountry,
                            onCountryCodeChange = authViewModel::updatePendingCountryCode,
                            onPhoneChange = authViewModel::updatePendingPhoneNumber,
                            onSubmitPhone = authViewModel::submitPendingPhoneNumber,
                            onEditPhoneNumber = authViewModel::editPendingPhoneNumber,
                            onOtpChange = authViewModel::updatePendingOtpCode,
                            onSubmitOtp = authViewModel::submitPendingOtpCode,
                            onResendCode = authViewModel::resendPendingCode,
                            onEmailChange = authViewModel::updatePendingEmailAddress,
                            onSubmitEmail = authViewModel::submitPendingEmailAddress,
                            onEmailCodeChange = authViewModel::updatePendingEmailCode,
                            onSubmitEmailCode = authViewModel::submitPendingEmailCode,
                            onPasswordChange = authViewModel::updatePendingPassword,
                            onSubmitPassword = authViewModel::submitPendingPassword,
                            onRetryInit = authViewModel::editPendingPhoneNumber,
                            onConsumeSnackbar = authViewModel::consumePendingSnackbar,
                            isAddAccountMode = true,
                            onCancelAddAccount = authViewModel::cancelAddAccount
                        )
                    }

                    authUiState.isAppLocked -> {
                        AppLockScreen(
                            biometricEnabled = biometricEnabled,
                            errorMessage = authUiState.appLockPinError,
                            onPinEntered = authViewModel::unlockWithPin,
                            onRequestBiometric = {
                                showBiometricPrompt(onSuccess = authViewModel::unlockWithBiometric)
                            }
                        )
                    }

                    else -> {
                        val homeViewModel: HomeViewModel = viewModel(factory = factory)
                        val filesViewModel: FilesViewModel = viewModel(factory = factory)
                        val watchViewModel: WatchViewModel = viewModel(factory = factory)
                        val extensionsViewModel: ExtensionsViewModel = viewModel(factory = factory)
                        val messagesViewModel: MessagesViewModel = viewModel(factory = factory)
                        val transfersViewModel: TransfersViewModel = viewModel(factory = factory)
                        val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

                        KDriveAppShell(
                            container = container,
                            homeViewModel = homeViewModel,
                            filesViewModel = filesViewModel,
                            watchViewModel = watchViewModel,
                            extensionsViewModel = extensionsViewModel,
                            messagesViewModel = messagesViewModel,
                            transfersViewModel = transfersViewModel,
                            settingsViewModel = settingsViewModel,
                            isGuest = tdAuthState !is TdAuthState.Ready,
                            onRequestLogin = {
                                container.sessionStore.setGuestMode(false)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (KDriveApplication.mainActivity === this) KDriveApplication.mainActivity = null
        runCatching {
            if (com.lagradost.cloudstream3.CommonActivity.activity === this) {
                com.lagradost.cloudstream3.CommonActivity.setActivityInstance(null)
            }
        }
        super.onDestroy()
    }

    private fun showBiometricPrompt(onSuccess: () -> Unit) {
        val manager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) return

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock KDrive")
            .setSubtitle("Verify your identity to access cloud files")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(promptInfo)
    }
}

class KDriveViewModelFactory(
    private val container: KDriveContainer
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) -> {
                AuthViewModel(
                    tdlibAuthManager = container.tdlibAuthManager,
                    sessionStore = container.sessionStore,
                    storageRepository = container.storageRepository
                ) as T
            }
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> {
                HomeViewModel(
                    tdLibManager = container.tdLibManager,
                    storageRepository = container.storageRepository,
                    transferScheduler = container.transferScheduler,
                    deviceStorageHelper = container.deviceStorageHelper
                ) as T
            }
            modelClass.isAssignableFrom(FilesViewModel::class.java) -> {
                FilesViewModel(
                    storageRepository = container.storageRepository,
                    transferScheduler = container.transferScheduler,
                    deviceStorageHelper = container.deviceStorageHelper,
                    sessionStore = container.sessionStore
                ) as T
            }
            modelClass.isAssignableFrom(TransfersViewModel::class.java) -> {
                TransfersViewModel(
                    storageRepository = container.storageRepository,
                    transferScheduler = container.transferScheduler,
                    deviceStorageHelper = container.deviceStorageHelper
                ) as T
            }
            modelClass.isAssignableFrom(MessagesViewModel::class.java) -> {
                MessagesViewModel(
                    messagesRepository = container.messagesRepository,
                    audioPlayerManager = container.audioPlayerManager,
                    sessionStore = container.sessionStore,
                    deviceStorageHelper = container.deviceStorageHelper
                ) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(
                    tdLibManager = container.tdLibManager,
                    sessionStore = container.sessionStore,
                    storageRepository = container.storageRepository,
                    messagesRepository = container.messagesRepository,
                    deviceStorageHelper = container.deviceStorageHelper,
                    transferScheduler = container.transferScheduler
                ) as T
            }
            modelClass.isAssignableFrom(WatchViewModel::class.java) -> {
                WatchViewModel(
                    pluginManager = container.cs3PluginManager,
                    catalogRepository = container.cs3CatalogRepository,
                    sessionStore = container.sessionStore,
                    transferScheduler = container.transferScheduler
                ) as T
            }
            modelClass.isAssignableFrom(ExtensionsViewModel::class.java) -> {
                ExtensionsViewModel(
                    pluginManager = container.cs3PluginManager,
                    sessionStore = container.sessionStore
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
