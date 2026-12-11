package com.khcloudfile.kdrive.data.telegram

import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.StorageBackendMode
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.device.StagedFile
import com.khcloudfile.kdrive.data.local.db.ChatDao
import com.khcloudfile.kdrive.data.local.db.CloudFileDao
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.FolderDao
import com.khcloudfile.kdrive.data.local.db.FolderEntity
import com.khcloudfile.kdrive.data.local.db.TransferDao
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TelegramStorageRepository(
    private val tdLibManager: TdLibManager,
    private val cloudFileDao: CloudFileDao,
    private val folderDao: FolderDao,
    private val transferDao: TransferDao,
    private val chatDao: ChatDao? = null,
    private val sessionStore: SecureSessionStore,
    private val deviceStorageHelper: DeviceStorageHelper
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    // Pending upload completions keyed by temporary TDLib message id
    private val pendingUploads = ConcurrentHashMap<Long, CompletableDeferred<TdApi.Message>>()

    // Active download completions keyed by TDLib file id (used ONLY for explicit downloads / preview fetch)
    private val pendingDownloads = ConcurrentHashMap<Int, CompletableDeferred<String>>()

    // Speed tracker keyed by TDLib fileId
    private data class SpeedSample(val bytes: Long, val timestampMs: Long, val smoothedBps: Long)
    private val speedSamples = ConcurrentHashMap<Int, SpeedSample>()

    init {
        observeTdUpdates()
        observeAuthReady()
    }

    val allFiles: Flow<List<CloudFileEntity>> = cloudFileDao.observeAll()
    val starredFiles: Flow<List<CloudFileEntity>> = cloudFileDao.observeStarred()
    val secretFiles: Flow<List<CloudFileEntity>> = cloudFileDao.observeSecret()
    val trashFiles: Flow<List<CloudFileEntity>> = cloudFileDao.observeTrash()
    val allFolders: Flow<List<FolderEntity>> = folderDao.observeAll()
    val allTransfers: Flow<List<TransferEntity>> = transferDao.observeAll()
    val activeTransfers: Flow<List<TransferEntity>> = transferDao.observeActive()

    fun observeFolderFiles(folderId: String?): Flow<List<CloudFileEntity>> =
        cloudFileDao.observeByFolder(folderId)

    private fun observeAuthReady() {
        scope.launch {
            tdLibManager.authState
                .collect { state ->
                    if (state is TdAuthState.Ready && !_isSyncing.value) {
                        syncFromTelegram()
                    }
                }
        }
    }

    private fun observeTdUpdates() {
        scope.launch {
            tdLibManager.fileUpdates.collect { tdFile ->
                handleFileUpdate(tdFile)
            }
        }
        scope.launch {
            tdLibManager.updates.collect { update ->
                when (update) {
                    is TdApi.UpdateMessageSendSucceeded -> {
                        pendingUploads.remove(update.oldMessageId)?.complete(update.message)
                    }
                    is TdApi.UpdateMessageSendFailed -> {
                        pendingUploads.remove(update.oldMessageId)?.completeExceptionally(
                            TdApiException(update.error.code, update.error.message.orEmpty())
                        )
                    }
                    is TdApi.UpdateNewMessage -> {
                        val activeChat = runCatching { resolveStorageChatId() }.getOrNull()
                        if (activeChat != null && update.message.chatId == activeChat) {
                            val topicId = (update.message.topicId as? TdApi.MessageTopicForum)?.forumTopicId ?: 0
                            if (topicId > 0) ensureTopicFolderExists(activeChat, topicId)
                            indexTelegramMessage(update.message)
                        }
                    }
                    is TdApi.UpdateMessageContent -> {
                        val activeChat = runCatching { resolveStorageChatId() }.getOrNull()
                        if (activeChat != null && update.chatId == activeChat) {
                            runCatching {
                                tdLibManager.send(TdApi.GetMessage(update.chatId, update.messageId))
                            }.getOrNull()?.let { updatedMsg ->
                                indexTelegramMessage(updatedMsg)
                            }
                        }
                    }
                    is TdApi.UpdateDeleteMessages -> {
                        if (!update.fromCache && update.messageIds.isNotEmpty()) {
                            val activeChat = runCatching { resolveStorageChatId() }.getOrNull()
                            if (activeChat != null && update.chatId == activeChat) {
                                cloudFileDao.deleteByMessages(update.chatId, update.messageIds.toList())
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private suspend fun ensureTopicFolderExists(chatId: Long, topicId: Int) {
        if (topicId <= 0 || folderDao.getByTopicId(topicId) != null) return
        val topicInfo = runCatching {
            tdLibManager.send(TdApi.GetForumTopic(chatId, topicId))
        }.getOrNull()?.info
        if (topicInfo != null && topicInfo.isGeneral) return
        folderDao.upsert(
            FolderEntity(
                id = "topic_$topicId",
                name = topicInfo?.name?.ifBlank { "Topic $topicId" } ?: "Topic $topicId",
                telegramTopicId = topicId,
                createdAt = (topicInfo?.creationDate?.toLong() ?: (System.currentTimeMillis() / 1000L)) * 1000L
            )
        )
    }

    private fun computeSpeedAndEta(fileId: Int, transferred: Long, total: Long): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val prev = speedSamples[fileId]
        val bps = if (prev == null) {
            speedSamples[fileId] = SpeedSample(transferred, now, 0L)
            0L
        } else {
            val dtMs = now - prev.timestampMs
            val dBytes = (transferred - prev.bytes).coerceAtLeast(0L)
            if (dtMs >= 250L) {
                val instant = (dBytes * 1000L) / dtMs.coerceAtLeast(1L)
                val smoothed = if (prev.smoothedBps > 0L) {
                    ((prev.smoothedBps * 6L) + (instant * 4L)) / 10L
                } else {
                    instant
                }
                speedSamples[fileId] = SpeedSample(transferred, now, smoothed)
                smoothed
            } else {
                prev.smoothedBps
            }
        }
        val remaining = (total - transferred).coerceAtLeast(0L)
        val eta = if (bps > 0L && remaining > 0L) (remaining / bps).coerceAtLeast(1L) else -1L
        return bps to eta
    }

    private suspend fun handleFileUpdate(tdFile: TdApi.File) {
        val activeTransfers = transferDao.getActiveListByTelegramFileId(tdFile.id)
        if (activeTransfers.isNotEmpty()) {
            for (activeTransfer in activeTransfers) {
                if (activeTransfer.direction == TransferEntity.DIR_UPLOAD) {
                    val uploaded = tdFile.remote.uploadedSize
                    val total = tdFile.size.takeIf { it > 0L } ?: activeTransfer.totalBytes
                    val done = tdFile.remote.isUploadingCompleted
                    val status = if (done) TransferEntity.STATUS_COMPLETED else TransferEntity.STATUS_RUNNING
                    val (speed, eta) = if (done) 0L to -1L else computeSpeedAndEta(tdFile.id, uploaded, total)
                    if (done) speedSamples.remove(tdFile.id)
                    transferDao.updateProgress(activeTransfer.id, uploaded, total, status, speed, eta)
                } else {
                    val downloaded = tdFile.local.downloadedSize
                    val total = tdFile.size.takeIf { it > 0L } ?: activeTransfer.totalBytes
                    val done = tdFile.local.isDownloadingCompleted
                    val status = if (done) TransferEntity.STATUS_COMPLETED else TransferEntity.STATUS_RUNNING
                    val (speed, eta) = if (done) 0L to -1L else computeSpeedAndEta(tdFile.id, downloaded, total)
                    if (done) speedSamples.remove(tdFile.id)
                    transferDao.updateProgress(activeTransfer.id, downloaded, total, status, speed, eta)
                    if (done && tdFile.local.path.isNotBlank()) {
                        pendingDownloads.remove(tdFile.id)?.complete(tdFile.local.path)
                    }
                }
            }
        } else if (tdFile.local.isDownloadingCompleted && tdFile.local.path.isNotBlank()) {
            // Supports non-transfer preview completion
            pendingDownloads.remove(tdFile.id)?.complete(tdFile.local.path)
        }

        val indexed = cloudFileDao.getByTelegramFileId(tdFile.id)
        if (indexed != null && tdFile.local.isDownloadingCompleted && tdFile.local.path.isNotBlank()) {
            cloudFileDao.updateLocalPath(indexed.id, tdFile.local.path)
        }
    }

    suspend fun resolveStorageChatId(): Long {
        val mode = sessionStore.storageMode.value
        if (mode == StorageBackendMode.CLOUD_FORUM) {
            val savedForumId = sessionStore.cloudForumChatId.value
            if (savedForumId != 0L) return savedForumId
        }
        val cachedSaved = sessionStore.getSavedMessagesChatId()
        if (cachedSaved != 0L) return cachedSaved

        val profile = tdLibManager.userProfile.value ?: tdLibManager.fetchCurrentUser()
            ?: throw IllegalStateException("Telegram user not authenticated")
        val chat = tdLibManager.send(TdApi.CreatePrivateChat(profile.userId, false))
        sessionStore.setSavedMessagesChatId(chat.id)
        return chat.id
    }

    suspend fun enableCloudForumStorage(): Result<Long> = runCatching {
        val existing = sessionStore.cloudForumChatId.value
        if (existing != 0L) {
            sessionStore.setStorageMode(StorageBackendMode.CLOUD_FORUM)
            return@runCatching existing
        }
        val chat = tdLibManager.send(
            TdApi.CreateNewSupergroupChat(
                "KDrive Cloud",
                true,
                false,
                "Encrypted personal cloud storage managed by KDrive.",
                null,
                0,
                false
            )
        )
        sessionStore.setCloudForumChatId(chat.id)
        sessionStore.setStorageMode(StorageBackendMode.CLOUD_FORUM)
        chat.id
    }

    fun switchToSavedMessages() {
        sessionStore.setStorageMode(StorageBackendMode.SAVED_MESSAGES)
    }

    suspend fun syncFromTelegram(): Result<Int> = runCatching {
        _isSyncing.value = true
        _syncMessage.value = "Syncing with Telegram..."
        purgeExpiredTrash()

        val chatId = resolveStorageChatId()

        if (sessionStore.storageMode.value == StorageBackendMode.CLOUD_FORUM) {
            runCatching {
                val topics = tdLibManager.send(TdApi.GetForumTopics(chatId, "", 0, 0L, 0, 100))
                topics.topics.forEach { topic ->
                    val existing = folderDao.getByTopicId(topic.info.forumTopicId)
                    if (existing == null && !topic.info.isGeneral) {
                        folderDao.upsert(
                            FolderEntity(
                                id = "topic_${topic.info.forumTopicId}",
                                name = topic.info.name.ifBlank { "Topic ${topic.info.forumTopicId}" },
                                telegramTopicId = topic.info.forumTopicId,
                                isPinned = topic.isPinned,
                                createdAt = topic.info.creationDate * 1000L
                            )
                        )
                    }
                }
            }
        }

        var fromMessageId = 0L
        var totalSynced = 0
        var pages = 0
        while (pages < 10) {
            val history = tdLibManager.send(TdApi.GetChatHistory(chatId, fromMessageId, 0, 50, false))
            val messages = history.messages
            if (messages.isEmpty()) break
            for (msg in messages) {
                if (indexTelegramMessage(msg)) totalSynced++
            }
            fromMessageId = messages.last().id
            pages++
            if (messages.size < 50) break
        }
        sessionStore.setLastSyncEpoch(System.currentTimeMillis())
        _syncMessage.value = "Synced $totalSynced files"
        totalSynced
    }.also {
        _isSyncing.value = false
    }

    private suspend fun indexTelegramMessage(message: TdApi.Message): Boolean {
        val chatId = message.chatId
        val topicId = (message.topicId as? TdApi.MessageTopicForum)?.forumTopicId ?: 0
        val createdMillis = message.date.toLong() * 1000L

        val captionText = when (val c = message.content) {
            is TdApi.MessageDocument -> c.caption?.text.orEmpty()
            is TdApi.MessagePhoto -> c.caption?.text.orEmpty()
            is TdApi.MessageVideo -> c.caption?.text.orEmpty()
            is TdApi.MessageAudio -> c.caption?.text.orEmpty()
            else -> ""
        }

        val parsedMeta = parseCaptionMetadata(captionText)
        var resolvedFolderId = parsedMeta.folderId
        if (resolvedFolderId == null && topicId > 0) {
            resolvedFolderId = folderDao.getByTopicId(topicId)?.id ?: "topic_$topicId"
        }

        val existing = cloudFileDao.getByMessage(chatId, message.id)

        val entity: CloudFileEntity? = when (val content = message.content) {
            is TdApi.MessageDocument -> {
                val doc = content.document
                val name = parsedMeta.originalName ?: doc.fileName.ifBlank { "Document_${message.id}" }
                val mime = doc.mimeType.ifBlank { Formatters.guessMimeType(name) }
                CloudFileEntity(
                    id = existing?.id ?: "${chatId}_${message.id}",
                    telegramChatId = chatId,
                    telegramMessageId = message.id,
                    telegramFileId = doc.document.id,
                    remoteFileId = doc.document.remote.id.orEmpty(),
                    remoteUniqueId = doc.document.remote.uniqueId.orEmpty(),
                    folderId = existing?.folderId ?: resolvedFolderId,
                    telegramTopicId = topicId,
                    name = existing?.name ?: name,
                    mimeType = mime,
                    category = Formatters.categorizeFile(name, mime).name,
                    sizeBytes = doc.document.size.takeIf { it > 0L } ?: doc.document.expectedSize,
                    createdAt = createdMillis,
                    updatedAt = existing?.updatedAt ?: createdMillis,
                    isStarred = existing?.isStarred ?: false,
                    isPinned = existing?.isPinned ?: false,
                    localPath = doc.document.local.path.takeIf { doc.document.local.isDownloadingCompleted && it.isNotBlank() }
                        ?: existing?.localPath,
                    thumbnailPath = doc.thumbnail?.file?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
                        ?: existing?.thumbnailPath,
                    partIndex = parsedMeta.partIndex,
                    totalParts = parsedMeta.totalParts,
                    syncStatus = CloudFileEntity.SYNC_SYNCED,
                    isHiddenFromRecent = existing?.isHiddenFromRecent ?: false,
                    isSecret = existing?.isSecret ?: false,
                    isDeleted = existing?.isDeleted ?: false,
                    deletedAt = existing?.deletedAt
                )
            }
            is TdApi.MessagePhoto -> {
                val largest = content.photo.sizes.lastOrNull()
                val file = largest?.photo ?: return false
                val name = parsedMeta.originalName ?: "Photo_${message.id}.jpg"
                CloudFileEntity(
                    id = existing?.id ?: "${chatId}_${message.id}",
                    telegramChatId = chatId,
                    telegramMessageId = message.id,
                    telegramFileId = file.id,
                    remoteFileId = file.remote.id.orEmpty(),
                    remoteUniqueId = file.remote.uniqueId.orEmpty(),
                    folderId = existing?.folderId ?: resolvedFolderId,
                    telegramTopicId = topicId,
                    name = existing?.name ?: name,
                    mimeType = "image/jpeg",
                    category = FileCategory.IMAGE.name,
                    sizeBytes = file.size.takeIf { it > 0L } ?: file.expectedSize,
                    createdAt = createdMillis,
                    updatedAt = existing?.updatedAt ?: createdMillis,
                    isStarred = existing?.isStarred ?: false,
                    isPinned = existing?.isPinned ?: false,
                    localPath = file.local.path.takeIf { file.local.isDownloadingCompleted && it.isNotBlank() }
                        ?: existing?.localPath,
                    thumbnailPath = content.photo.sizes.firstOrNull()?.photo?.local?.path
                        ?.takeIf { it.isNotBlank() && File(it).exists() } ?: existing?.thumbnailPath,
                    width = largest.width,
                    height = largest.height,
                    syncStatus = CloudFileEntity.SYNC_SYNCED,
                    isHiddenFromRecent = existing?.isHiddenFromRecent ?: false,
                    isSecret = existing?.isSecret ?: false,
                    isDeleted = existing?.isDeleted ?: false,
                    deletedAt = existing?.deletedAt
                )
            }
            is TdApi.MessageVideo -> {
                val video = content.video
                val name = parsedMeta.originalName ?: video.fileName.ifBlank { "Video_${message.id}.mp4" }
                val mime = video.mimeType.ifBlank { "video/mp4" }
                CloudFileEntity(
                    id = existing?.id ?: "${chatId}_${message.id}",
                    telegramChatId = chatId,
                    telegramMessageId = message.id,
                    telegramFileId = video.video.id,
                    remoteFileId = video.video.remote.id.orEmpty(),
                    remoteUniqueId = video.video.remote.uniqueId.orEmpty(),
                    folderId = existing?.folderId ?: resolvedFolderId,
                    telegramTopicId = topicId,
                    name = existing?.name ?: name,
                    mimeType = mime,
                    category = FileCategory.VIDEO.name,
                    sizeBytes = video.video.size.takeIf { it > 0L } ?: video.video.expectedSize,
                    createdAt = createdMillis,
                    updatedAt = existing?.updatedAt ?: createdMillis,
                    isStarred = existing?.isStarred ?: false,
                    isPinned = existing?.isPinned ?: false,
                    localPath = video.video.local.path.takeIf { video.video.local.isDownloadingCompleted && it.isNotBlank() }
                        ?: existing?.localPath,
                    thumbnailPath = video.thumbnail?.file?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
                        ?: existing?.thumbnailPath,
                    durationSec = video.duration,
                    width = video.width,
                    height = video.height,
                    syncStatus = CloudFileEntity.SYNC_SYNCED,
                    isHiddenFromRecent = existing?.isHiddenFromRecent ?: false,
                    isSecret = existing?.isSecret ?: false,
                    isDeleted = existing?.isDeleted ?: false,
                    deletedAt = existing?.deletedAt
                )
            }
            is TdApi.MessageAudio -> {
                val audio = content.audio
                val name = parsedMeta.originalName ?: audio.fileName.ifBlank {
                    listOf(audio.performer, audio.title).filter { !it.isNullOrBlank() }.joinToString(" - ")
                        .ifBlank { "Audio_${message.id}.mp3" }
                }
                val mime = audio.mimeType.ifBlank { "audio/mpeg" }
                CloudFileEntity(
                    id = existing?.id ?: "${chatId}_${message.id}",
                    telegramChatId = chatId,
                    telegramMessageId = message.id,
                    telegramFileId = audio.audio.id,
                    remoteFileId = audio.audio.remote.id.orEmpty(),
                    remoteUniqueId = audio.audio.remote.uniqueId.orEmpty(),
                    folderId = existing?.folderId ?: resolvedFolderId,
                    telegramTopicId = topicId,
                    name = existing?.name ?: name,
                    mimeType = mime,
                    category = FileCategory.AUDIO.name,
                    sizeBytes = audio.audio.size.takeIf { it > 0L } ?: audio.audio.expectedSize,
                    createdAt = createdMillis,
                    updatedAt = existing?.updatedAt ?: createdMillis,
                    isStarred = existing?.isStarred ?: false,
                    isPinned = existing?.isPinned ?: false,
                    localPath = audio.audio.local.path.takeIf { audio.audio.local.isDownloadingCompleted && it.isNotBlank() }
                        ?: existing?.localPath,
                    thumbnailPath = audio.albumCoverThumbnail?.file?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
                        ?: existing?.thumbnailPath,
                    durationSec = audio.duration,
                    syncStatus = CloudFileEntity.SYNC_SYNCED,
                    isHiddenFromRecent = existing?.isHiddenFromRecent ?: false,
                    isSecret = existing?.isSecret ?: false,
                    isDeleted = existing?.isDeleted ?: false,
                    deletedAt = existing?.deletedAt
                )
            }
            else -> null
        }

        if (entity != null) {
            cloudFileDao.upsert(entity)
            ensureThumbnailDownloaded(message.content, entity.id)
            return true
        }
        return false
    }

    private fun ensureThumbnailDownloaded(content: TdApi.MessageContent, cloudFileId: String) {
        val thumbFile = when (content) {
            is TdApi.MessageDocument -> content.document.thumbnail?.file
            is TdApi.MessageVideo -> content.video.thumbnail?.file
            is TdApi.MessageAudio -> content.audio.albumCoverThumbnail?.file
            is TdApi.MessagePhoto -> content.photo.sizes.firstOrNull()?.photo
            else -> null
        } ?: return

        if (thumbFile.local.isDownloadingCompleted && thumbFile.local.path.isNotBlank()) return

        scope.launch {
            runCatching {
                val downloaded = tdLibManager.send(TdApi.DownloadFile(thumbFile.id, 12, 0L, 0L, true))
                if (downloaded.local.isDownloadingCompleted && downloaded.local.path.isNotBlank()) {
                    cloudFileDao.updateThumbnailPath(cloudFileId, downloaded.local.path)
                }
            }
        }
    }

    suspend fun uploadLocalStagedFile(
        transferId: String,
        staged: StagedFile,
        folderId: String?,
        partIndex: Int = 0,
        totalParts: Int = 0,
        isSecret: Boolean = false
    ): Result<CloudFileEntity> {
        return try {
            val chatId = resolveStorageChatId()
            val folder = folderId?.let { folderDao.getById(it) }
            val topicId = if (sessionStore.storageMode.value == StorageBackendMode.CLOUD_FORUM) {
                folder?.telegramTopicId ?: 0
            } else {
                0
            }

            val caption = if (sessionStore.localIndexOnly.value) {
                ""
            } else {
                buildCaptionMetadata(
                    originalName = staged.displayName,
                    folderId = folderId,
                    partIndex = partIndex,
                    totalParts = totalParts
                )
            }
            val formattedCaption = TdApi.FormattedText(caption, emptyArray())
            val inputFile = TdApi.InputFileLocal(staged.file.absolutePath)

            val category = Formatters.categorizeFile(staged.displayName, staged.mimeType)
            val inputContent: TdApi.InputMessageContent = when {
                category == FileCategory.VIDEO && totalParts == 0 -> {
                    TdApi.InputMessageVideo().apply {
                        video = TdApi.InputVideo().apply {
                            this.video = inputFile
                            this.supportsStreaming = true
                        }
                        this.caption = formattedCaption
                    }
                }
                category == FileCategory.AUDIO && totalParts == 0 -> {
                    TdApi.InputMessageAudio().apply {
                        audio = TdApi.InputAudio().apply {
                            this.audio = inputFile
                            this.title = staged.displayName.substringBeforeLast('.')
                        }
                        this.caption = formattedCaption
                    }
                }
                else -> {
                    TdApi.InputMessageDocument().apply {
                        document = TdApi.InputDocument().apply {
                            this.document = inputFile
                            this.disableContentTypeDetection = false
                        }
                        this.caption = formattedCaption
                    }
                }
            }

            val sendReq = TdApi.SendMessage().apply {
                this.chatId = chatId
                if (topicId > 0) {
                    this.topicId = TdApi.MessageTopicForum(topicId)
                }
                this.options = TdApi.MessageSendOptions().apply {
                    disableNotification = true
                }
                this.inputMessageContent = inputContent
            }

            val pendingMsg = tdLibManager.send(sendReq)
            val tdFileId = extractTdFileId(pendingMsg.content)
            transferDao.updateTelegramFileId(transferId, tdFileId)
            transferDao.updateStatus(transferId, TransferEntity.STATUS_RUNNING)

            val completion = CompletableDeferred<TdApi.Message>()
            pendingUploads[pendingMsg.id] = completion
            val finalMsg = completion.await()

            val finalTdFileId = extractTdFileId(finalMsg.content)
            val now = System.currentTimeMillis()
            val cloudEntity = CloudFileEntity(
                id = "${chatId}_${finalMsg.id}",
                telegramChatId = chatId,
                telegramMessageId = finalMsg.id,
                telegramFileId = finalTdFileId,
                folderId = folderId,
                telegramTopicId = topicId,
                name = staged.displayName,
                mimeType = staged.mimeType,
                category = category.name,
                sizeBytes = staged.sizeBytes,
                createdAt = finalMsg.date.toLong() * 1000L,
                updatedAt = now,
                localPath = staged.file.absolutePath,
                partIndex = partIndex,
                totalParts = totalParts,
                syncStatus = CloudFileEntity.SYNC_SYNCED,
                isSecret = isSecret
            )
            cloudFileDao.upsert(cloudEntity)
            speedSamples.remove(finalTdFileId)
            transferDao.updateProgress(transferId, staged.sizeBytes, staged.sizeBytes, TransferEntity.STATUS_COMPLETED, 0L, -1L)
            Result.success(cloudEntity)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            val current = transferDao.getById(transferId)
            if (current?.status != TransferEntity.STATUS_PAUSED &&
                current?.status != TransferEntity.STATUS_CANCELLED
            ) {
                transferDao.updateStatus(transferId, TransferEntity.STATUS_FAILED, err.message)
            }
            Result.failure(err)
        }
    }

    private suspend fun resolveFreshTdFile(cloudFile: CloudFileEntity): TdApi.File? {
        var resolved = if (cloudFile.telegramFileId > 0) {
            runCatching { tdLibManager.send(TdApi.GetFile(cloudFile.telegramFileId)) }.getOrNull()
        } else {
            null
        }
        val needsRemote = resolved == null ||
            (!resolved.local.isDownloadingCompleted && !resolved.local.canBeDownloaded)
        if (needsRemote && cloudFile.remoteFileId.isNotBlank()) {
            runCatching { tdLibManager.send(TdApi.GetRemoteFile(cloudFile.remoteFileId, null)) }
                .getOrNull()
                ?.let { resolved = it }
        }
        val needsMsg = resolved == null ||
            resolved!!.id <= 0 ||
            (!resolved!!.local.isDownloadingCompleted && !resolved!!.local.canBeDownloaded)
        if (needsMsg && cloudFile.telegramChatId != 0L && cloudFile.telegramMessageId > 0L) {
            val msg = runCatching {
                tdLibManager.send(TdApi.GetMessage(cloudFile.telegramChatId, cloudFile.telegramMessageId))
            }.getOrNull()
            val extracted = when (val content = msg?.content) {
                is TdApi.MessageVideo -> content.video.video
                is TdApi.MessageAnimation -> content.animation.animation
                is TdApi.MessageAudio -> content.audio.audio
                is TdApi.MessageVoiceNote -> content.voiceNote.voice
                is TdApi.MessageVideoNote -> content.videoNote.video
                is TdApi.MessageDocument -> content.document.document
                is TdApi.MessagePhoto -> content.photo.sizes.maxByOrNull { it.photo.size }?.photo
                else -> null
            }
            if (extracted != null && extracted.id > 0) {
                resolved = extracted
            }
        }
        return resolved
    }

    suspend fun downloadCloudFile(
        transferId: String,
        cloudFile: CloudFileEntity,
        exportToDownloads: Boolean
    ): Result<String> {
        var activeDownloadFileId = 0
        return try {
            transferDao.updateStatus(transferId, TransferEntity.STATUS_RUNNING)

            val existingLocal = cloudFile.localPath?.takeIf { path ->
                val f = File(path)
                f.exists() && f.length() > 0L && (cloudFile.sizeBytes <= 0L || f.length() >= cloudFile.sizeBytes)
            }
            var resolvedFileId = cloudFile.telegramFileId
            var resolvedSize = cloudFile.sizeBytes
            val localFilePath = if (existingLocal != null) {
                existingLocal
            } else {
                val tdFile = resolveFreshTdFile(cloudFile)
                if (tdFile != null && tdFile.id > 0) {
                    resolvedFileId = tdFile.id
                    if (resolvedSize <= 0L) {
                        resolvedSize = tdFile.size.takeIf { it > 0L } ?: tdFile.expectedSize
                    }
                }
                if (resolvedFileId <= 0) {
                    throw IllegalStateException("Telegram file unavailable for download")
                }
                activeDownloadFileId = resolvedFileId
                transferDao.updateTelegramFileId(transferId, resolvedFileId)
                if (tdFile != null && tdFile.local.isDownloadingCompleted && tdFile.local.path.isNotBlank() &&
                    File(tdFile.local.path).exists()
                ) {
                    tdFile.local.path
                } else {
                    val deferred = CompletableDeferred<String>()
                    pendingDownloads[resolvedFileId] = deferred

                    val initiated = tdLibManager.send(TdApi.DownloadFile(resolvedFileId, 32, 0L, 0L, false))
                    if (initiated.local.isDownloadingCompleted && initiated.local.path.isNotBlank()) {
                        pendingDownloads.remove(resolvedFileId)
                        initiated.local.path
                    } else {
                        deferred.await()
                    }
                }
            }

            val finalBytes = File(localFilePath).length().takeIf { it > 0L } ?: resolvedSize
            cloudFileDao.updateLocalPath(cloudFile.id, localFilePath)
            val exportedUriOrPath = if (exportToDownloads) {
                deviceStorageHelper.exportToDeviceDownloads(
                    sourceFile = File(localFilePath),
                    fileName = cloudFile.name,
                    mimeType = cloudFile.mimeType,
                    customTreeUriString = sessionStore.customDownloadTreeUri.value
                )
            } else {
                localFilePath
            }
            transferDao.updateExportLocation(transferId, exportedUriOrPath, localFilePath)
            speedSamples.remove(resolvedFileId)
            transferDao.updateProgress(transferId, finalBytes, finalBytes, TransferEntity.STATUS_COMPLETED, 0L, -1L)
            Result.success(exportedUriOrPath)
        } catch (ce: CancellationException) {
            if (activeDownloadFileId > 0) pendingDownloads.remove(activeDownloadFileId)
            throw ce
        } catch (err: Throwable) {
            if (activeDownloadFileId > 0) pendingDownloads.remove(activeDownloadFileId)
            val current = transferDao.getById(transferId)
            if (current?.status != TransferEntity.STATUS_PAUSED &&
                current?.status != TransferEntity.STATUS_CANCELLED
            ) {
                transferDao.updateStatus(transferId, TransferEntity.STATUS_FAILED, err.message)
            }
            Result.failure(err)
        }
    }

    /**
     * Fetches a file purely for in-app preview (Image/PDF/Audio/Text) WITHOUT creating a TransferEntity record!
     */
    suspend fun ensureLocalFileForPreview(file: CloudFileEntity): Result<File> = runCatching {
        val cached = file.localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        if (cached != null) return@runCatching cached

        var fileId = file.telegramFileId
        val resolvedTdFile = resolveFreshTdFile(file)

        if (resolvedTdFile != null) {
            if (resolvedTdFile.local.isDownloadingCompleted &&
                resolvedTdFile.local.path.isNotBlank() &&
                File(resolvedTdFile.local.path).exists()
            ) {
                cloudFileDao.updateLocalPath(file.id, resolvedTdFile.local.path)
                return@runCatching File(resolvedTdFile.local.path)
            }
            if (resolvedTdFile.id > 0) {
                fileId = resolvedTdFile.id
            }
        }
        if (fileId <= 0) {
            throw IllegalStateException("Telegram file unavailable for preview")
        }

        val deferred = CompletableDeferred<String>()
        pendingDownloads[fileId] = deferred

        val initiated = tdLibManager.send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false))
        val path = if (initiated.local.isDownloadingCompleted && initiated.local.path.isNotBlank()) {
            pendingDownloads.remove(fileId)
            initiated.local.path
        } else {
            deferred.await()
        }
        cloudFileDao.updateLocalPath(file.id, path)
        File(path)
    }

    /**
     * Cancels a streaming partial download when closing the video player ONLY if the user did not trigger an explicit full download.
     */
    suspend fun cancelStreamIfNoActiveTransfer(telegramFileId: Int) {
        if (telegramFileId <= 0) return
        val activeExplicit = transferDao.getActiveByTelegramFileId(telegramFileId)
        if (activeExplicit == null) {
            runCatching {
                tdLibManager.send(TdApi.CancelDownloadFile(telegramFileId, false))
            }
        }
    }

    suspend fun pauseTransfer(transfer: TransferEntity) {
        if (transfer.telegramFileId > 0 && transfer.direction == TransferEntity.DIR_DOWNLOAD) {
            runCatching {
                tdLibManager.send(TdApi.CancelDownloadFile(transfer.telegramFileId, false))
            }
            pendingDownloads.remove(transfer.telegramFileId)?.cancel()
        } else if (transfer.telegramFileId > 0 && transfer.direction == TransferEntity.DIR_UPLOAD) {
            runCatching {
                tdLibManager.send(TdApi.CancelPreliminaryUploadFile(transfer.telegramFileId))
            }
        }
        speedSamples.remove(transfer.telegramFileId)
        transferDao.updateStatus(transfer.id, TransferEntity.STATUS_PAUSED)
    }

    suspend fun cancelTransfer(transfer: TransferEntity) {
        pauseTransfer(transfer)
        transferDao.updateStatus(transfer.id, TransferEntity.STATUS_CANCELLED)
    }

    suspend fun createFolder(name: String, colorToken: String = "SKY"): Result<FolderEntity> = runCatching {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Folder name cannot be empty" }
        var topicId = 0
        if (sessionStore.storageMode.value == StorageBackendMode.CLOUD_FORUM) {
            val chatId = resolveStorageChatId()
            val topic = tdLibManager.send(TdApi.CreateForumTopic(chatId, trimmed, false, null))
            topicId = topic.forumTopicId
        }
        val folder = FolderEntity(
            id = if (topicId > 0) "topic_$topicId" else UUID.randomUUID().toString(),
            name = trimmed,
            telegramTopicId = topicId,
            colorToken = colorToken
        )
        folderDao.upsert(folder)
        folder
    }

    suspend fun renameFolder(folderId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val existing = folderDao.getById(folderId)
        folderDao.rename(folderId, trimmed)
        if (sessionStore.storageMode.value == StorageBackendMode.CLOUD_FORUM && (existing?.telegramTopicId ?: 0) > 0) {
            runCatching {
                val chatId = resolveStorageChatId()
                tdLibManager.send(TdApi.EditForumTopic(chatId, existing!!.telegramTopicId, trimmed, false, 0L))
            }
        }
    }

    suspend fun setFolderHiddenFromRecent(folderId: String, hidden: Boolean) {
        folderDao.setHideFromRecent(folderId, hidden)
    }

    suspend fun deleteFolder(folderId: String, deleteContainedFiles: Boolean = false) {
        val existing = folderDao.getById(folderId)
        if (deleteContainedFiles) {
            cloudFileDao.softDeleteFilesInFolder(folderId)
        } else {
            cloudFileDao.clearFolderForFiles(folderId)
        }
        folderDao.deleteById(folderId)
        if (sessionStore.storageMode.value == StorageBackendMode.CLOUD_FORUM && (existing?.telegramTopicId ?: 0) > 0) {
            runCatching {
                val chatId = resolveStorageChatId()
                tdLibManager.send(TdApi.DeleteForumTopic(chatId, existing!!.telegramTopicId))
            }
        }
    }

    suspend fun renameFile(fileId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            cloudFileDao.rename(fileId, trimmed)
        }
    }

    suspend fun moveFiles(fileIds: List<String>, targetFolderId: String?) {
        cloudFileDao.moveToFolder(fileIds, targetFolderId)
    }

    suspend fun copyFileToFolder(file: CloudFileEntity, targetFolderId: String?) {
        val copy = file.copy(
            id = UUID.randomUUID().toString(),
            folderId = targetFolderId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        cloudFileDao.upsert(copy)
    }

    suspend fun setStarred(fileIds: List<String>, starred: Boolean) {
        cloudFileDao.setStarred(fileIds, starred)
    }

    suspend fun setPinned(fileId: String, pinned: Boolean) {
        cloudFileDao.setPinned(fileId, pinned)
    }

    suspend fun setHiddenFromRecent(fileIds: List<String>, hidden: Boolean) {
        cloudFileDao.setHiddenFromRecent(fileIds, hidden)
    }

    suspend fun setSecret(fileIds: List<String>, secret: Boolean) {
        cloudFileDao.setSecret(fileIds, secret)
    }

    // Soft-delete into Trash (30-day Recycle Bin)
    suspend fun moveToTrash(files: List<CloudFileEntity>) {
        if (files.isEmpty()) return
        cloudFileDao.softDeleteByIds(files.map { it.id }, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(files: List<CloudFileEntity>) {
        if (files.isEmpty()) return
        cloudFileDao.restoreByIds(files.map { it.id })
    }

    suspend fun permanentlyDeleteFiles(files: List<CloudFileEntity>, deleteFromTelegram: Boolean = true) {
        if (files.isEmpty()) return
        if (deleteFromTelegram) {
            val grouped = files.filter { it.telegramMessageId > 0L }.groupBy { it.telegramChatId }
            for ((chatId, items) in grouped) {
                runCatching {
                    tdLibManager.send(
                        TdApi.DeleteMessages(
                            chatId,
                            items.map { it.telegramMessageId }.toLongArray(),
                            true
                        )
                    )
                }
            }
        }
        cloudFileDao.deleteByIds(files.map { it.id })
    }

    suspend fun purgeExpiredTrash() {
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 3600L * 1000L
        val expired = cloudFileDao.getExpiredTrash(thirtyDaysAgo)
        if (expired.isNotEmpty()) {
            permanentlyDeleteFiles(expired, deleteFromTelegram = true)
        }
    }

    suspend fun getFileById(id: String): CloudFileEntity? = cloudFileDao.getById(id)

    private fun extractTdFileId(content: TdApi.MessageContent): Int = when (content) {
        is TdApi.MessageDocument -> content.document.document.id
        is TdApi.MessagePhoto -> content.photo.sizes.lastOrNull()?.photo?.id ?: 0
        is TdApi.MessageVideo -> content.video.video.id
        is TdApi.MessageAudio -> content.audio.audio.id
        else -> 0
    }

    private data class CaptionMeta(
        val originalName: String? = null,
        val folderId: String? = null,
        val partIndex: Int = 0,
        val totalParts: Int = 0
    )

    private fun buildCaptionMetadata(
        originalName: String,
        folderId: String?,
        partIndex: Int,
        totalParts: Int
    ): String {
        val parts = mutableListOf("KDrive", "name=$originalName")
        if (!folderId.isNullOrBlank()) parts.add("folder=$folderId")
        if (totalParts > 1) parts.add("part=$partIndex/$totalParts")
        return "#kdrive | ${parts.joinToString(" | ")}"
    }

    private fun parseCaptionMetadata(caption: String): CaptionMeta {
        if (!caption.startsWith("#kdrive")) return CaptionMeta()
        var name: String? = null
        var folder: String? = null
        var partIdx = 0
        var totalParts = 0
        caption.split("|").map { it.trim() }.forEach { token ->
            when {
                token.startsWith("name=") -> name = token.removePrefix("name=").trim()
                token.startsWith("folder=") -> folder = token.removePrefix("folder=").trim()
                token.startsWith("part=") -> {
                    val split = token.removePrefix("part=").split("/")
                    if (split.size == 2) {
                        partIdx = split[0].toIntOrNull() ?: 0
                        totalParts = split[1].toIntOrNull() ?: 0
                    }
                }
            }
        }
        return CaptionMeta(name, folder, partIdx, totalParts)
    }

    suspend fun clearLocalIndex() {
        cloudFileDao.clearAll()
        folderDao.clearAll()
        transferDao.clearAll()
        chatDao?.clearAll()
    }
}
