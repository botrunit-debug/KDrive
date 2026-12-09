package com.khcloudfile.kdrive.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.core.AppLanguage
import com.khcloudfile.kdrive.core.FontSizeOption
import com.khcloudfile.kdrive.core.LocalKDriveStrings
import com.khcloudfile.kdrive.core.ThemeMode
import com.khcloudfile.kdrive.core.stringsForLanguage

@Immutable
data class KDriveExtendedColors(
    val heroCardBackground: Color,
    val heroCardOnBackground: Color,
    val heroCardSecondary: Color,
    val heroCardButtonBg: Color,
    val telegramAccent: Color,
    val onlineGreen: Color,
    val folderEmpty: Color,
    val chipImages: Color,
    val chipVideos: Color,
    val chipAudio: Color,
    val navPillBackground: Color,
    val navPillContent: Color,
    val turboDeepNavy: Color = TurboDeepNavy,
    val turboCardNavy: Color = TurboCardNavy,
    val violetBubbleStart: Color = VioletBubbleStart,
    val violetBubbleEnd: Color = VioletBubbleEnd
)

val LocalKDriveColors = staticCompositionLocalOf {
    KDriveExtendedColors(
        heroCardBackground = DarkHeroBackground,
        heroCardOnBackground = DarkHeroOnBackground,
        heroCardSecondary = DarkHeroSecondary,
        heroCardButtonBg = DarkHeroButtonBg,
        telegramAccent = TelegramSkyBlue,
        onlineGreen = OnlineGreen,
        folderEmpty = FolderMutedSlate,
        chipImages = OnlineGreen,
        chipVideos = IndigoAccent,
        chipAudio = AmberWarm,
        navPillBackground = Color.White,
        navPillContent = DarkBackground,
        turboDeepNavy = TurboDeepNavy,
        turboCardNavy = TurboCardNavy,
        violetBubbleStart = VioletBubbleStart,
        violetBubbleEnd = VioletBubbleEnd
    )
}

private val KDriveDarkColorScheme = darkColorScheme(
    primary = TelegramSkyBlue,
    onPrimary = Color(0xFF061320),
    primaryContainer = DarkSurfaceVariant,
    onPrimaryContainer = DarkTextPrimary,
    secondary = IndigoAccent,
    onSecondary = Color.White,
    tertiary = OnlineGreen,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1F1F25),
    error = CoralRed,
    onError = Color.White
)

private val KDriveAmoledColorScheme = darkColorScheme(
    primary = TelegramSkyBlue,
    onPrimary = Color(0xFF061320),
    primaryContainer = Color(0xFF141418),
    onPrimaryContainer = DarkTextPrimary,
    secondary = IndigoAccent,
    onSecondary = Color.White,
    tertiary = OnlineGreen,
    background = Color.Black,
    onBackground = DarkTextPrimary,
    surface = Color(0xFF070709),
    onSurface = DarkTextPrimary,
    surfaceVariant = Color(0xFF121216),
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF202027),
    outlineVariant = Color(0xFF15151A),
    error = CoralRed,
    onError = Color.White
)

private val KDriveLightColorScheme = lightColorScheme(
    primary = TelegramDeepBlue,
    onPrimary = Color.White,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = LightTextPrimary,
    secondary = IndigoAccent,
    onSecondary = Color.White,
    tertiary = OnlineGreen,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFEAECEF),
    error = CoralRed,
    onError = Color.White
)

private val KDriveShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KDriveTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    amoledBlack: Boolean = false,
    appLanguage: AppLanguage = AppLanguage.EN,
    fontSizeOption: FontSizeOption = FontSizeOption.NORMAL,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        isDark && amoledBlack -> KDriveAmoledColorScheme
        isDark -> KDriveDarkColorScheme
        else -> KDriveLightColorScheme
    }

    val extendedColors = if (isDark) {
        KDriveExtendedColors(
            heroCardBackground = DarkHeroBackground,
            heroCardOnBackground = DarkHeroOnBackground,
            heroCardSecondary = DarkHeroSecondary,
            heroCardButtonBg = DarkHeroButtonBg,
            telegramAccent = TelegramSkyBlue,
            onlineGreen = OnlineGreen,
            folderEmpty = FolderMutedSlate,
            chipImages = OnlineGreen,
            chipVideos = IndigoAccent,
            chipAudio = AmberWarm,
            navPillBackground = Color.White,
            navPillContent = if (amoledBlack) Color.Black else DarkBackground
        )
    } else {
        KDriveExtendedColors(
            heroCardBackground = LightHeroBackground,
            heroCardOnBackground = LightHeroOnBackground,
            heroCardSecondary = LightHeroSecondary,
            heroCardButtonBg = LightHeroButtonBg,
            telegramAccent = TelegramDeepBlue,
            onlineGreen = OnlineGreen,
            folderEmpty = FolderMutedSlate,
            chipImages = OnlineGreen,
            chipVideos = IndigoAccent,
            chipAudio = AmberWarm,
            navPillBackground = LightTextPrimary,
            navPillContent = Color.White
        )
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * fontSizeOption.scale
    )

    CompositionLocalProvider(
        LocalKDriveColors provides extendedColors,
        LocalKDriveStrings provides stringsForLanguage(appLanguage),
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KDriveTypography,
            shapes = KDriveShapes,
            content = content
        )
    }
}
