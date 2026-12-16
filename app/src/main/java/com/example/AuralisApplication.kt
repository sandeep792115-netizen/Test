package com.example

import android.app.Application
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.audio.AudioDeviceMonitor
import com.example.audio.DspController
import com.example.audio.PlaybackStateHolder
import com.example.data.db.AuralisDatabase
import com.example.data.library.MediaScanner
import com.example.data.prefs.SettingsRepository
import com.example.data.repository.AuralisRepository

class AppContainer(context: Context) {
    val database = AuralisDatabase.build(context)
    val settingsRepository = SettingsRepository(context)
    val mediaScanner = MediaScanner(context)
    val repository = AuralisRepository(context, database.dao(), settingsRepository, mediaScanner)
    val dspController = DspController()
    val deviceMonitor = AudioDeviceMonitor(context)
    val playbackHolder = PlaybackStateHolder(context, repository, dspController)

    fun enqueueBackgroundScan(context: Context) {
        val req = OneTimeWorkRequestBuilder<LibraryScanWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "auralis_library_scan",
            ExistingWorkPolicy.REPLACE,
            req
        )
    }
}

class LibraryScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AuralisApplication ?: return Result.success()
        app.container.repository.refreshLibrary()
        return Result.success()
    }
}

class AuralisApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
