package com.khcloudfile.kdrive.di

import android.content.Context
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.KDriveDatabase
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.stream.Cs3StreamEngine
import com.khcloudfile.kdrive.data.stream.TdLibLocalProxyServer
import com.khcloudfile.kdrive.data.stream.cs3.Cs3CatalogRepository
import com.khcloudfile.kdrive.data.stream.cs3.Cs3ExtractorRegistry
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginBridge
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginManager
import com.khcloudfile.kdrive.data.stream.cs3.Cs3PluginRuntime
import com.khcloudfile.kdrive.data.telegram.MessagesRepository
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import com.khcloudfile.kdrive.data.telegram.TdlibAuthManager
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.ui.preview.AudioPlayerManager
import com.khcloudfile.kdrive.worker.TransferScheduler

class KDriveContainer(context: Context) {
    private val appContext = context.applicationContext

    val sessionStore: SecureSessionStore by lazy { SecureSessionStore(appContext) }
    val database: KDriveDatabase by lazy { KDriveDatabase.getInstance(appContext) }
    val deviceStorageHelper: DeviceStorageHelper by lazy { DeviceStorageHelper(appContext) }
    val tdLibManager: TdLibManager by lazy {
        TdLibManager(appContext, sessionStore).apply {
            setOnAccountReplaced {
                database.clearAllTables()
                deviceStorageHelper.clearLocalFileCache()
            }
        }
    }
    val tdlibAuthManager: TdlibAuthManager by lazy { TdlibAuthManager(tdLibManager, sessionStore) }
    val localProxyServer: TdLibLocalProxyServer by lazy { TdLibLocalProxyServer(tdLibManager) }
    val cs3Engine: Cs3StreamEngine by lazy { Cs3StreamEngine() }
    val cs3ExtractorRegistry: Cs3ExtractorRegistry by lazy { Cs3ExtractorRegistry(cs3Engine) }
    val cs3Runtime: Cs3PluginRuntime by lazy { Cs3PluginRuntime(appContext) }
    val cs3PluginManager: Cs3PluginManager by lazy {
        Cs3PluginManager(
            context = appContext,
            cs3Dao = database.cs3Dao(),
            sessionStore = sessionStore,
            runtime = cs3Runtime
        )
    }
    val cs3PluginBridge: Cs3PluginBridge by lazy { Cs3PluginBridge(cs3Runtime) }
    val cs3CatalogRepository: Cs3CatalogRepository by lazy {
        Cs3CatalogRepository(
            cs3Dao = database.cs3Dao(),
            pluginManager = cs3PluginManager,
            extractorRegistry = cs3ExtractorRegistry,
            streamEngine = cs3Engine,
            pluginBridge = cs3PluginBridge
        )
    }
    val storageRepository: TelegramStorageRepository by lazy {
        TelegramStorageRepository(
            tdLibManager = tdLibManager,
            cloudFileDao = database.cloudFileDao(),
            folderDao = database.folderDao(),
            transferDao = database.transferDao(),
            chatDao = database.chatDao(),
            sessionStore = sessionStore,
            deviceStorageHelper = deviceStorageHelper
        )
    }
    val messagesRepository: MessagesRepository by lazy {
        MessagesRepository(
            context = appContext,
            tdLibManager = tdLibManager,
            chatDao = database.chatDao(),
            deviceStorageHelper = deviceStorageHelper,
            sessionStore = sessionStore,
            cloudFileDao = database.cloudFileDao()
        )
    }
    val transferScheduler: TransferScheduler by lazy {
        TransferScheduler(
            context = appContext,
            transferDao = database.transferDao(),
            deviceStorageHelper = deviceStorageHelper,
            storageRepository = storageRepository,
            sessionStore = sessionStore
        )
    }
    val audioPlayerManager: AudioPlayerManager by lazy {
        AudioPlayerManager(appContext).apply {
            attachTdLibManager(tdLibManager)
            setTrackUriResolver(
                resolver = { track, forceDirectDownload ->
                    val localOrContent = track.localUri?.takeIf { it.scheme == "content" }
                    if (localOrContent != null) {
                        localOrContent
                    } else {
                        val existingLocal = track.cloudFile.localPath
                            ?.let { java.io.File(it) }
                            ?.takeIf { it.exists() && it.length() > 0L }
                        if (existingLocal != null) {
                            android.net.Uri.fromFile(existingLocal)
                        } else {
                            val tdFileId = track.tdFileId.takeIf { it > 0 } ?: track.cloudFile.telegramFileId
                            val tdFile = if (tdFileId > 0) {
                                runCatching { tdLibManager.send(org.drinkless.tdlib.TdApi.GetFile(tdFileId)) }.getOrNull()
                            } else null
                            val tdCompleted = tdFile?.local?.path?.takeIf {
                                tdFile.local.isDownloadingCompleted && it.isNotBlank() && java.io.File(it).exists()
                            }
                            if (tdCompleted != null) {
                                android.net.Uri.fromFile(java.io.File(tdCompleted))
                            } else if (forceDirectDownload && tdFileId > 0) {
                                val downloaded = runCatching {
                                    tdLibManager.send(org.drinkless.tdlib.TdApi.DownloadFile(tdFileId, 32, 0L, 0L, true))
                                }.getOrNull()
                                val dlPath = downloaded?.local?.path?.takeIf {
                                    downloaded.local.isDownloadingCompleted && it.isNotBlank() && java.io.File(it).exists()
                                }
                                if (dlPath != null) {
                                    android.net.Uri.fromFile(java.io.File(dlPath))
                                } else {
                                    null
                                }
                            } else if (tdFileId > 0 || track.cloudFile.remoteFileId.isNotBlank() ||
                                (track.cloudFile.telegramChatId != 0L && track.cloudFile.telegramMessageId > 0L)
                            ) {
                                registerStreamCloudFile(track.cloudFile)
                                android.net.Uri.parse("tdlib://stream/${track.cloudFile.id}")
                            } else {
                                null
                            }
                        }
                    }
                },
                onReleaseProxyUrl = { url ->
                    localProxyServer.unregisterStream(url)
                }
            )
        }
    }
}
