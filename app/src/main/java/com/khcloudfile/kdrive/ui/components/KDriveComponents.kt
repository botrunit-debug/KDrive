package com.khcloudfile.kdrive.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.ui.theme.AmberWarm
import com.khcloudfile.kdrive.ui.theme.CoralRed
import com.khcloudfile.kdrive.ui.theme.IndigoAccent
import com.khcloudfile.kdrive.ui.theme.OnlineGreen
import com.khcloudfile.kdrive.ui.theme.TelegramSkyBlue

@Composable
fun KDriveBrandBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    badgeColor: Color = Color.White,
    cloudColor: Color = Color(0xFF101114),
    planeColor: Color = TelegramSkyBlue
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(badgeColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.64f)) {
            val w = this.size.width
            val h = this.size.height

            // Rounded cloud silhouette
            val cloud = Path().apply {
                moveTo(w * 0.24f, h * 0.78f)
                lineTo(w * 0.78f, h * 0.78f)
                cubicTo(w * 0.92f, h * 0.78f, w * 0.96f, h * 0.64f, w * 0.90f, h * 0.54f)
                cubicTo(w * 0.87f, h * 0.46f, w * 0.78f, h * 0.43f, w * 0.72f, h * 0.44f)
                cubicTo(w * 0.70f, h * 0.27f, w * 0.56f, h * 0.16f, w * 0.42f, h * 0.19f)
                cubicTo(w * 0.28f, h * 0.22f, w * 0.20f, h * 0.34f, w * 0.21f, h * 0.46f)
                cubicTo(w * 0.11f, h * 0.48f, w * 0.05f, h * 0.58f, w * 0.08f, h * 0.68f)
                cubicTo(w * 0.10f, h * 0.75f, w * 0.17f, h * 0.78f, w * 0.24f, h * 0.78f)
                close()
            }
            drawPath(path = cloud, color = cloudColor, style = Fill)

            // Paper plane cutout inside cloud
            val plane = Path().apply {
                moveTo(w * 0.30f, h * 0.53f)
                lineTo(w * 0.68f, h * 0.38f)
                lineTo(w * 0.58f, h * 0.70f)
                lineTo(w * 0.47f, h * 0.58f)
                close()
            }
            drawPath(path = plane, color = planeColor, style = Fill)

            drawLine(
                color = cloudColor,
                start = Offset(w * 0.46f, h * 0.58f),
                end = Offset(w * 0.64f, h * 0.41f),
                strokeWidth = w * 0.045f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun TelegramPaperPlaneBadge(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    backgroundColor: Color = Color(0xFF101114),
    iconColor: Color = Color.White
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                moveTo(w * 0.06f, h * 0.48f)
                lineTo(w * 0.94f, h * 0.12f)
                lineTo(w * 0.74f, h * 0.88f)
                lineTo(w * 0.46f, h * 0.64f)
                lineTo(w * 0.34f, h * 0.76f)
                lineTo(w * 0.35f, h * 0.56f)
                close()
            }
            drawPath(path = path, color = iconColor, style = Fill)
        }
    }
}

fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGE -> Icons.Rounded.Image
    FileCategory.VIDEO -> Icons.Rounded.VideoFile
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.PDF -> Icons.Rounded.PictureAsPdf
    FileCategory.DOCUMENT -> Icons.Rounded.Description
    FileCategory.ARCHIVE -> Icons.Rounded.FolderZip
    FileCategory.APK -> Icons.Rounded.Android
    FileCategory.OTHER -> Icons.Rounded.InsertDriveFile
}

fun categoryTint(category: FileCategory): Color = when (category) {
    FileCategory.IMAGE -> OnlineGreen
    FileCategory.VIDEO -> IndigoAccent
    FileCategory.AUDIO -> AmberWarm
    FileCategory.PDF -> CoralRed
    FileCategory.DOCUMENT -> TelegramSkyBlue
    FileCategory.ARCHIVE -> Color(0xFFA855F7)
    FileCategory.APK -> Color(0xFF10B981)
    FileCategory.OTHER -> Color(0xFF94A3B8)
}

@Composable
fun FileCategoryGlyph(
    category: FileCategory,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val tint = categoryTint(category)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.15f))
            .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category.label,
            tint = tint,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor, baseColor),
                    start = Offset(offset - 300f, 0f),
                    end = Offset(offset, 300f)
                )
            )
    )
}
