package com.khcloudfile.kdrive

import android.app.Activity
import android.app.Application
import android.webkit.WebSettings
import com.khcloudfile.kdrive.di.KDriveContainer

class KDriveApplication : Application() {
    val container: KDriveContainer by lazy { KDriveContainer(this) }

    companion object {
        /**
         * Process-wide application handle. The CloudStream host shadows
         * (com.lagradost.cloudstream3.*) live outside the DI container and have
         * no other way to reach the app context.
         */
        lateinit var instance: KDriveApplication
            private set

        /** Last created activity, so extensions that need an Activity host can
         *  get one even when they load from a background coroutine. */
        @Volatile
        var mainActivity: Activity? = null
    }

    override fun onCreate() {
        instance = this
        super.onCreate()
        container.messagesRepository
        container.storageRepository
        container.tdLibManager.start()
    }

    /**
     * The User-Agent a WebView should advertise. Extensions and the WebView
     * resolver must use the SAME fingerprint the clearance cookie was minted
     * against, so "wv" markers are stripped (many WAFs treat embedded WebViews
     * as bots).
     */
    fun effectiveWebViewUa(pluginUa: String? = null): String {
        if (!pluginUa.isNullOrBlank()) return pluginUa
        val stock = runCatching { WebSettings.getDefaultUserAgent(this) }
            .getOrDefault(
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            )
        return withoutWebViewMarkers(stock)
    }

    private fun withoutWebViewMarkers(ua: String): String {
        if (!ua.contains("; wv") && !ua.contains("Version/4.0")) return ua
        return ua
            .replace("; wv", "")
            .replace(" Version/4.0", "")
            .replace("  ", " ")
            .trim()
    }
}
