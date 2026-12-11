package com.khcloudfile.kdrive.ui.extensions

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.ui.components.ShimmerBox
import com.khcloudfile.kdrive.ui.theme.Cs3BlueAccent
import com.khcloudfile.kdrive.ui.theme.Cs3PillSurface
import com.khcloudfile.kdrive.ui.theme.Cs3PitchBlack
import com.khcloudfile.kdrive.ui.theme.Cs3StatusBarDark
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceDark
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceElevated
import com.khcloudfile.kdrive.ui.theme.Cs3TextPrimary
import com.khcloudfile.kdrive.ui.theme.Cs3TextSecondary

@Composable
fun ExtensionsScreen(
    uiState: ExtensionsUiState,
    onInstallCs3Uri: (Uri) -> Unit,
    onAddRepoUrl: (String) -> Unit,
    onDownloadExtension: (String) -> Unit,
    onDownloadAllInRepo: (String) -> Unit,
    onToggleProvider: (String, Boolean) -> Unit,
    onUninstallProvider: (String) -> Unit,
    onRemoveRepo: (String) -> Unit,
    onToggleShowNsfw: (Boolean) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedRepoUrl by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedChip by remember { mutableStateOf("All") }
    var showAddRepoDialog by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }

    val selectedRepo = remember(uiState.repos, selectedRepoUrl) {
        selectedRepoUrl?.let { url -> uiState.repos.firstOrNull { it.repoUrl == url } }
    }

    val cs3FilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInstallCs3Uri(uri)
    }

    BackHandler(enabled = selectedRepo != null) {
        selectedRepoUrl = null
        searchQuery = ""
        selectedChip = "All"
    }

    val filteredRepos = remember(uiState.repos, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) uiState.repos
        else uiState.repos.filter {
            it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
    }

    val repoProviders = remember(uiState.providers, selectedRepo, searchQuery) {
        val repo = selectedRepo ?: return@remember emptyList()
        val q = searchQuery.trim()
        uiState.providers.filter { ext ->
            ext.repoUrl == repo.repoUrl &&
                (q.isBlank() || ext.name.contains(q, ignoreCase = true) || ext.description.contains(q, ignoreCase = true))
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(Cs3PitchBlack),
        containerColor = Cs3PitchBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Cs3ExtensionsStatusBottomBar(
                downloadedCount = uiState.downloadedEnabledCount,
                disabledCount = uiState.disabledCount,
                notDownloadedCount = uiState.notDownloadedCount,
                modifier = Modifier
                    .background(Cs3StatusBarDark)
                    .navigationBarsPadding()
                    .testTag("extensions_status_bottom_bar")
            )
        },
        floatingActionButton = {
            if (selectedRepo == null) {
                ExtendedFloatingActionButton(
                    onClick = { showAddRepoDialog = true },
                    containerColor = Cs3PillSurface,
                    contentColor = Cs3TextPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("extensions_add_repo_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add repository",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Cs3PitchBlack)
                .padding(innerPadding)
        ) {
            // CS3 Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedRepo != null) {
                            selectedRepoUrl = null
                            searchQuery = ""
                            selectedChip = "All"
                        } else {
                            onBack?.invoke()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("extensions_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Cs3TextPrimary
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = selectedRepo?.name ?: "Extensions",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = Cs3TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box {
                    IconButton(
                        onClick = { showTopMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("extensions_top_menu_btn")
                    ) {
                        Icon(
                            imageVector = if (selectedRepo == null) Icons.Rounded.MoreVert else Icons.Outlined.Extension,
                            contentDescription = if (selectedRepo == null) "Extensions menu" else "Plugin actions",
                            tint = Cs3TextPrimary
                        )
                    }

                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false },
                        containerColor = Cs3SurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Install .cs3 file", color = Cs3TextPrimary) },
                            onClick = {
                                showTopMenu = false
                                cs3FilePicker.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.testTag("extensions_install_cs3_btn")
                        )
                        if (selectedRepo != null) {
                            DropdownMenuItem(
                                text = { Text("Download all in repository", color = Cs3TextPrimary) },
                                onClick = {
                                    showTopMenu = false
                                    onDownloadAllInRepo(selectedRepo.repoUrl)
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Add repository", color = Cs3TextPrimary) },
                                onClick = {
                                    showTopMenu = false
                                    showAddRepoDialog = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Show NSFW Content", color = Cs3TextPrimary) },
                            trailingIcon = {
                                if (uiState.showNsfwContent) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Enabled", tint = Cs3BlueAccent)
                                }
                            },
                            onClick = {
                                showTopMenu = false
                                onToggleShowNsfw(!uiState.showNsfwContent)
                            },
                            modifier = Modifier.testTag("extensions_nsfw_toggle")
                        )
                    }
                }
            }

            // Pill Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search", color = Cs3TextSecondary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Cs3TextPrimary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Cs3TextPrimary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Cs3SurfaceDark,
                    unfocusedContainerColor = Cs3SurfaceDark,
                    focusedBorderColor = Cs3BlueAccent.copy(alpha = 0.7f),
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Cs3TextPrimary,
                    unfocusedTextColor = Cs3TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("extensions_search_input")
            )

            AnimatedVisibility(
                visible = uiState.isAddingRepo || uiState.isInstalling,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                RepoSyncLoadingBanner(
                    title = if (uiState.isAddingRepo) "Fetching repository & loading providers..." else "Enabling extensions..."
                )
            }

            if (selectedRepo == null) {
                // Screen 1: Repository List
                if (filteredRepos.isEmpty() && !uiState.isAddingRepo) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Extension,
                                contentDescription = null,
                                tint = Cs3TextSecondary,
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = if (searchQuery.isBlank()) {
                                    "No CloudStream repositories added yet.\nTap + Add repository or enter a shortcode like megarepo."
                                } else {
                                    "No repositories match \"$searchQuery\""
                                },
                                fontSize = 14.sp,
                                color = Cs3TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp)
                    ) {
                        if (uiState.isAddingRepo) {
                            items(3, key = { "repo_skeleton_$it" }) {
                                RepoSkeletonCard()
                            }
                        }
                        items(filteredRepos, key = { it.repoUrl }) { repo ->
                            Cs3RepositoryRow(
                                repo = repo,
                                downloadedCount = uiState.downloadedCountForRepo(repo.repoUrl),
                                totalCount = uiState.totalCountForRepo(repo.repoUrl),
                                onClick = {
                                    selectedRepoUrl = repo.repoUrl
                                    searchQuery = ""
                                    selectedChip = "All"
                                },
                                onDelete = { onRemoveRepo(repo.repoUrl) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            } else {
                // Screen 2: Extensions inside Selected Repository
                Cs3RepoExtensionsListView(
                    providers = repoProviders,
                    selectedChip = selectedChip,
                    downloadingIds = uiState.downloadingIds,
                    onSelectChip = { selectedChip = it },
                    onDownloadExtension = onDownloadExtension,
                    onDownloadAllInRepo = { onDownloadAllInRepo(selectedRepo.repoUrl) },
                    onToggleProvider = onToggleProvider,
                    onUninstallProvider = onUninstallProvider,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showAddRepoDialog) {
        var repoUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddRepoDialog = false },
            containerColor = Cs3SurfaceElevated,
            title = { Text("Add repository", color = Cs3TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a CloudStream 3 repository URL, shortcode (e.g. megarepo, phisherrepo, 864), cloudstreamrepo:// link, .m3u playlist, or RSS feed.",
                        fontSize = 13.sp,
                        color = Cs3TextSecondary
                    )
                    OutlinedTextField(
                        value = repoUrl,
                        onValueChange = { repoUrl = it },
                        placeholder = { Text("https://... or megarepo", color = Cs3TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Cs3SurfaceDark,
                            unfocusedContainerColor = Cs3SurfaceDark,
                            focusedTextColor = Cs3TextPrimary,
                            unfocusedTextColor = Cs3TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extensions_repo_url_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (repoUrl.isNotBlank()) {
                            onAddRepoUrl(repoUrl)
                            showAddRepoDialog = false
                        }
                    },
                    enabled = repoUrl.isNotBlank(),
                    modifier = Modifier.testTag("extensions_repo_confirm_btn")
                ) {
                    Text("Add", color = Cs3BlueAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddRepoDialog = false }) {
                    Text("Cancel", color = Cs3TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun RepoSyncLoadingBanner(title: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "repoSyncSpin")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "syncAngle"
    )
    Surface(
        color = Cs3SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("extensions_loading_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = Cs3BlueAccent,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(angle)
                )
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Cs3TextPrimary
                )
            }
            LinearProgressIndicator(
                color = Cs3BlueAccent,
                trackColor = Cs3SurfaceDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun RepoSkeletonCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShimmerBox(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape),
            cornerRadius = 14.dp
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(16.dp),
                cornerRadius = 6.dp
            )
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.32f)
                    .height(12.dp),
                cornerRadius = 5.dp
            )
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(12.dp),
                cornerRadius = 5.dp
            )
        }
    }
}
