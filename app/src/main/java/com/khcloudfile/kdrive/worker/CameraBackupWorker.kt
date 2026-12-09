package com.khcloudfile.kdrive.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.khcloudfile.kdrive.KDriveApplication

class CameraBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as KDriveApplication
        val container = app.container
        val store = container.sessionStore

        if (!store.cameraBackupEnabled.value) return Result.success()
        val treeUri = store.cameraBackupTreeUri.value ?: return Result.success()
        if (!container.deviceStorageHelper.isNetworkAllowed(store.cameraBackupRule.value)) {
            return Result.retry()
        }
        if (container.deviceStorageHelper.isLowBatteryPaused(store.batterySaverEnabled.value)) {
            return Result.retry()
        }

        val lastScan = store.getLastCameraBackupScanEpoch()
        val newUris = container.deviceStorageHelper.scanNewCameraMedia(treeUri, lastScan)
        if (newUris.isNotEmpty()) {
            container.transferScheduler.enqueueUploads(newUris, folderId = null)
        }
        store.setLastCameraBackupScanEpoch(System.currentTimeMillis())
        return Result.success()
    }
}
