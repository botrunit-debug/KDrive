package com.khcloudfile.kdrive.core

import com.khcloudfile.kdrive.BuildConfig

object TelegramConfig {
    val apiId: Int
        get() = BuildConfig.TELEGRAM_API_ID.trim().toIntOrNull() ?: 0

    val apiHash: String
        get() = BuildConfig.TELEGRAM_API_HASH.trim()

    val isConfigured: Boolean
        get() = apiId > 0 && apiHash.isNotBlank() && apiHash != "YOUR_TELEGRAM_API_HASH"

    const val MAX_SINGLE_FILE_BYTES: Long = 2L * 1024L * 1024L * 1024L // 2 GB Telegram standard limit
    const val SPLIT_CHUNK_BYTES: Long = 1900L * 1024L * 1024L // 1.9 GB safe split chunk size
}
