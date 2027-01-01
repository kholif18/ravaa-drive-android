package com.ravaa.drive.presentation.viewer

import android.app.Application
import android.os.Looper
import coil.ImageLoader
import com.ravaa.drive.data.api.DriveFile
import com.ravaa.drive.data.datastore.TokenDataStore
import com.ravaa.drive.testfakes.FakeDriveApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * Fase 4: cache preview Viewer — unduh sekali ke cacheDir/preview, pakai
 * ulang berkas yang sama, dan partial download dibuang saat gagal.
 * Sifat best-effort (OS bisa membersihkan cacheDir) adalah desainnya.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ViewerCacheTest {

    private lateinit var api: FakeDriveApi
    private lateinit var vm: ViewerViewModel
    private lateinit var cacheDir: File

    @Before
    fun setUp() {
        val ctx = RuntimeEnvironment.getApplication()
        cacheDir = File(ctx.cacheDir, "preview")
        cacheDir.deleteRecursively()
        api = FakeDriveApi()
        api.seedFile(
            DriveFile(id = "f1", name = "photo.png", mimeType = "image/png"),
            "PNGDATA-v1".toByteArray()
        )
        vm = ViewerViewModel(
            api = api,
            ds = TokenDataStore(ctx),
            baseUrl = "http://localhost:2714/",
            imageLoader = ImageLoader.Builder(ctx).build(),
            ctx = ctx
        )
    }

    private fun awaitDone(): ViewerState {
        repeat(60) {
            ShadowLooper.idleMainLooper()
            val s = vm.state.value
            if (s is ViewerState.Ready || s is ViewerState.Error || s is ViewerState.External) return s
            Thread.sleep(100)
        }
        throw AssertionError("state tidak mencapai Ready/Error: ${vm.state.value}")
    }

    @Test
    fun firstOpenDownloadsToPreviewCache() {
        vm.load("f1", "photo.png", "image/png")
        val s = awaitDone() as ViewerState.Ready
        assertEquals("PNGDATA-v1", s.file.readText())
        assertEquals(cacheDir, s.file.parentFile)
        assertEquals("f1_photo.png", s.file.name)
    }

    @Test
    fun secondOpenReusesCacheFile() {
        vm.load("f1", "photo.png", "image/png")
        val first = (awaitDone() as ViewerState.Ready).file

        // Server berubah, tapi cache yang ada dipakai ulang (best-effort).
        api.contents["f1"] = "PNGDATA-v2".toByteArray()
        vm.load("f1", "photo.png", "image/png")
        val second = (awaitDone() as ViewerState.Ready).file

        assertEquals(first.absolutePath, second.absolutePath)
        assertEquals("PNGDATA-v1", second.readText())
    }

    @Test
    fun failedDownloadLeavesNoPartialFile() {
        api.failRaw = true
        vm.load("f1", "photo.png", "image/png")
        val s = awaitDone()
        assertTrue(s is ViewerState.Error)
        // Partial dibuang: tidak ada berkas preview untuk f1.
        val leftovers = cacheDir.listFiles()?.filter { it.name.startsWith("f1_") }.orEmpty()
        assertTrue(leftovers.isEmpty())
        // Looper referensi: state dibaca dari main thread.
        assertTrue(Looper.getMainLooper() != null)
    }
}
