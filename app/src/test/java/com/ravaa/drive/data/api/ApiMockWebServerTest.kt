package com.ravaa.drive.data.api

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Fase 5: kontrak endpoint v2 utama terhadap bentuk respons nyata server
 * Rust (dari smoke runtime AUDIT-V2), lewat MockWebServer + Retrofit asli.
 */
class ApiMockWebServerTest {

    private lateinit var server: MockWebServer
    private lateinit var authApi: AuthApi
    private lateinit var driveApi: DriveApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(GsonConverterFactory.create(lenientGson()))
            .build()
        authApi = retrofit.create(AuthApi::class.java)
        driveApi = retrofit.create(DriveApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String, code: Int = 200) = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    @Test
    fun mobileLoginParsesRealShape() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"token":"ravaa_abc123","user":{"id":"u1","email":"a@x.id","fullName":"Budi","role":"user"},"scopes":["drive","notes","tasks","photos"],"prefix":"ravaa_abc","message":"Login berhasil"}}"""))
        val res = authApi.mobileLogin(MobileLoginRequest("A@x.id", "secret", "Pixel"))
        assertTrue(res.success)
        assertEquals("ravaa_abc123", res.data?.token)
        assertEquals("Budi", res.data?.user?.fullName)
        assertEquals(listOf("drive", "notes", "tasks", "photos"), res.data?.scopes)
        val req = server.takeRequest()
        assertEquals("/api/auth/mobile-login", req.path)
        val sent = req.body.readUtf8()
        assertTrue(sent.contains("\"deviceName\":\"Pixel\""))
    }

    @Test
    fun listFilesParsesStringFileSizeAndShareMarks() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"files":[{"id":"f1","name":"photo.png","mimeType":"image/png","fileSize":"5368709120","folderId":null,"createdAt":"2027-01-01T00:00:00.000Z","shared":true,"shareTypes":["link"]}],"folders":[{"id":"d1","name":"Docs","parentId":null,"_count":{"files":3,"children":1}}],"nextCursor":null}}"""))
        val res = driveApi.listFiles(null)
        assertTrue(res.success)
        val f = res.data?.files?.first()
        assertEquals(5368709120L, f?.fileSize)
        assertEquals(true, f?.shared)
        assertEquals(3, res.data?.folders?.first()?._count?.files)
        assertEquals("/api/files?limit=100", server.takeRequest().path)
    }

    @Test
    fun sharedWithMeParsesShareMeta() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"files":[{"id":"f1","name":"doc.pdf","fileSize":"8","share":{"id":"s1","permission":"edit","createdAt":"2027-01-01T00:00:00.000Z","sharedBy":{"id":"u9","fullName":"Owner","email":"o@x.id"},"sharedWithGroupId":null}}],"folders":[]}}"""))
        val res = driveApi.shared()
        val share = res.data?.files?.first()?.share
        assertEquals("edit", share?.permission)
        assertEquals("Owner", share?.sharedBy?.fullName)
        assertEquals("/api/files/shared", server.takeRequest().path)
    }

    @Test
    fun storageStatsParsesNumericShape() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"totalFiles":2,"totalSize":2048,"storageLimit":5368709120,"storageUsed":2048,"categories":[{"key":"image","label":"Images","color":"bg-green-500","size":1024,"count":1,"percent":50}],"largest":[],"used":2048,"limit":5368709120,"count":2,"percent":0}}"""))
        val res = driveApi.storageStats()
        assertTrue(res.success)
        assertEquals(2048L, res.data?.used)
        assertEquals(5368709120L, res.data?.limit)
        assertEquals("/api/files/storage-stats", server.takeRequest().path)
    }

    @Test
    fun meParsesStringStorageUnderUser() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"user":{"id":"u1","email":"a@x.id","fullName":null,"avatarPath":null,"role":"user","storageLimit":"5368709120","storageUsed":"0"}}}"""))
        val res = authApi.me()
        assertEquals(5368709120L, res.data?.user?.storageLimit)
        assertEquals(0L, res.data?.user?.storageUsed)
    }

    @Test
    fun versionsAndRestoreUseCanonicalPath() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"current":{"id":"f1","name":"a.txt","fileSize":"8"},"versions":[{"id":"v1","fileId":"f1","fileSize":"8","mimeType":"text/plain","createdAt":"2027-01-01T00:00:00.000Z"}],"canDeleteVersions":true}}"""))
        val list = driveApi.versions("f1")
        assertEquals(8L, list.data?.versions?.first()?.fileSize)
        assertTrue(list.data?.canDeleteVersions == true)
        assertEquals("/api/files/f1/versions", server.takeRequest().path)

        server.enqueue(json("""{"success":true,"data":{"file":{"id":"f1","name":"a.txt","fileSize":"8","mimeType":"text/plain"}}}"""))
        val restored = driveApi.restoreVersion("f1", "v1")
        assertTrue(restored.success)
        assertEquals("a.txt", restored.data?.file?.name)
        assertEquals("/api/files/f1/versions/v1/restore", server.takeRequest().path)
    }

    @Test
    fun uploadConflict409SurfacesConflictName() = runBlocking {
        server.enqueue(json("""{"success":false,"error":"File already exists","conflict":{"name":"smoke.txt"}}""", 409))
        val part = MultipartBody.Part.createFormData(
            "file", "smoke.txt", "hello".toRequestBody("text/plain".toMediaType())
        )
        try {
            driveApi.upload(part)
            fail("expected HttpException 409")
        } catch (e: HttpException) {
            assertEquals(409, e.code())
            val body = e.response()?.errorBody()?.string().orEmpty()
            assertTrue(body.contains("\"conflict\""))
            assertTrue(body.contains("smoke.txt"))
        }
        assertEquals("/api/files/upload", server.takeRequest().path)
    }

    @Test
    fun uploadOverwriteSendsModeAndChunkFinalParses() = runBlocking {
        server.enqueue(json("""{"success":true,"data":{"file":{"id":"f9","name":"smoke.txt","fileSize":"7"}}}"""))
        val part = MultipartBody.Part.createFormData(
            "file", "smoke.txt", "hello2".toRequestBody("text/plain".toMediaType())
        )
        val res = driveApi.upload(part, mode = "overwrite".toRequestBody("text/plain".toMediaType()))
        assertTrue(res.success)
        assertEquals("smoke.txt", res.data?.file?.name)
        assertEquals(7L, res.data?.file?.fileSize)
        assertTrue(server.takeRequest().body.readUtf8().contains("overwrite"))

        server.enqueue(json("""{"success":true,"data":{"offset":5000,"received":5000,"file":{"id":"f10","name":"chunked.bin","fileSize":"5000"}}}"""))
        val chunkPart = MultipartBody.Part.createFormData(
            "chunk", "chunked.bin", "xyz".toRequestBody("application/octet-stream".toMediaType())
        )
        val chunkRes = driveApi.uploadChunk(
            chunkPart,
            "u1".toRequestBody("text/plain".toMediaType()),
            "1".toRequestBody("text/plain".toMediaType()),
            "2".toRequestBody("text/plain".toMediaType()),
            "chunked.bin".toRequestBody("text/plain".toMediaType())
        )
        assertEquals("chunked.bin", chunkRes.data?.file?.name)
        assertEquals(5000L, chunkRes.data?.file?.fileSize)
        assertEquals("/api/files/chunk", server.takeRequest().path)
    }
}
