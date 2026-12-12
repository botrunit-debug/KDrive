package com.khcloudfile.kdrive.ui.watch

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.data.stream.cs3.Cs3Category
import com.khcloudfile.kdrive.data.stream.cs3.Cs3HomeSection
import com.khcloudfile.kdrive.data.stream.cs3.Cs3MediaDetail
import com.khcloudfile.kdrive.data.stream.cs3.Cs3MediaItem
import com.khcloudfile.kdrive.ui.components.ShimmerBox
import com.khcloudfile.kdrive.ui.theme.Cs3BlueAccent
import com.khcloudfile.kdrive.ui.theme.Cs3GlassBlueDeep
import com.khcloudfile.kdrive.ui.theme.Cs3GlassBlueLight
import com.khcloudfile.kdrive.ui.theme.Cs3PitchBlack
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceDark
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceElevated
import com.khcloudfile.kdrive.ui.theme.Cs3TextPrimary
import com.khcloudfile.kdrive.ui.theme.Cs3TextSecondary
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun WatchScreen(
    uiState: WatchUiState,
    onSelectProvider: (String) -> Unit,
    onSelectCategory: (Cs3Category) -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onOpenItem: (Cs3MediaItem) -> Unit,
    onPlayHeroItem: (Cs3MediaItem) -> Unit,
    onCloseDetail: () -> Unit,
    onToggleWatchlist: (Cs3MediaItem) -> Unit,
    onPlayEpisode: (Cs3MediaDetail, Int) -> Unit,
    onDownloadEpisode: (Cs3MediaDetail, Int) -> Unit,
    onNavigateHome: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWatchlist: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showProviderModal by remember { mutableStateOf(false) }
    var expandedSection by remember { mutableStateOf<Cs3HomeSection?>(null) }

    BackHandler {
        when {
            showProviderModal -> showProviderModal = false
            expandedSection != null -> expandedSection = null
            uiState.activeDetail != null -> onCloseDetail()
            uiState.isSearchOpen -> onCloseSearch()
            else -> onNavigateHome()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Cs3PitchBlack)
    ) {
        if (uiState.isSearchOpen) {
            WatchGlobalSearchContent(
                query = uiState.searchQuery,
                isSearching = uiState.isSearching,
                results = uiState.searchResults,
                onBack = onCloseSearch,
                onQueryChange = onSearchQueryChange,
                onSubmitSearch = onSubmitSearch,
                onClear = { onSearchQueryChange("") },
                onOpenItem = onOpenItem
            )
        } else {
            // State 1 vs State 3: Empty pitch-black when Provider == None, or populated CS3 Home Feed
            if (!uiState.isNoneSelected) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    if (uiState.isLoadingFeed && uiState.sections.isEmpty() && uiState.heroItems.isEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(450.dp)
                                )
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    repeat(3) {
                                        ShimmerBox(
                                            modifier = Modifier
                                                .width(120.dp)
                                                .height(178.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }
                    } else if (uiState.feedError != null && uiState.sections.isEmpty() && uiState.heroItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 110.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Movie,
                                        contentDescription = null,
                                        tint = Cs3BlueAccent,
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = uiState.feedError,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Cs3TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = onRefresh,
                                            colors = ButtonDefaults.buttonColors(containerColor = Cs3BlueAccent)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Retry", color = Cs3TextPrimary)
                                        }
                                        OutlinedButton(onClick = { showProviderModal = true }) {
                                            Text("Switch Provider", color = Cs3TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (uiState.heroItems.isNotEmpty()) {
                            item(key = "hero_banner") {
                                Cs3HeroPager(
                                    items = uiState.heroItems,
                                    watchlistIds = uiState.watchlistIds,
                                    onToggleWatchlist = onToggleWatchlist,
                                    onPlayClick = onPlayHeroItem,
                                    onInfoClick = onOpenItem
                                )
                            }
                        }

                        items(uiState.sections, key = { it.id }) { section ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedSection = section }
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = section.title,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Cs3TextPrimary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Browse ${section.title}",
                                        tint = Cs3TextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(section.items, key = { "${section.id}_${it.id}" }) { media ->
                                        Cs3PosterCard(
                                            item = media,
                                            onClick = { onOpenItem(media) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Transparent Top Bar (Search Left + Blue Glass Profile Avatar Menu Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("watch_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search Watch",
                        tint = Cs3TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("watch_menu_button")
                    ) {
                        BlueGlassProfileAvatar(modifier = Modifier.size(32.dp))
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = Cs3SurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Home", color = Cs3TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, tint = Cs3TextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onNavigateHome()
                            },
                            modifier = Modifier.testTag("watch_menu_home")
                        )
                        DropdownMenuItem(
                            text = { Text("Library", color = Cs3TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Cs3TextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenLibrary()
                            },
                            modifier = Modifier.testTag("watch_menu_library")
                        )
                        DropdownMenuItem(
                            text = { Text("Watchlist", color = Cs3TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = Cs3TextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenWatchlist()
                            },
                            modifier = Modifier.testTag("watch_menu_watchlist")
                        )
                        DropdownMenuItem(
                            text = { Text("Extensions", color = Cs3TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Extension, contentDescription = null, tint = Cs3TextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenExtensions()
                            },
                            modifier = Modifier.testTag("watch_menu_extensions")
                        )
                        DropdownMenuItem(
                            text = { Text("Downloads", color = Cs3TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = Cs3TextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenDownloads()
                            },
                            modifier = Modifier.testTag("watch_menu_downloads")
                        )
                        DropdownMenuItem(
                            text = { Text("Settings", color = Cs3TextPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null, tint = Cs3TextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("watch_menu_settings")
                        )
                    }
                }
            }

            // Floating "Provider" Pill Button anchored Bottom Right (compact)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 14.dp, bottom = 14.dp)
                    .widthIn(max = 165.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .clickable { showProviderModal = true }
                    .testTag("watch_provider_selector"),
                shape = RoundedCornerShape(10.dp),
                color = Cs3SurfaceElevated,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = Cs3TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = uiState.floatingProviderLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Cs3TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // State 2: Provider Selection Modal (Full Screen AnimatedVisibility)
        WatchProviderSelectionModal(
            visible = showProviderModal,
            uiState = uiState,
            onDismiss = { showProviderModal = false },
            onSelectProvider = onSelectProvider,
            onSelectCategory = onSelectCategory,
            onOpenExtensions = onOpenExtensions
        )

        // Loading overlay while scraping CS3 links for ExoPlayer
        AnimatedVisibility(
            visible = uiState.isResolvingPlayback,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Cs3SurfaceElevated.copy(alpha = 0.96f),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Cs3BlueAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Extracting CS3 stream links...",
                        style = MaterialTheme.typography.titleSmall,
                        color = Cs3TextPrimary
                    )
                }
            }
        }
    }

    // Expanded Section Grid Sheet (on tapping section title / arrow)
    expandedSection?.let { section ->
        ModalBottomSheet(
            onDismissRequest = { expandedSection = null },
            containerColor = Cs3SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = section.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Cs3TextPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                ) {
                    items(section.items, key = { it.id }) { item ->
                        Cs3PosterCard(
                            item = item,
                            onClick = {
                                expandedSection = null
                                onOpenItem(item)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    // CS3 Detail & Episodes Bottom Sheet
    uiState.activeDetail?.let { detail ->
        ModalBottomSheet(
            onDismissRequest = onCloseDetail,
            containerColor = Cs3SurfaceDark
        ) {
            Cs3DetailSheetContent(
                detail = detail,
                isLoading = uiState.isLoadingDetail,
                isResolvingPlayback = uiState.isResolvingPlayback,
                onToggleWatchlist = { onToggleWatchlist(detail.item) },
                onPlayEpisode = { idx -> onPlayEpisode(detail, idx) },
                onDownloadEpisode = { idx -> onDownloadEpisode(detail, idx) }
            )
        }
    }
}

@Composable
private fun BlueGlassProfileAvatar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Cs3GlassBlueLight.copy(alpha = 0.95f),
                        Cs3BlueAccent,
                        Cs3GlassBlueDeep
                    ),
                    center = Offset(18f, 18f)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cs3HeroPager(
    items: List<Cs3MediaItem>,
    watchlistIds: Set<String>,
    onToggleWatchlist: (Cs3MediaItem) -> Unit,
    onPlayClick: (Cs3MediaItem) -> Unit,
    onInfoClick: (Cs3MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(items.size) {
        if (items.size > 1) {
            while (true) {
                delay(5500L)
                if (!pagerState.isScrollInProgress) {
                    val next = (pagerState.currentPage + 1) % items.size
                    pagerState.animateScrollToPage(next)
                }
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
            .testTag("watch_hero_pager")
    ) { page ->
        val item = items[page]
        val isSaved = item.id in watchlistIds

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Cs3SurfaceDark)
                .clickable { onInfoClick(item) }
        ) {
            if (item.backdropUrl.isNotBlank() || item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.backdropUrl.ifBlank { item.posterUrl },
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top vignette for floating Search/Avatar legibility + deep bottom fade into #000000
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.45f),
                            0.22f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.50f),
                            0.85f to Color.Black.copy(alpha = 0.90f),
                            1.0f to Cs3PitchBlack
                        )
                    )
            )

            // Centered Title & Action Row (+ Watchlist, Play, Info)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = item.title,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = Cs3TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 26.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // + Watchlist / Saved
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleWatchlist(item) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("watch_hero_watchlist_btn"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isSaved) "Saved" else "Add to Watchlist",
                            tint = Cs3TextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isSaved) "Saved" else "Watchlist",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Cs3TextPrimary
                        )
                    }

                    // Prominent White Play Button
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPlayClick(item) }
                            .testTag("watch_hero_play_btn"),
                        shape = RoundedCornerShape(10.dp),
                        color = Cs3TextPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Cs3PitchBlack,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Cs3PitchBlack
                            )
                        }
                    }

                    // Info Button
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onInfoClick(item) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("watch_hero_info_btn"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Info",
                            tint = Cs3TextPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Info",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Cs3TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Cs3PosterCard(
    item: Cs3MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(122.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(10.dp))
                .background(Cs3SurfaceDark)
        ) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Cs3SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Cs3TextSecondary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Top-left Quality Badge (e.g., CamHD, HD)
            val badge = item.qualityBadge.ifBlank { "HD" }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = badge,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Cs3TextPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Top-right Rating Badge (e.g., 8.1 ★)
            if (item.rating.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.rating,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Cs3TextPrimary
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Cs3TextPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = item.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Cs3TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 17.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun WatchGlobalSearchContent(
    query: String,
    isSearching: Boolean,
    results: List<Cs3MediaItem>,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onClear: () -> Unit,
    onOpenItem: (Cs3MediaItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Cs3PitchBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Cs3TextPrimary
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search", color = Cs3TextSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Cs3TextSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = onClear) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Cs3TextPrimary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Cs3SurfaceDark,
                    unfocusedContainerColor = Cs3SurfaceDark,
                    focusedBorderColor = Cs3BlueAccent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Cs3TextPrimary,
                    unfocusedTextColor = Cs3TextPrimary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("watch_search_input")
            )
        }

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Cs3BlueAccent)
                }
            }
            query.isBlank() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Search across all enabled CS3 providers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cs3TextSecondary
                    )
                }
            }
            results.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No results found for \"$query\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cs3TextSecondary
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { "${it.providerId}_${it.id}" }) { item ->
                        Cs3PosterCard(
                            item = item,
                            onClick = { onOpenItem(item) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Cs3DetailSheetContent(
    detail: Cs3MediaDetail,
    isLoading: Boolean,
    isResolvingPlayback: Boolean,
    onToggleWatchlist: () -> Unit,
    onPlayEpisode: (Int) -> Unit,
    onDownloadEpisode: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Cs3SurfaceElevated)
            ) {
                if (detail.item.posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = detail.item.posterUrl,
                        contentDescription = detail.item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = detail.item.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Cs3TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail.genres.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Cs3BlueAccent
                )
                Text(
                    text = detail.plot,
                    style = MaterialTheme.typography.bodySmall,
                    color = Cs3TextSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onPlayEpisode(0) },
                enabled = !isLoading && !isResolvingPlayback && detail.episodes.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Cs3TextPrimary,
                    contentColor = Cs3PitchBlack
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("watch_detail_play_btn")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isResolvingPlayback) "Resolving..." else "Play",
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = { onDownloadEpisode(0) },
                enabled = !isLoading && !isResolvingPlayback && detail.episodes.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("watch_detail_download_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Download to Transfers",
                    tint = Cs3TextPrimary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download", color = Cs3TextPrimary)
            }

            OutlinedButton(
                onClick = onToggleWatchlist,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("watch_detail_watchlist_btn")
            ) {
                Icon(
                    imageVector = if (detail.isInWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (detail.isInWatchlist) "Saved" else "Watchlist",
                    tint = Cs3TextPrimary
                )
            }
        }

        if (isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Cs3BlueAccent)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Loading episodes & CS3 mirrors...", color = Cs3TextSecondary)
            }
        } else if (detail.episodes.isNotEmpty()) {
            Text(
                text = "Episodes & Sources (${detail.episodes.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Cs3TextPrimary
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(detail.episodes, key = { _, ep -> ep.id }) { idx, episode ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isResolvingPlayback) { onPlayEpisode(idx) }
                            .testTag("watch_episode_${idx}"),
                        shape = RoundedCornerShape(12.dp),
                        color = Cs3SurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play ${episode.title}",
                                tint = Cs3TextPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = episode.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Cs3TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (episode.servers.isNotEmpty()) {
                                    Text(
                                        text = "${episode.servers.size} mirror(s) ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Cs3TextSecondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDownloadEpisode(idx) },
                                enabled = !isResolvingPlayback,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_episode_download_${idx}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Download ${episode.title}",
                                    tint = Cs3TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}
