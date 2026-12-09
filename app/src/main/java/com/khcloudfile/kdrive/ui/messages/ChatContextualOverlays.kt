package com.khcloudfile.kdrive.ui.messages

import android.view.ContextThemeWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.emoji2.emojipicker.EmojiPickerView

val DefaultQuickReactionEmojis = listOf("👍", "❤️", "🔥", "😍", "⚡", "💔", "😢")

@Composable
fun ChatContextualTopBar(
    selectedCount: Int,
    canEdit: Boolean,
    canCopy: Boolean,
    canPin: Boolean,
    canDelete: Boolean,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onPin: () -> Unit,
    onForward: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deleteInteraction = remember { MutableInteractionSource() }
    val isDeletePressed by deleteInteraction.collectIsPressedAsState()

    Surface(
        color = Color(0xFF121922),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1F2A36),
                modifier = Modifier
                    .size(40.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .testTag("contextual_close_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1F2A36),
                modifier = Modifier.height(40.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "$selectedCount Selected",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        ),
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF1F2A36),
                modifier = Modifier.height(42.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (canEdit) {
                        ContextualTopIconButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Edit message",
                            testTag = "contextual_edit_btn",
                            onClick = onEdit
                        )
                    }
                    if (canCopy) {
                        ContextualTopIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy message",
                            testTag = "contextual_copy_btn",
                            onClick = onCopy
                        )
                    }
                    if (canPin) {
                        ContextualTopIconButton(
                            icon = Icons.Rounded.PushPin,
                            contentDescription = "Pin message",
                            testTag = "contextual_pin_btn",
                            onClick = onPin
                        )
                    }
                    ContextualTopIconButton(
                        icon = Icons.AutoMirrored.Rounded.Forward,
                        contentDescription = "Forward message",
                        testTag = "contextual_forward_btn",
                        onClick = onForward
                    )
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            interactionSource = deleteInteraction,
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("contextual_delete_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = if (isDeletePressed) Color(0xFFEF5350) else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextualTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun FloatingReactionBarPopup(
    anchorBounds: IntRect,
    chosenEmojis: Set<String>,
    onEmojiSelected: (String) -> Unit,
    onOpenEmojiPicker: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val horizontalMarginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 8.dp.roundToPx() }
    val minTopPx = with(density) { 74.dp.roundToPx() }
    val minBottomMarginPx = with(density) { 88.dp.roundToPx() }

    val positionProvider = remember(anchorBounds, horizontalMarginPx, gapPx, minTopPx, minBottomMarginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBoundsIgnored: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val desiredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                val clampedX = desiredX.coerceIn(
                    horizontalMarginPx,
                    (windowSize.width - popupContentSize.width - horizontalMarginPx).coerceAtLeast(horizontalMarginPx)
                )
                val aboveY = anchorBounds.top - popupContentSize.height - gapPx
                val belowY = anchorBounds.bottom + gapPx
                val maxBottomY = (windowSize.height - popupContentSize.height - minBottomMarginPx)
                    .coerceAtLeast(minTopPx)
                val finalY = when {
                    aboveY >= minTopPx -> aboveY
                    belowY <= maxBottomY -> belowY
                    else -> minTopPx
                }
                return IntOffset(clampedX, finalY)
            }
        }
    }

    val visibleState = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) {
        visibleState.targetState = true
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            clippingEnabled = true
        )
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = scaleIn(
                initialScale = 0.78f,
                transformOrigin = TransformOrigin(0.5f, 1f),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeIn(animationSpec = tween(160)),
            exit = scaleOut(
                targetScale = 0.82f,
                animationSpec = tween(120)
            ) + fadeOut(animationSpec = tween(120))
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF1F2833),
                shadowElevation = 12.dp,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .testTag("floating_reaction_bar")
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DefaultQuickReactionEmojis.forEach { emoji ->
                        val isChosen = emoji in chosenEmojis
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isChosen) Color(0xFF3390EC).copy(alpha = 0.28f) else Color.Transparent
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onEmojiSelected(emoji)
                                }
                                .testTag("quick_reaction_$emoji"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 23.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onOpenEmojiPicker)
                            .testTag("quick_reaction_more_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Choose custom emoji",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatContextualBottomBar(
    canReply: Boolean,
    canDelete: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onForward: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF1F2833),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(26.dp))
                .testTag("contextual_bottom_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ContextualBottomActionItem(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = "Reply",
                    enabled = canReply,
                    testTag = "contextual_bottom_reply_btn",
                    onClick = onReply,
                    modifier = Modifier.weight(1f)
                )
                ContextualBottomActionItem(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    enabled = canDelete,
                    tint = Color(0xFFF3F4F6),
                    testTag = "contextual_bottom_delete_btn",
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                )
                ContextualBottomActionItem(
                    icon = Icons.AutoMirrored.Rounded.Forward,
                    contentDescription = "Forward",
                    enabled = true,
                    testTag = "contextual_bottom_forward_btn",
                    onClick = onForward,
                    modifier = Modifier.weight(1f)
                )
                ContextualBottomActionItem(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share",
                    enabled = true,
                    testTag = "contextual_bottom_share_btn",
                    onClick = onShare,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ContextualBottomActionItem(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    tint: Color = Color.White,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF283340).copy(alpha = if (enabled) 0.9f else 0.4f),
        modifier = modifier
            .height(44.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.35f),
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

private data class SearchableEmojiEntry(val emoji: String, val keywords: String)

private val SearchableEmojiCatalog = listOf(
    SearchableEmojiEntry("👍", "thumbs up like yes ok good"),
    SearchableEmojiEntry("👎", "thumbs down dislike no bad"),
    SearchableEmojiEntry("❤️", "red heart love"),
    SearchableEmojiEntry("🔥", "fire hot lit flame"),
    SearchableEmojiEntry("😍", "heart eyes love crush"),
    SearchableEmojiEntry("🥰", "smiling hearts adore love"),
    SearchableEmojiEntry("⚡", "zap lightning fast electric energy"),
    SearchableEmojiEntry("💔", "broken heart sad"),
    SearchableEmojiEntry("😢", "cry sad tear"),
    SearchableEmojiEntry("😭", "sob crying loud sad"),
    SearchableEmojiEntry("😂", "joy laugh funny lol"),
    SearchableEmojiEntry("🤣", "rofl laugh funny"),
    SearchableEmojiEntry("😊", "smile blush happy"),
    SearchableEmojiEntry("😎", "cool sunglasses"),
    SearchableEmojiEntry("🤩", "star struck wow"),
    SearchableEmojiEntry("🥳", "party celebrate birthday"),
    SearchableEmojiEntry("🤯", "mind blown shock"),
    SearchableEmojiEntry("😱", "scream shock omg"),
    SearchableEmojiEntry("🤔", "thinking hmm"),
    SearchableEmojiEntry("🙏", "pray please thanks namaste"),
    SearchableEmojiEntry("👏", "clap applause bravo"),
    SearchableEmojiEntry("🎉", "party popper congrats celebrate"),
    SearchableEmojiEntry("✨", "sparkles magic stars"),
    SearchableEmojiEntry("💯", "100 perfect hundred"),
    SearchableEmojiEntry("👀", "eyes look watch"),
    SearchableEmojiEntry("💀", "skull dead"),
    SearchableEmojiEntry("🤝", "handshake deal agree"),
    SearchableEmojiEntry("💪", "muscle strong flex"),
    SearchableEmojiEntry("😡", "angry mad"),
    SearchableEmojiEntry("🤮", "vomit sick disgust"),
    SearchableEmojiEntry("💩", "poop"),
    SearchableEmojiEntry("🤡", "clown"),
    SearchableEmojiEntry("👾", "alien game bot"),
    SearchableEmojiEntry("🤖", "robot bot"),
    SearchableEmojiEntry("🎵", "music note song"),
    SearchableEmojiEntry("🎧", "headphones audio music"),
    SearchableEmojiEntry("🎬", "movie film clapper"),
    SearchableEmojiEntry("💎", "gem diamond"),
    SearchableEmojiEntry("🚀", "rocket launch fast"),
    SearchableEmojiEntry("🏆", "trophy win winner"),
    SearchableEmojiEntry("⭐", "star favorite"),
    SearchableEmojiEntry("✅", "check done yes"),
    SearchableEmojiEntry("❌", "cross cancel no")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactionEmojiPickerSheet(
    onEmojiSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val matchingEmojis = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else SearchableEmojiCatalog.filter { it.keywords.contains(q) || it.emoji == q }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E24),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF565B66))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = "Choose Reaction",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Search bar inside picker
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF2B2D36),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search emojis",
                        tint = Color(0xFF8E95A2),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search emoji (e.g. heart, fire, laugh)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF8E95A2)
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            cursorBrush = SolidColor(Color(0xFF3390EC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("emoji_picker_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = Color(0xFF8E95A2),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (searchQuery.isNotBlank()) {
                if (matchingEmojis.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching emojis for \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF8E95A2)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        matchingEmojis.forEach { entry ->
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF2B2D36),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onEmojiSelected(entry.emoji) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = entry.emoji, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        val darkCtx = ContextThemeWrapper(
                            ctx,
                            android.R.style.Theme_DeviceDefault_NoActionBar
                        )
                        EmojiPickerView(darkCtx).apply {
                            emojiGridColumns = 8
                            setOnEmojiPickedListener { item ->
                                onEmojiSelected(item.emoji)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .testTag("android_emoji_picker_view")
                )
            }
        }
    }
}
