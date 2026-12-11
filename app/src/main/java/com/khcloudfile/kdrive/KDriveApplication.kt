package com.khcloudfile.kdrive

import android.app.Application
import com.khcloudfile.kdrive.di.KDriveContainer

class KDriveApplication : Application() {
    val container: KDriveContainer by lazy { KDriveContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.messagesRepository
        container.storageRepository
        container.tdLibManager.start()
    }
}
