package com.ravaa.drive.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bentuk respons nyata server Rust v2 (serialize.rs) — angka besar sebagai string. */
class GsonFactoryTest {
    private val gson = lenientGson()

    @Test
    fun fileSizeStringParsesToLong() {
        val json = """{"success":true,"data":{"files":[{
            "id":"f1","name":"big.iso","fileSize":"5368709120","isStarred":true
        }],"folders":[]}}"""
        val res = gson.fromJson(json, DriveListResponse::class.java)
        assertTrue(res.success)
        assertEquals(5368709120L, res.data?.files?.first()?.fileSize)
        assertTrue(res.data?.files?.first()?.isStarred == true)
    }

    @Test
    fun numericFileSizeStillParses() {
        val json = """{"success":true,"data":{"files":[{"id":"f1","name":"a.txt","fileSize":123}]}}"""
        val res = gson.fromJson(json, DriveListResponse::class.java)
        assertEquals(123L, res.data?.files?.first()?.fileSize)
    }

    @Test
    fun sharedMetadataAndCountParse() {
        val json = """{"success":true,"data":{
            "files":[{"id":"f1","name":"doc.pdf","fileSize":"42",
              "share":{"id":"s1","permission":"edit","sharedBy":{"id":"u1","fullName":"Budi","email":"b@x.id"}}}],
            "folders":[{"id":"d1","name":"Shared Folder","_count":{"files":7,"children":0},
              "share":{"id":"s2","permission":"view","sharedBy":{"id":"u2","email":"a@x.id"}}}]
        }}"""
        val res = gson.fromJson(json, DriveListResponse::class.java)
        val f = res.data?.files?.first()
        assertEquals("edit", f?.share?.permission)
        assertEquals("Budi", f?.share?.sharedBy?.fullName)
        val d = res.data?.folders?.first()
        assertEquals(7, d?._count?.files)
        assertEquals("view", d?.share?.permission)
        assertEquals("a@x.id", d?.share?.sharedBy?.email)
    }

    @Test
    fun shareMarksParse() {
        val json = """{"id":"f1","name":"x","shared":true,"shareTypes":["link","user"]}"""
        val f = gson.fromJson(json, DriveFile::class.java)
        assertEquals(true, f.shared)
        assertEquals(listOf("link", "user"), f.shareTypes)
    }

    @Test
    fun meDataStorageStringParses() {
        val json = """{"success":true,"data":{"user":{
            "id":"u1","email":"a@x.id","storageLimit":"5368709120","storageUsed":"1024"}}}"""
        val type = object : com.google.gson.reflect.TypeToken<ApiResponse<MeData>>() {}.type
        val res = gson.fromJson<ApiResponse<MeData>>(json, type)
        assertEquals(5368709120L, res.data?.user?.storageLimit)
        assertEquals(1024L, res.data?.user?.storageUsed)
    }

    @Test
    fun versionFileSizeStringParses() {
        val json = """{"versions":[{"id":"v1","fileId":"f1","fileSize":"999"}]}"""
        val vl = gson.fromJson(json, VersionList::class.java)
        assertEquals(999L, vl.versions.first().fileSize)
    }

    @Test
    fun emptyAndDecimalStringsBecomeZeroOrTruncated() {
        val json = """{"id":"f1","name":"x","fileSize":""}"""
        assertEquals(0L, gson.fromJson(json, DriveFile::class.java).fileSize)
        val json2 = """{"id":"f1","name":"x","fileSize":"12.9"}"""
        assertEquals(12L, gson.fromJson(json2, DriveFile::class.java).fileSize)
    }
}
