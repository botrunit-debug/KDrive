package com.khcloudfile.kdrive.ui.watch

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.data.stream.cs3.Cs3Category
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginManager
import com.khcloudfile.kdrive.data.stream.cs3.Cs3ProviderDescriptor
import com.khcloudfile.kdrive.ui.theme.Cs3BlueAccent
import com.khcloudfile.kdrive.ui.theme.Cs3ModalBlack
import com.khcloudfile.kdrive.ui.theme.Cs3PillSurface
import com.khcloudfile.kdrive.ui.theme.Cs3PitchBlack
import com.khcloudfile.kdrive.ui.theme.Cs3SurfaceDark
import com.khcloudfile.kdrive.ui.theme.Cs3TextPrimary
import com.khcloudfile.kdrive.ui.theme.Cs3TextSecondary

@Composable
fun WatchProviderSelectionModal(
    visible: Boolean,
    uiState: WatchUiState,
    onDismiss: () -> Unit,
    onSelectProvider: (String) -> Unit,
    onSelectCategory: (Cs3Category) -> Unit,
    onOpenExtensions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedCategories = remember(uiState.showNsfw) {
        val base = listOf(
            Cs3Category.MOVIES,
            Cs3Category.TV_SERIES,
            Cs3Category.ANIME,
            Cs3Category.ASIAN_DRAMAS,
            Cs3Category.LIVESTREAMS,
            Cs3Category.MUSIC,
            Cs3Category.AUDIO,
            Cs3Category.CARTOON,
            Cs3Category.TORRENT,
            Cs3Category.DOCUMENTARY,
            Cs3Category.VIDEO,
            Cs3Category.AUDIOBOOK,
            Cs3Category.PODCAST
        )
        val withNsfw = if (uiState.showNsfw) base + Cs3Category.NSFW else base
        withNsfw + Cs3Category.ALL
    }

    var filterCategory by remember(uiState.selectedCategory, visible) {
        mutableStateOf(uiState.selectedCategory)
    }

    val filteredProviders = remember(uiState.availableProviders, filterCategory) {
        if (filterCategory == Cs3Category.ALL) {
            uiState.availableProviders
        } else {
            val matching = uiState.availableProviders.filter { filterCategory in it.categories }
            matching.ifEmpty { uiState.availableProviders }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(240)) { it / 3 } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(200)) { it / 3 } + fadeOut(tween(150)),
        modifier = modifier.fillMaxSize()
    ) {
        BackHandler(enabled = visible) { onDismiss() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Cs3PitchBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("watch_provider_modal")
        ) {
            // Provider List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp)
            ) {
                // Top Option: None
                item(key = "provider_none") {
                    val selected = uiState.isNoneSelected
                    ProviderModalRow(
                        label = "None",
                        selected = selected,
                        textColor = Cs3TextPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        onClick = {
                            onSelectProvider(Cs3PluginManager.PROVIDER_NONE_ID)
                            onDismiss()
                        },
                        testTag = "provider_option_none"
                    )
                }

                // Second Option: Random
                item(key = "provider_random") {
                    val selected = uiState.isRandomSelected
                    ProviderModalRow(
                        label = "Random",
                        selected = selected,
                        textColor = if (selected) Cs3TextPrimary else Cs3TextSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        onClick = {
                            onSelectProvider(Cs3PluginManager.PROVIDER_RANDOM_ID)
                            onDismiss()
                        },
                        testTag = "provider_option_random"
                    )
                }

                // Installed & Enabled Providers
                items(filteredProviders, key = { it.id }) { provider ->
                    val isSelected = !uiState.isNoneSelected &&
                        !uiState.isRandomSelected &&
                        uiState.activeProvider?.id == provider.id
                    ProviderDescriptorRow(
                        provider = provider,
                        selected = isSelected,
                        onClick = {
                            if (filterCategory != Cs3Category.ALL) {
                                onSelectCategory(filterCategory)
                            }
                            onSelectProvider(provider.id)
                            onDismiss()
                        },
                        onSettingsClick = {
                            onDismiss()
                            onOpenExtensions()
                        }
                    )
                }

                if (filteredProviders.isEmpty()) {
                    item(key = "provider_empty_hint") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No extensions enabled yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = Cs3TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = {
                                onDismiss()
                                onOpenExtensions()
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = Cs3BlueAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Extensions", color = Cs3BlueAccent)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Cs3SurfaceDark, thickness = 1.dp)

            // Fixed Bottom Category Bar
            Surface(
                color = Cs3ModalBlack,
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .testTag("watch_modal_category_bar"),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(orderedCategories, key = { it.name }) { category ->
                        val active = filterCategory == category
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    filterCategory = category
                                    onSelectCategory(category)
                                }
                                .testTag("watch_modal_cat_${category.name.lowercase()}"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) Cs3BlueAccent else Cs3PillSurface
                        ) {
                            Text(
                                text = category.label,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = Cs3TextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderModalRow(
    label: String,
    selected: Boolean,
    textColor: androidx.compose.ui.graphics.Color,
    fontWeight: FontWeight,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(34.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = Cs3TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = fontWeight,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProviderDescriptorRow(
    provider: Cs3ProviderDescriptor,
    selected: Boolean,
    onClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
            .testTag("provider_option_${provider.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(34.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = Cs3TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = provider.flagEmoji,
            fontSize = 17.sp,
            modifier = Modifier.padding(end = 10.dp)
        )

        Text(
            text = provider.name,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Cs3TextPrimary else Cs3TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("provider_settings_${provider.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Configure ${provider.name}",
                tint = Cs3TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
