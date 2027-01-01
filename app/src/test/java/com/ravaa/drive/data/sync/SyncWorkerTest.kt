package com.ravaa.drive.data.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.ravaa.drive.data.api.DriveFile
import com.ravaa.drive.data.db.AppDatabase
import com.ravaa.drive.data.repository.DriveRepository
import com.ravaa.drive.testfakes.FakeDriveApi
import com.ravaa.drive.testfakes.FakeOnline
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Fase 4: SyncWorker — flush sukses, retry pada attempt awal, periodik terjadwal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SyncWorkerTest {

    private lateinit var ctx: Context
    private lateinit var db: AppDatabase
    private lateinit var api: FakeDriveApi
    private lateinit var online: FakeOnline
    private lateinit var repo: DriveRepository

    private val factory = object : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters
        ): ListenableWorker = SyncWorker(appContext, workerParameters, repo)
    }

    @Before
    fun setUp() {
        ctx = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        api = FakeDriveApi()
        online = FakeOnline(initial = true)
        repo = DriveRepository(api, db, online)
        api.seedFile(DriveFile(id = "f1", name = "alpha.txt", mimeType = "text/plain", fileSize = 3L))
    }

    private fun brokenRepo(): DriveRepository {
        // Provider yang selalu melempar → repo.sync() gagal total → doWork catch.
        val throwing = object : OnlineStatusProvider {
            override fun isOnlineNow(): Boolean = throw java.io.IOException("simulated sync failure")
            override val isOnline: kotlinx.coroutines.flow.Flow<Boolean>
                get() = throw java.io.IOException("simulated sync failure")
        }
        val freshDb = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return DriveRepository(api, freshDb, throwing)
    }

    @Test
    fun doWorkFlushesOutboxAndSucceeds() = runBlocking {
        repo.pullFolder(null)
        online.online = false
        repo.rename("f1", "renamed.txt", "file")
        assertEquals(1, repo.pendingCount.first())
        online.online = true

        val worker = TestListenableWorkerBuilder<SyncWorker>(ctx)
            .setWorkerFactory(factory)
            .build()
        val result = worker.startWork().get()

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(0, repo.pendingCount.first())
        assertEquals("renamed.txt", api.files["f1"]?.name)
    }

    @Test
    fun doWorkRetriesEarlyAttemptsThenFails() {
        val brokenFactory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = SyncWorker(appContext, workerParameters, brokenRepo())
        }
        val retryWorker = TestListenableWorkerBuilder<SyncWorker>(ctx)
            .setWorkerFactory(brokenFactory)
            .setRunAttemptCount(0)
            .build()
        assertTrue(retryWorker.startWork().get() is ListenableWorker.Result.Retry)

        val failWorker = TestListenableWorkerBuilder<SyncWorker>(ctx)
            .setWorkerFactory(brokenFactory)
            .setRunAttemptCount(3)
            .build()
        assertTrue(failWorker.startWork().get() is ListenableWorker.Result.Failure)
    }

    @Test
    fun periodicWorkIsScheduledWithNetworkConstraintTag() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            ctx,
            Configuration.Builder().setWorkerFactory(factory).build()
        )
        SyncWorker.schedulePeriodic(ctx)
        val infos = WorkManager.getInstance(ctx)
            .getWorkInfosByTag(SyncWorker.PERIODIC_TAG)
            .get()
        assertEquals(1, infos.size)
        assertTrue(infos.first().tags.contains(SyncWorker.PERIODIC_TAG))
    }
}
