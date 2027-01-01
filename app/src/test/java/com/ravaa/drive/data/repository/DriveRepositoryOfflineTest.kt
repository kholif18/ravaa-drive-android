package com.ravaa.drive.data.repository

import android.app.Application
import androidx.room.Room
import com.ravaa.drive.data.api.DriveFile
import com.ravaa.drive.data.api.DriveFolder
import com.ravaa.drive.data.db.AppDatabase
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

/**
 * Fase 4: Room cache + outbox offline + sync FIFO terhadap FakeDriveApi.
 * Plain Application (bukan RavaaApp Hilt) agar tidak butuh graph Hilt.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DriveRepositoryOfflineTest {

    private lateinit var db: AppDatabase
    private lateinit var api: FakeDriveApi
    private lateinit var online: FakeOnline
    private lateinit var repo: DriveRepository

    @Before
    fun setUp() {
        val ctx = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        api = FakeDriveApi()
        online = FakeOnline(initial = true)
        repo = DriveRepository(api, db, online)
        api.seedFile(
            DriveFile(id = "f1", name = "alpha.txt", mimeType = "text/plain", fileSize = 10L, folderId = null),
            "0123456789".toByteArray()
        )
        api.seedFile(DriveFile(id = "f2", name = "beta.txt", mimeType = "text/plain", fileSize = 5L, folderId = null))
        api.folders["d1"] = DriveFolder(id = "d1", name = "Docs", parentId = null)
    }

    private fun names(items: List<Any>): List<String> = items.mapNotNull {
        (it as? DriveFile)?.name ?: (it as? DriveFolder)?.name
    }

    @Test
    fun pullCachesMetadata_andCacheReadableOffline() = runBlocking {
        repo.pullFolder(null)

        val onlineNames = names(repo.itemsIn(null).first())
        assertEquals(listOf("Docs", "alpha.txt", "beta.txt"), onlineNames)

        // Offline: Room tetap jadi sumber baca (folder dulu, lalu file).
        online.online = false
        assertEquals(onlineNames, names(repo.itemsIn(null).first()))
        assertTrue(names(repo.recent().first()).contains("alpha.txt"))
    }

    @Test
    fun offlineWritesAreOptimistic_andQueuedFifo() = runBlocking {
        repo.pullFolder(null)
        online.online = false

        repo.rename("f1", "renamed.txt", "file")
        repo.setStarred("f1", true)
        repo.trash("f2", "file")

        // Optimistic cache
        val root = repo.itemsIn(null).first()
        assertTrue(names(root).contains("renamed.txt"))
        assertTrue(root.filterIsInstance<DriveFile>().none { it.id == "f2" })
        assertTrue(root.filterIsInstance<DriveFile>().first { it.id == "f1" }.isStarred)

        // Outbox FIFO utuh (belum ada yang terkirim)
        assertEquals(3, repo.pendingCount.first())
        assertEquals(listOf("RENAME", "STAR", "TRASH"), db.outbox().all().map { it.op })
        // Server belum tersentuh sama sekali selama offline.
        assertEquals("alpha.txt", api.files["f1"]?.name)
    }

    @Test
    fun syncFlushesOutboxFifoWhenBackOnline() = runBlocking {
        repo.pullFolder(null)
        online.online = false
        repo.rename("f1", "renamed.txt", "file")
        repo.setStarred("f1", true)
        repo.trash("f2", "file")
        api.calls.clear()

        online.online = true
        repo.sync()

        // Urutan replay = urutan antrean
        val updateCalls = api.calls.filter { it.startsWith("updateFile") }
        assertEquals(
            listOf(
                "updateFile:f1:name",
                "updateFile:f1:isStarred",
                "updateFile:f2:isTrashed"
            ),
            updateCalls
        )
        assertEquals(0, repo.pendingCount.first())
        assertEquals("renamed.txt", api.files["f1"]?.name)
        assertTrue(api.files["f1"]?.isStarred == true)
        assertTrue(api.files["f2"]?.isTrashed == true)
    }

    @Test
    fun syncStopsAtFirstFailure_andResumesLater() = runBlocking {
        repo.pullFolder(null)
        online.online = false
        repo.rename("f1", "renamed.txt", "file")
        repo.setStarred("f1", true)

        online.online = true
        api.failNextUpdate = true
        repo.sync()

        // Berhenti di op pertama yang gagal — urutan & sisa antrean terjaga.
        assertEquals(2, repo.pendingCount.first())
        assertEquals("alpha.txt", api.files["f1"]?.name)

        repo.sync()
        assertEquals(0, repo.pendingCount.first())
        assertEquals("renamed.txt", api.files["f1"]?.name)
        assertTrue(api.files["f1"]?.isStarred == true)
    }

    @Test
    fun pullDoesNotDropPendingOps() = runBlocking {
        repo.pullFolder(null)
        online.online = false
        repo.rename("f1", "renamed.txt", "file")
        assertEquals(1, repo.pendingCount.first())

        // Pull dari server (nama lama) menimpa cache, tapi outbox TIDAK hilang.
        online.online = true
        repo.pullFolder(null)
        assertTrue(names(repo.itemsIn(null).first()).contains("alpha.txt"))
        assertEquals(1, repo.pendingCount.first())

        // Sync berikutnya tetap mengirim rename yang tertunda.
        repo.sync()
        assertEquals(0, repo.pendingCount.first())
        assertEquals("renamed.txt", api.files["f1"]?.name)
        assertTrue(names(repo.itemsIn(null).first()).contains("renamed.txt"))
    }

    @Test
    fun pullPrunesStaleCacheEntries() = runBlocking {
        repo.pullFolder(null)
        assertTrue(names(repo.itemsIn(null).first()).contains("beta.txt"))

        // Berkas dihapus dari server (tempat lain) → pull lengkap memangkas cache.
        api.files.remove("f2")
        repo.pullFolder(null)
        assertEquals(listOf("Docs", "alpha.txt"), names(repo.itemsIn(null).first()))
    }

    @Test
    fun nestedFolderVisibleFromCacheInParent() = runBlocking {
        api.folders["d2"] = DriveFolder(id = "d2", name = "Arsip", parentId = "d1")
        api.seedFile(DriveFile(id = "f3", name = "inner.txt", folderId = "d1"))
        repo.pullFolder(null)
        repo.pullFolder("d1")

        online.online = false
        assertEquals(listOf("Arsip", "inner.txt"), names(repo.itemsIn("d1").first()))
    }

    @Test
    fun searchOfflineUsesCache() = runBlocking {
        repo.pullFolder(null)
        online.online = false
        val found = repo.searchOffline("alp").first()
        assertEquals(listOf("alpha.txt"), names(found))
    }
}
