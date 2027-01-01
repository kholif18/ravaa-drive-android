package com.ravaa.drive.presentation.upload

/**
 * Perencanaan chunk upload 2 MB (murni, bisa di-unit-test tanpa Android).
 * Resume: offset byte dari server (`GET /api/files/chunk`) → indeks chunk
 * pertama yang belum terkirim penuh; stream dilewati sejauh offset itu.
 */
object ChunkPlanner {
    const val CHUNK_SIZE: Long = 2L * 1024 * 1024

    fun totalChunks(size: Long, chunkSize: Long = CHUNK_SIZE): Int {
        if (size <= 0L) return 1
        return ((size + chunkSize - 1) / chunkSize).toInt().coerceAtLeast(1)
    }

    /** Indeks chunk awal untuk resume dari [offset] server. */
    fun startIndex(offset: Long, totalChunks: Int, chunkSize: Long = CHUNK_SIZE): Int {
        if (offset <= 0L || totalChunks <= 0) return 0
        return (offset / chunkSize).toInt().coerceIn(0, totalChunks - 1)
    }

    /** Ukuran chunk pada [index] untuk file [size] (chunk terakhir boleh pendek). */
    fun chunkLength(size: Long, index: Int, chunkSize: Long = CHUNK_SIZE): Long {
        val start = index * chunkSize
        if (start >= size) return 0L
        return minOf(chunkSize, size - start)
    }
}
