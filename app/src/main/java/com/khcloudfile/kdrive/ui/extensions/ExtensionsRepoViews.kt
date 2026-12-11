package com.khcloudfile.kdrive.ui.extensions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.data.local.db.Cs3RepoEntity
import com.khcloudfile.kdrive.data.stream.cs3.Cs3Category
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginManager
import com.khcloudfile.kdrive.data.stream.cs3.Cs3ProviderDescriptor
import com.khcloudfile.kdrive.ui.theme.Cs3BlueAccent
import com.khcloudfile.kdrive.ui.theme.Cs3GreyMuted
import com.khcloudfile.kdrive.ui.theme.Cs3PillSurface
import com.khcloudfile.kdrive.ui.theme.Cs3PitchBlack
import com.khcloudfile.kdrive.ui.theme.Cs3StatusBarDark
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceDark
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceElevated
import com.khcloudfile.kdrive.ui.theme.Cs3TextPrimary
import com.khcloudfile.kdrive.ui.theme.Cs3TextSecondary

val GitHubMarkIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GitHubMark",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.White),
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.58f, 2f, 12.26f)
            curveTo(2f, 16.8f, 4.87f, 20.64f, 8.84f, 22f)
            curveTo(9.34f, 22.09f, 9.52f, 21.78f, 9.52f, 21.51f)
            curveTo(9.52f, 21.27f, 9.51f, 20.62f, 9.51f, 19.77f)
            curveTo(6.73f, 20.39f, 6.14f, 18.4f, 6.14f, 18.4f)
            curveTo(5.68f, 17.22f, 5.03f, 16.91f, 5.03f, 16.91f)
            curveTo(4.12f, 16.28f, 5.1f, 16.29f, 5.1f, 16.29f)
            curveTo(6.1f, 16.36f, 6.63f, 17.34f, 6.63f, 17.34f)
            curveTo(7.52f, 18.9f, 8.97f, 18.45f, 9.54f, 18.19f)
            curveTo(9.63f, 17.53f, 9.89f, 17.08f, 10.17f, 16.82f)
            curveTo(7.95f, 16.57f, 5.62f, 15.69f, 5.62f, 11.77f)
            curveTo(5.62f, 10.65f, 6.01f, 9.74f, 6.65f, 9.02f)
            curveTo(6.55f, 8.76f, 6.2f, 7.72f, 6.75f, 6.31f)
            curveTo(6.75f, 6.31f, 7.59f, 6.04f, 9.5f, 7.36f)
            curveTo(10.3f, 7.13f, 11.15f, 7.02f, 12f, 7.02f)
            curveTo(12.85f, 7.02f, 13.7f, 7.13f, 14.5f, 7.36f)
            curveTo(16.41f, 6.04f, 17.25f, 6.31f, 17.25f, 6.31f)
            curveTo(17.8f, 7.72f, 17.45f, 8.76f, 17.35f, 9.02f)
            curveTo(17.99f, 9.74f, 18.38f, 10.65f, 18.38f, 11.77f)
            curveTo(18.38f, 15.7f, 16.04f, 16.56f, 13.81f, 16.81f)
            curveTo(14.17f, 17.13f, 14.49f, 17.76f, 14.49f, 18.73f)
            curveTo(14.49f, 20.11f, 14.48f, 21.17f, 14.48f, 21.51f)
            curveTo(14.48f, 21.78f, 14.66f, 22.1f, 15.17f, 22f)
            curveTo(19.14f, 20.64f, 22f, 16.8f, 22f, 12.26f)
            curveTo(22f, 6.58f, 17.52f, 2f, 12f, 2f)
            close()
        }
    }.build()
}

@Composable
fun Cs3ExtensionsStatusBottomBar(
    downloadedCount: Int,
    disabledCount: Int,
    notDownloadedCount: Int,
    modifier: Modifier = Modifier
) {
    val total = (downloadedCount + disabledCount + notDownloadedCount).coerceAtLeast(1)

    Surface(
        color = Cs3StatusBarDark,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Extensions",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Cs3TextPrimary
            )

            // Segmented horizontal bar (Downloaded=White, Disabled=Blue, Not downloaded=Grey)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Cs3GreyMuted)
            ) {
                if (downloadedCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(downloadedCount.toFloat() / total.toFloat())
                            .height(8.dp)
                            .background(Cs3TextPrimary)
                    )
                }
                if (disabledCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(disabledCount.toFloat() / total.toFloat())
                            .height(8.dp)
                            .background(Cs3BlueAccent)
                    )
                }
                if (notDownloadedCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(notDownloadedCount.toFloat() / total.toFloat())
                            .height(8.dp)
                            .background(Cs3GreyMuted)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusLegendItem(color = Cs3TextPrimary, label = "Downloaded: $downloadedCount")
                StatusLegendItem(color = Cs3BlueAccent, label = "Disabled: $disabledCount")
                StatusLegendItem(color = Cs3GreyMuted, label = "Not downloaded: $notDownloadedCount")
            }
        }
    }
}

@Composable
private fun StatusLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Cs3TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun Cs3RepositoryRow(
    repo: Cs3RepoEntity,
    downloadedCount: Int,
    totalCount: Int,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("repo_row_${repo.name.lowercase().replace(" ", "_")}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = GitHubMarkIcon,
            contentDescription = null,
            tint = Cs3TextPrimary,
            modifier = Modifier.size(28.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = repo.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                color = Cs3TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Downloaded: $downloadedCount/$totalCount",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Cs3TextPrimary
            )
            if (repo.description.isNotBlank()) {
                Text(
                    text = repo.description,
                    fontSize = 13.sp,
                    color = Cs3TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )
            }
        }

        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_repo_${repo.repoUrl.hashCode()}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete repository",
                    tint = Cs3TextPrimary
                )
            }
        }
    }
}

@Composable
fun Cs3RepoExtensionsListView(
    providers: List<Cs3ProviderDescriptor>,
    selectedChip: String,
    downloadingIds: Set<String> = emptySet(),
    onSelectChip: (String) -> Unit,
    onDownloadExtension: (String) -> Unit,
    onDownloadAllInRepo: (() -> Unit)? = null,
    onToggleProvider: (String, Boolean) -> Unit,
    onUninstallProvider: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val chips = remember {
        listOf("All", "Movies", "TV Series", "Anime", "Asian Dramas", "Livestreams", "Audio", "Others")
    }

    val filteredProviders = remember(providers, selectedChip) {
        when (selectedChip) {
            "All" -> providers
            "Others" -> providers.filter { ext ->
                ext.categories.any {
                    it != Cs3Category.MOVIES && it != Cs3Category.TV_SERIES && it != Cs3Category.ANIME
                }
            }.ifEmpty { providers }
            "Audio" -> providers.filter { ext ->
                ext.categories.any {
                    it == Cs3Category.AUDIO || it == Cs3Category.MUSIC || it == Cs3Category.AUDIOBOOK || it == Cs3Category.PODCAST
                }
            }
            else -> providers.filter { ext ->
                ext.categories.any { it.label.equals(selectedChip, ignoreCase = true) }
            }
        }
    }

    val hasUndownloaded = remember(providers) { providers.any { !it.isDownloaded } }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("extensions_filter_chips")
        ) {
            if (hasUndownloaded && onDownloadAllInRepo != null) {
                item(key = "download_all_action") {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDownloadAllInRepo)
                            .testTag("ext_download_all_chip"),
                        shape = RoundedCornerShape(8.dp),
                        color = Cs3BlueAccent
                    ) {
                        Text(
                            text = "Download all",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Cs3TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            items(chips, key = { it }) { chip ->
                val active = selectedChip == chip
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectChip(chip) }
                        .testTag("ext_chip_${chip.lowercase().replace(" ", "_")}"),
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) Cs3TextPrimary else Cs3PillSurface
                ) {
                    Text(
                        text = chip,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) Cs3PitchBlack else Cs3TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (filteredProviders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No extensions match this filter",
                    fontSize = 14.sp,
                    color = Cs3TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
            ) {
                items(filteredProviders, key = { it.id }) { ext ->
                    Cs3ExtensionItemRow(
                        ext = ext,
                        isDownloading = ext.id in downloadingIds,
                        onDownload = { onDownloadExtension(ext.id) },
                        onToggle = { enabled -> onToggleProvider(ext.id, enabled) },
                        onUninstall = { onUninstallProvider(ext.id) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun Cs3ExtensionItemRow(
    ext: Cs3ProviderDescriptor,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUninstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isDownloading) {
                if (!ext.isDownloaded) onDownload() else showMenu = true
            }
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
            .testTag("extension_item_${ext.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Extension,
            contentDescription = null,
            tint = Cs3TextPrimary,
            modifier = Modifier.size(26.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = ext.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                color = Cs3TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${ext.flagEmoji} ${ext.languageDisplayName}   v${ext.version}   ${ext.formattedSize}",
                fontSize = 13.sp,
                color = Cs3TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (ext.description.isNotBlank()) {
                Text(
                    text = ext.description,
                    fontSize = 13.sp,
                    color = Cs3TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Box(
            modifier = Modifier.minimumInteractiveComponentSize(),
            contentAlignment = Alignment.Center
        ) {
            if (isDownloading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = Cs3BlueAccent
                )
            } else if (!ext.isDownloaded) {
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("download_ext_${ext.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowCircleDown,
                        contentDescription = "Download ${ext.name}",
                        tint = Cs3TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("manage_ext_${ext.id}")
                ) {
                    Icon(
                        imageVector = if (ext.isEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.PauseCircleOutline,
                        contentDescription = "Manage ${ext.name}",
                        tint = if (ext.isEnabled) Cs3TextPrimary else Cs3BlueAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = Cs3SurfaceElevated
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (ext.isEnabled) "Disable" else "Enable",
                                color = Cs3TextPrimary
                            )
                        },
                        onClick = {
                            showMenu = false
                            onToggle(!ext.isEnabled)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Uninstall", color = Cs3TextSecondary) },
                        onClick = {
                            showMenu = false
                            onUninstall()
                        }
                    )
                }
            }
        }
    }
}
