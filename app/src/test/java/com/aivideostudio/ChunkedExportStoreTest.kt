package com.aivideostudio

import java.io.File
import java.nio.file.Files
import java.util.Base64
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChunkedExportStoreTest {
    private lateinit var directory: File
    private lateinit var store: ChunkedExportStore

    @Before fun setUp() {
        directory = Files.createTempDirectory("chunk-export-test").toFile()
        store = ChunkedExportStore(directory, 1024L)
    }

    @After fun tearDown() {
        store.abortActive()
        directory.deleteRecursively()
    }

    @Test fun writesMultipleChunksAndFinalizesExactBytes() {
        val id = store.begin("clip.mp4", 11L)!!
        assertTrue(store.append(id, Base64.getEncoder().encodeToString("hello".toByteArray())))
        assertTrue(store.append(id, Base64.getEncoder().encodeToString(" world".toByteArray())))
        val result = store.finish(id)
        assertNotNull(result)
        assertEquals("clip.mp4", result!!.second)
        assertEquals("hello world", result.first.readText())
        assertFalse(store.isActive())
    }

    @Test fun rejectsWrongWorkIdWithoutCorruptingCurrentFile() {
        val id = store.begin("clip.mp4", 5L)!!
        assertFalse(store.append("not-the-id", Base64.getEncoder().encodeToString("hello".toByteArray())))
        assertTrue(store.append(id, Base64.getEncoder().encodeToString("hello".toByteArray())))
        assertEquals("hello", store.finish(id)!!.first.readText())
    }

    @Test fun wrongFinishIdDoesNotAbortActiveExport() {
        val id = store.begin("clip.mp4", 5L)!!
        assertNull(store.finish("not-the-id"))
        assertTrue(store.isActive())
        assertTrue(store.append(id, Base64.getEncoder().encodeToString("hello".toByteArray())))
        assertEquals("hello", store.finish(id)!!.first.readText())
    }

    @Test fun onlyOneChunkedExportCanBeActiveAtATime() {
        val first = store.begin("first.mp4", 5L)!!
        assertNull(store.begin("second.mp4", 5L))
        assertTrue(store.append(first, Base64.getEncoder().encodeToString("hello".toByteArray())))
        assertEquals("hello", store.finish(first)!!.first.readText())
    }

    @Test fun malformedChunkAbortsAndRemovesPartialFile() {
        val id = store.begin("broken.mp4", 5L)!!
        assertFalse(store.append(id, "not-base64!"))
        assertFalse(store.isActive())
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test fun stalePartialFilesAreCleanedWithoutDeletingRecentOnes() {
        val stale = File(directory, "old.part").apply { writeText("old"); setLastModified(1_000L) }
        val recent = File(directory, "recent.part").apply { writeText("new"); setLastModified(3_000L) }
        store.cleanupStaleParts(2_000L)
        assertFalse(stale.exists())
        assertTrue(recent.exists())
    }

    @Test fun rejectsOversizedAndZeroByteRequests() {
        assertNull(store.begin("zero.mp4", 0L))
        assertNull(store.begin("large.mp4", 1025L))
        assertFalse(store.isActive())
    }

    @Test fun incompleteAndOverflowingWritesDeletePartialFiles() {
        val incomplete = store.begin("incomplete.mp4", 8L)!!
        assertTrue(store.append(incomplete, Base64.getEncoder().encodeToString("short".toByteArray())))
        assertNull(store.finish(incomplete))
        assertFalse(store.isActive())
        val overflow = store.begin("overflow.mp4", 2L)!!
        assertFalse(store.append(overflow, Base64.getEncoder().encodeToString("too long".toByteArray())))
        assertFalse(store.isActive())
        assertTrue(directory.listFiles().orEmpty().isEmpty())
    }

    @Test fun sanitizesNamesAndAbortsOnlyMatchingId() {
        val id = store.begin("../../bad:name.mp4", 1L)!!
        store.abort("wrong-id")
        assertTrue(store.isActive())
        assertTrue(store.append(id, Base64.getEncoder().encodeToString(byteArrayOf(7))))
        val result = store.finish(id)!!
        assertEquals("bad_name.mp4", result.second)
    }
}
