package com.khcloudfile.kdrive.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khcloudfile.kdrive.KDriveApplication
import com.khcloudfile.kdrive.KDriveViewModelFactory
import com.khcloudfile.kdrive.ui.extensions.ExtensionsScreen
import com.khcloudfile.kdrive.ui.extensions.ExtensionsViewModel
import com.khcloudfile.kdrive.ui.theme.KDriveTheme

class ExtensionsActivity : FragmentActivity() {

    private val container by lazy { (application as KDriveApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val factory = KDriveViewModelFactory(container)

        setContent {
            val themeMode by container.sessionStore.themeMode.collectAsStateWithLifecycle()
            val amoledBlack by container.sessionStore.amoledBlack.collectAsStateWithLifecycle()
            val appLanguage by container.sessionStore.appLanguage.collectAsStateWithLifecycle()
            val fontSizeOption by container.sessionStore.fontSizeOption.collectAsStateWithLifecycle()

            val viewModel: ExtensionsViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(uiState.statusMessage) {
                uiState.statusMessage?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearStatusMessage()
                }
            }

            BackHandler {
                finish()
                ActivityTransitionHelper.applyCloseTransition(this)
            }

            KDriveTheme(
                themeMode = themeMode,
                amoledBlack = amoledBlack,
                appLanguage = appLanguage,
                fontSizeOption = fontSizeOption
            ) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    ExtensionsScreen(
                        uiState = uiState,
                        onInstallCs3Uri = viewModel::installCs3File,
                        onAddRepoUrl = viewModel::addRepositoryUrl,
                        onDownloadExtension = viewModel::downloadExtension,
                        onDownloadAllInRepo = viewModel::downloadAllInRepo,
                        onToggleProvider = viewModel::toggleProviderEnabled,
                        onUninstallProvider = viewModel::uninstallProvider,
                        onRemoveRepo = viewModel::removeRepository,
                        onToggleShowNsfw = viewModel::setShowNsfwContent,
                        onBack = {
                            finish()
                            ActivityTransitionHelper.applyCloseTransition(this)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }

    companion object {
        fun launch(context: Context) {
            ActivityTransitionHelper.startWithSlideTransition(
                context,
                Intent(context, ExtensionsActivity::class.java)
            )
        }
    }
}
