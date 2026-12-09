package com.khcloudfile.kdrive.core

import kotlinx.serialization.Serializable

enum class ThemeMode {
    DARK, LIGHT, SYSTEM
}

enum class StorageBackendMode {
    SAVED_MESSAGES,
    CLOUD_FORUM
}

enum class AutoLockTimeout(val label: String, val millis: Long) {
    IMMEDIATE("Immediately", 0L),
    ONE_MIN("1 minute", 60_000L),
    FIVE_MIN("5 minutes", 5 * 60_000L),
    FIFTEEN_MIN("15 minutes", 15 * 60_000L),
    NEVER("Never", Long.MAX_VALUE)
}

enum class NetworkRule(val label: String) {
    WIFI_ONLY("Wi-Fi Only"),
    WIFI_AND_MOBILE("Wi-Fi & Mobile Data"),
    NEVER("Off / Manual")
}

enum class UploadPhotoQuality(val label: String, val jpegQuality: Int, val maxDimensionPx: Int) {
    ORIGINAL("Original", 100, Int.MAX_VALUE),
    HIGH("High (90%)", 90, 2560),
    MEDIUM("Medium (75%)", 75, 1600),
    COMPRESSED("Compressed (55%)", 55, 1080)
}

enum class UploadVideoResolution(val label: String, val maxHeightPx: Int) {
    ORIGINAL("Original", Int.MAX_VALUE),
    P1080("1080p Full HD", 1080),
    P720("720p HD", 720)
}

enum class AppSortOrder(val label: String) {
    DATE("Date"),
    NAME("Name"),
    SIZE("Size"),
    TYPE("Type")
}

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    BN("bn", "বাংলা (Bengali)"),
    HI("hi", "हिन्दी (Hindi)"),
    AR("ar", "العربية (Arabic)")
}

enum class FontSizeOption(val label: String, val scale: Float) {
    SMALL("Small", 0.90f),
    NORMAL("Normal", 1.00f),
    LARGE("Large", 1.15f)
}

@Serializable
data class TelegramAccountSlot(
    val slotId: String,
    val userId: Long = 0L,
    val displayName: String = "Telegram Account",
    val phoneNumber: String = "",
    val username: String? = null,
    val profilePhotoPath: String? = null
)
