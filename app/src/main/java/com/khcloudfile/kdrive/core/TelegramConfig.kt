package com.khcloudfile.kdrive.core

import com.khcloudfile.kdrive.BuildConfig
import com.khcloudfile.kdrive.data.security.SecureSessionStore

object TelegramConfig {
    @Volatile
    private var sessionStore: SecureSessionStore? = null

    private val tgMask = intArrayOf(
        0x5A, 0x3C, 0x91, 0x4E, 0x77, 0x2B, 0xD4, 0x19,
        0x83, 0x6F, 0xA2, 0x05, 0xE1, 0x48, 0xC6, 0x33
    )

    private val embeddedApiId: Int by lazy {
        xorHexDecode(BuildConfig.TG_ID_OBF).trim().toIntOrNull() ?: 0
    }

    private val embeddedApiHash: String by lazy {
        xorHexDecode(BuildConfig.TG_HASH_OBF).trim()
    }

    fun bindSessionStore(store: SecureSessionStore) {
        sessionStore = store
    }

    val apiId: Int
        get() {
            if (embeddedApiId > 0) return embeddedApiId
            val custom = sessionStore?.customApiId?.value ?: 0
            return if (custom > 0) custom else 0
        }

    val apiHash: String
        get() {
            if (embeddedApiHash.isNotBlank() && embeddedApiHash != "YOUR_TELEGRAM_API_HASH") {
                return embeddedApiHash
            }
            return sessionStore?.customApiHash?.value?.trim().orEmpty()
        }

    val isConfigured: Boolean
        get() = apiId > 0 && apiHash.isNotBlank() && apiHash != "YOUR_TELEGRAM_API_HASH"

    val hasUserOverride: Boolean
        get() = false

    private fun xorHexDecode(hex: String): String {
        val clean = hex.trim()
        if (clean.isEmpty() || clean.length % 2 != 0) return ""
        return runCatching {
            val out = ByteArray(clean.length / 2)
            for (i in out.indices) {
                val b = clean.substring(i * 2, i * 2 + 2).toInt(16)
                out[i] = (b xor (tgMask[i % tgMask.size] and 0xFF)).toByte()
            }
            String(out, Charsets.UTF_8)
        }.getOrDefault("")
    }

    const val MAX_SINGLE_FILE_BYTES: Long = 2L * 1024L * 1024L * 1024L // 2 GB Telegram standard limit
    const val SPLIT_CHUNK_BYTES: Long = 1900L * 1024L * 1024L // 1.9 GB safe split chunk size
}
