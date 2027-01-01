package com.ravaa.drive.testfakes

import com.ravaa.drive.data.api.ApiResponse
import com.ravaa.drive.data.api.ChunkReceipt
import com.ravaa.drive.data.api.ChunkStatus
import com.ravaa.drive.data.api.DriveApi
import com.ravaa.drive.data.api.DriveData
import com.ravaa.drive.data.api.DriveFile
import com.ravaa.drive.data.api.DriveFolder
import com.ravaa.drive.data.api.DriveListResponse
import com.ravaa.drive.data.api.FileDetail
import com.ravaa.drive.data.api.FileVersion
import com.ravaa.drive.data.api.ShareResult
import com.ravaa.drive.data.api.StorageStats
import com.ravaa.drive.data.api.UploadResult
import com.ravaa.drive.data.api.VersionList
import com.ravaa.drive.data.sync.OnlineStatusProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/** Provider online yang bisa di-toggle dari test. */
class FakeOnline(initial: Boolean = true) : OnlineStatusProvider {
    private val state = MutableStateFlow(initial)
    var online: Boolean
        get() = state.value
        set(v) { state.value = v }

    override fun isOnlineNow(): Boolean = state.value
    override val isOnline: Flow<Boolean> = state
}

/**
 * DriveApi palsu di memori: state server dapat diubah test, semua panggilan
 * tulis direkam berurutan, dan kegagalan bisa disuntikkan.
 */
class FakeDriveApi : DriveApi {
    val files = linkedMapOf<String, DriveFile>()
    val folders = linkedMapOf<String, DriveFolder>()
    val contents = mutableMapOf<String, ByteArray>()
    val calls = mutableListOf<String>()

    /** Bila true, updateFile berikutnya melempar IOException (sekali). */
    var failNextUpdate: Boolean = false

    /** Bila true, raw() melempar IOException (uji cache preview Viewer). */
    var failRaw: Boolean = false

    fun seedFile(f: DriveFile, content: ByteArray = byteArrayOf()) {
        files[f.id] = f
        contents[f.id] = content
    }

    private fun nameOf(body: Map<String, Any>): String? = body["name"] as? String

    override suspend fun listFiles(folderId: String?, limit: Int, cursor: String?): DriveListResponse {
        val fs = files.values.filter { it.folderId == folderId && !it.isTrashed }
        val ds = folders.values.filter { it.parentId == folderId }
        return DriveListResponse(true, DriveData(fs.toList(), ds.toList()), null)
    }

    override suspend fun photos(): DriveListResponse = DriveListResponse(true, DriveData(files.values.toList()), null)
    override suspend fun recent(): DriveListResponse = DriveListResponse(true, DriveData(files.values.toList()), null)
    override suspend fun starred(): DriveListResponse =
        DriveListResponse(true, DriveData(files.values.filter { it.isStarred }), null)
    override suspend fun shared(): DriveListResponse = DriveListResponse(true, DriveData(emptyList(), emptyList()), null)
    override suspend fun trash(): DriveListResponse =
        DriveListResponse(true, DriveData(files.values.filter { it.isTrashed }), null)

    override suspend fun storageStats(): ApiResponse<StorageStats> =
        ApiResponse(true, StorageStats(totalFiles = files.size))

    override suspend fun search(q: String): DriveListResponse {
        val fs = files.values.filter { it.name.contains(q, ignoreCase = true) }
        val ds = folders.values.filter { it.name.contains(q, ignoreCase = true) }
        return DriveListResponse(true, DriveData(fs, ds), null)
    }

    override suspend fun getFile(id: String): ApiResponse<FileDetail> {
        val f = files[id]
        return if (f != null) ApiResponse(true, FileDetail(f, canEdit = true))
        else ApiResponse(false, null, "File not found")
    }

    override suspend fun download(id: String): ResponseBody =
        (contents[id] ?: byteArrayOf()).toResponseBody("application/octet-stream".toMediaType())

    override suspend fun raw(id: String): ResponseBody {
        if (failRaw) throw IOException("simulated raw failure")
        return (contents[id] ?: byteArrayOf()).toResponseBody("application/octet-stream".toMediaType())
    }

    override suspend fun thumb(id: String): ResponseBody =
        byteArrayOf(1, 2, 3).toResponseBody("image/png".toMediaType())

    override suspend fun upload(file: MultipartBody.Part, folderId: RequestBody?, mode: RequestBody?): ApiResponse<UploadResult> {
        calls.add("upload")
        return ApiResponse(true, UploadResult())
    }

    override suspend fun chunkStatus(fileId: String): ApiResponse<ChunkStatus> = ApiResponse(true, ChunkStatus(0))
    override suspend fun uploadChunk(
        chunk: MultipartBody.Part, fileId: RequestBody, chunkIndex: RequestBody,
        totalChunks: RequestBody, fileName: RequestBody, folderId: RequestBody?
    ): ApiResponse<ChunkReceipt> = ApiResponse(true, ChunkReceipt())

    override suspend fun updateFile(id: String, body: Map<String, Any>): ApiResponse<DriveFile> {
        calls.add("updateFile:$id:${body.keys.joinToString(",")}")
        if (failNextUpdate) {
            failNextUpdate = false
            throw IOException("simulated failure")
        }
        val cur = files[id] ?: return ApiResponse(false, null, "File not found")
        val updated = cur.copy(
            name = nameOf(body) ?: cur.name,
            isStarred = (body["isStarred"] as? Boolean) ?: cur.isStarred,
            isTrashed = (body["isTrashed"] as? Boolean) ?: cur.isTrashed
        )
        files[id] = updated
        return ApiResponse(true, updated)
    }

    override suspend fun deleteFile(id: String): ApiResponse<Map<String, String>> {
        calls.add("deleteFile:$id")
        files.remove(id)
        return ApiResponse(true)
    }

    override suspend fun bulkMove(body: Map<String, Any?>): ApiResponse<Map<String, String>> {
        calls.add("bulkMove")
        return ApiResponse(true)
    }

    override suspend fun copyItems(body: Map<String, Any>): ApiResponse<Map<String, String>> {
        calls.add("copy")
        return ApiResponse(true)
    }

    override suspend fun versions(id: String): ApiResponse<VersionList> =
        ApiResponse(true, VersionList(versions = listOf(FileVersion(id = "v1", fileId = id))))

    override suspend fun restoreVersion(id: String, versionId: String): ApiResponse<FileDetail> {
        calls.add("restoreVersion:$id/$versionId")
        return ApiResponse(true, FileDetail(files[id]))
    }

    override suspend fun shareLink(body: Map<String, String>): ApiResponse<ShareResult> {
        calls.add("share")
        return ApiResponse(true, ShareResult())
    }

    override suspend fun createFolder(body: Map<String, String?>): ApiResponse<DriveFolder> {
        val id = "d${folders.size + 1}"
        val f = DriveFolder(id, body["name"] ?: "folder", body["parentId"])
        folders[id] = f
        calls.add("createFolder:$id")
        return ApiResponse(true, f)
    }

    override suspend fun renameFolder(id: String, body: Map<String, String>): ApiResponse<DriveFolder> {
        calls.add("renameFolder:$id:${body["name"]}")
        val cur = folders[id]?.copy(name = body["name"] ?: folders[id]?.name ?: "")
        if (cur != null) folders[id] = cur
        return ApiResponse(cur != null, cur, if (cur == null) "Folder not found" else null)
    }

    override suspend fun deleteFolder(id: String): ApiResponse<Map<String, String>> {
        calls.add("deleteFolder:$id")
        folders.remove(id)
        return ApiResponse(true)
    }

    override suspend fun trashBulk(body: Map<String, Any>): ApiResponse<Map<String, String>> {
        calls.add("trashBulk:$body")
        @Suppress("UNCHECKED_CAST")
        val ids = (body["ids"] as? List<String>).orEmpty()
        when (body["action"]) {
            "restore" -> ids.forEach { id -> files[id]?.let { files[id] = it.copy(isTrashed = false) } }
            "delete" -> ids.forEach { files.remove(it); folders.remove(it) }
        }
        return ApiResponse(true)
    }
}
