package com.ravaa.drive.presentation.upload

import org.junit.Assert.assertEquals
import org.junit.Test

/** Fase 4: perencanaan chunk 2 MB + resume dari offset server. */
class ChunkPlannerTest {
    private val mb2 = 2L * 1024 * 1024

    @Test
    fun totalChunksExactMultiples() {
        assertEquals(1, ChunkPlanner.totalChunks(mb2))
        assertEquals(2, ChunkPlanner.totalChunks(2 * mb2))
        assertEquals(3, ChunkPlanner.totalChunks(2 * mb2 + 1))
        assertEquals(1, ChunkPlanner.totalChunks(1))
        assertEquals(1, ChunkPlanner.totalChunks(0))
    }

    @Test
    fun startIndexFromOffset() {
        assertEquals(0, ChunkPlanner.startIndex(0, 3))
        assertEquals(0, ChunkPlanner.startIndex(mb2 - 1, 3))
        assertEquals(1, ChunkPlanner.startIndex(mb2, 3))
        // Offset di tengah chunk: mulai ulang chunk itu (server men-truncate).
        assertEquals(1, ChunkPlanner.startIndex(mb2 + 100, 3))
        assertEquals(2, ChunkPlanner.startIndex(2 * mb2, 3))
        // Offset melewati akhir: dijepit ke chunk terakhir.
        assertEquals(2, ChunkPlanner.startIndex(99 * mb2, 3))
    }

    @Test
    fun chunkLengths() {
        val size = 2 * mb2 + 10
        assertEquals(mb2, ChunkPlanner.chunkLength(size, 0))
        assertEquals(mb2, ChunkPlanner.chunkLength(size, 1))
        assertEquals(10L, ChunkPlanner.chunkLength(size, 2))
        assertEquals(0L, ChunkPlanner.chunkLength(size, 3))
    }
}
