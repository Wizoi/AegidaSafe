package com.aegida.app

import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.TestListenableWorkerBuilder
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * The app's HiltWorkerFactory (what AegidaApp gives WorkManager) can build the daily check: the annotation processor for @HiltWorker
 * ran and its assisted factory is in the graph. Without it WorkManager cannot start the worker and the daily check silently never runs
 * (AGP 9 / KSP2 upgrade, findings #203).
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class DailyCheckWorkerFactoryTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Test fun theHiltWorkerFactoryCreatesTheDailyCheckWorker() {
        hilt.inject()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val worker = TestListenableWorkerBuilder<DailyCheckWorker>(context).setWorkerFactory(workerFactory).build()
        assertTrue(worker is DailyCheckWorker)
    }
}
