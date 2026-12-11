package com.khcloudfile.kdrive.data.device

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.NetworkRule
import com.khcloudfile.kdrive.core.UploadPhotoQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class DeviceStorageStats(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long
) {
    val usedPercent: Int
        get() = if (totalBytes > 0L) ((usedBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0
}

data class StagedFile(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long
)

class DeviceStorageHelper(private val context: Context) {

    fun getPhoneStorageStats(): DeviceStorageStats {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            DeviceStorageStats(totalBytes = total, usedBytes = used, freeBytes = free)
        }.getOrDefault(DeviceStorageStats(0L, 0L, 0L))
    }

    fun getBatteryPercentage(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (pct in 1..100) return pct
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100) / scale else 100
    }

    fun isBatteryCharging(): Boolean {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    fun isLowBatteryPaused(batterySaverEnabled: Boolean): Boolean {
        if (!batterySaverEnabled) return false
        if (isBatteryCharging()) return false
        return getBatteryPercentage() < 15
    }

    fun isNetworkAllowed(rule: NetworkRule): Boolean {
        if (rule == NetworkRule.NEVER) return false
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return false
        return when (rule) {
            NetworkRule.WIFI_ONLY -> caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            NetworkRule.WIFI_AND_MOBILE -> true
            NetworkRule.NEVER -> false
        }
    }

    fun readUriMetadata(uri: Uri): Triple<String, Long, String> {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Track_${System.currentTimeMillis()}.mp3"
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        val mime = runCatching { resolver.getType(uri) }.getOrNull() ?: Formatters.guessMimeType(displayName)
        return Triple(displayName, size, mime)
    }

    suspend fun stageContentUri(
        uri: Uri,
        photoQuality: UploadPhotoQuality = UploadPhotoQuality.ORIGINAL
    ): StagedFile = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = "file_${System.currentTimeMillis()}"
        var size = 0L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }

        val mimeType = resolver.getType(uri) ?: Formatters.guessMimeType(displayName)
        val stagingDir = File(context.cacheDir, "kdrive_staging").apply { mkdirs() }
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
        val destFile = File(stagingDir, "${System.currentTimeMillis()}_$safeName")

        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: error("Cannot open selected file")

        // Apply optional JPEG compression when user chose High / Medium / Compressed photo quality
        val category = Formatters.categorizeFile(displayName, mimeType)
        if (category == FileCategory.IMAGE && photoQuality != UploadPhotoQuality.ORIGINAL) {
            val compressed = compressImageIfNeeded(destFile, stagingDir, displayName, photoQuality)
            if (compressed != null) {
                destFile.delete()
                return@withContext compressed
            }
        }

        val actualSize = if (size > 0L) size else destFile.length()
        StagedFile(destFile, displayName, mimeType, actualSize)
    }

    private fun compressImageIfNeeded(
        sourceFile: File,
        stagingDir: File,
        displayName: String,
        quality: UploadPhotoQuality
    ): StagedFile? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, opts)
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null

            var sampleSize = 1
            while (maxDim / sampleSize > quality.maxDimensionPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null

            val outName = "${displayName.substringBeforeLast('.')}.jpg"
            val outFile = File(stagingDir, "${System.currentTimeMillis()}_comp_$outName")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, fos)
            }
            bitmap.recycle()
            StagedFile(outFile, outName, "image/jpeg", outFile.length())
        }.getOrNull()
    }

    suspend fun splitLargeFileIfNeeded(staged: StagedFile, maxPartBytes: Long): List<StagedFile> =
        withContext(Dispatchers.IO) {
            if (staged.sizeBytes <= maxPartBytes) return@withContext listOf(staged)
            val partDir = File(context.cacheDir, "kdrive_parts").apply { mkdirs() }
            val parts = mutableListOf<StagedFile>()
            val buffer = ByteArray(1024 * 1024)
            FileInputStream(staged.file).use { input ->
                var partIndex = 1
                while (true) {
                    val partFile = File(partDir, "${staged.displayName}.part$partIndex")
                    var written = 0L
                    var readAny = false
                    FileOutputStream(partFile).use { output ->
                        while (written < maxPartBytes) {
                            val toRead = minOf(buffer.size.toLong(), maxPartBytes - written).toInt()
                            val n = input.read(buffer, 0, toRead)
                            if (n <= 0) break
                            readAny = true
                            output.write(buffer, 0, n)
                            written += n
                        }
                    }
                    if (!readAny) {
                        partFile.delete()
                        break
                    }
                    parts.add(
                        StagedFile(
                            file = partFile,
                            displayName = "${staged.displayName}.part${partIndex.toString().padStart(2, '0')}",
                            mimeType = "application/octet-stream",
                            sizeBytes = written
                        )
                    )
                    partIndex++
                }
            }
            parts
        }

    suspend fun exportToDeviceDownloads(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        customTreeUriString: String? = null
    ): String = withContext(Dispatchers.IO) {
        val resolvedMime = mimeType.ifBlank { Formatters.guessMimeType(fileName) }

        if (!customTreeUriString.isNullOrBlank()) {
            val customResult = runCatching {
                val treeUri = Uri.parse(customTreeUriString)
                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    resolvedMime,
                    fileName
                ) ?: error("Failed to create file in chosen folder")

                context.contentResolver.openOutputStream(createdUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                createdUri.toString()
            }
            if (customResult.isSuccess) return@withContext customResult.getOrThrow()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/KDrive")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore download entry")

            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri.toString()
        } else {
            val downloadsDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "KDrive"
            ).apply { mkdirs() }
            val outFile = File(downloadsDir, fileName)
            sourceFile.copyTo(outFile, overwrite = true)
            outFile.absolutePath
        }
    }

    suspend fun exportBitmapToGallery(
        bitmap: Bitmap,
        displayName: String = "KDrive_${System.currentTimeMillis()}.png",
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG
    ): String = withContext(Dispatchers.IO) {
        val mime = if (format == Bitmap.CompressFormat.JPEG) "image/jpeg" else "image/png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KDrive")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore image entry")
            resolver.openOutputStream(itemUri)?.use { out ->
                bitmap.compress(format, 95, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri.toString()
        } else {
            val picDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "KDrive").apply { mkdirs() }
            val outFile = File(picDir, displayName)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(format, 95, out)
            }
            outFile.absolutePath
        }
    }

    suspend fun exportImageFileToGallery(
        sourceFile: File,
        displayName: String = sourceFile.name,
        mimeType: String = "image/jpeg"
    ): String = withContext(Dispatchers.IO) {
        val resolvedMime = if (mimeType.startsWith("image/")) mimeType else "image/jpeg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, resolvedMime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KDrive")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore image entry")
            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri.toString()
        } else {
            val picDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "KDrive").apply { mkdirs() }
            val outFile = File(picDir, displayName)
            sourceFile.copyTo(outFile, overwrite = true)
            outFile.absolutePath
        }
    }

    suspend fun scanNewCameraMedia(treeUriString: String, sinceEpochMillis: Long): List<Uri> =
        withContext(Dispatchers.IO) {
            val result = mutableListOf<Uri>()
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri)
                )
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                )
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                        val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                        if ((mime.startsWith("image/") || mime.startsWith("video/")) && modified > sinceEpochMillis) {
                            result.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                        }
                    }
                }
            }
            result
        }

    fun deleteLocalTransferFile(localPath: String, exportedUri: String): Boolean {
        var deleted = false
        if (localPath.isNotBlank()) {
            val file = File(localPath)
            if (file.exists() && file.delete()) deleted = true
        }
        if (exportedUri.startsWith("content://")) {
            runCatching {
                val uri = Uri.parse(exportedUri)
                if (context.contentResolver.delete(uri, null, null) > 0) {
                    deleted = true
                }
            }
        } else if (exportedUri.isNotBlank()) {
            val f = File(exportedUri)
            if (f.exists() && f.delete()) deleted = true
        }
        return deleted
    }

    fun openDownloadsLocation(): Boolean {
        return runCatching {
            val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun canOpenContentUri(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    fun openWithExternalApp(file: File, mimeType: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    fun shareFiles(files: List<Pair<File, String>>) {
        if (files.isEmpty()) return
        runCatching {
            val uris = ArrayList<Uri>(files.map { (file, _) ->
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            })
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = files.first().second.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                }
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(Intent.createChooser(intent, "Share from KDrive").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    fun formatTreeUriLabel(uriString: String?): String {
        if (uriString.isNullOrBlank()) return "Internal/Downloads/KDrive (Default)"
        return runCatching {
            val uri = Uri.parse(uriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val pathPart = docId.substringAfter(':', docId)
            "Internal/$pathPart"
        }.getOrDefault("Custom Folder")
    }

    fun getCacheSizeBytes(): Long {
        return folderSize(File(context.filesDir, "tdlib/files")) +
            folderSize(File(context.filesDir, "tdlib_accounts")) +
            folderSize(File(context.cacheDir, "kdrive_staging")) +
            folderSize(File(context.cacheDir, "kdrive_parts"))
    }

    fun clearLocalFileCache() {
        File(context.cacheDir, "kdrive_staging").deleteRecursively()
        File(context.cacheDir, "kdrive_parts").deleteRecursively()
        listOf("documents", "videos", "photos", "music", "thumbnails").forEach { sub ->
            File(context.filesDir, "tdlib/files/$sub").deleteRecursively()
            File(context.filesDir, "tdlib_accounts").listFiles()?.forEach { slotDir ->
                File(slotDir, "files/$sub").deleteRecursively()
            }
        }
    }

    fun clearDownloadedExports() {
        val legacyDownloads = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "KDrive")
        legacyDownloads.deleteRecursively()
        clearLocalFileCache()
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile && !it.path.contains("/db/") }
            .sumOf { it.length() }
    }
}
