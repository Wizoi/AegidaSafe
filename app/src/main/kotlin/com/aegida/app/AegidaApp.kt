package com.aegida.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.aegida.platform.notify.NotificationPoster
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AegidaApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifications: NotificationPoster
    @Inject lateinit var calls: com.aegida.platform.snapshot.CallWatch

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifications.ensureChannels()
        calls.start() // notes when calls start and end, for sign-in requests (docs/scenarios/sign-in-requests.md)
        DailyCheckWorker.schedule(this)
    }
}
