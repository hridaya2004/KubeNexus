package dev.hridaya.kubenexus.presentation.common.share

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogExporterTest {

    @Test
    fun `safeFileName keeps export files flat and named`() {
        assertEquals("nginx-7d9c-abc.log", LogExporter.safeFileName("nginx-7d9c-abc.log"))
        assertEquals("etc-passwd.log", LogExporter.safeFileName("../../etc/passwd.log"))
        assertEquals("hidden", LogExporter.safeFileName(".hidden"))
        assertEquals("logs.log", LogExporter.safeFileName("///"))
        assertEquals(120, LogExporter.safeFileName("a".repeat(300)).length)
    }

    @Test
    fun `pruneExports deletes only exports older than an hour`() {
        val dir = kotlin.io.path.createTempDirectory("kn-logs").toFile()
        try {
            val now = 10_000_000_000L
            val old = File(dir, "old.log")
                .apply {
                    writeText("x")
                    setLastModified(now - 2 * 60 * 60 * 1000L)
                }
            val recent = File(dir, "recent.log")
                .apply {
                    writeText("y")
                    setLastModified(now - 60 * 1000L)
                }

            LogExporter.pruneExports(dir, now)

            assertFalse(old.exists())
            assertTrue(recent.exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
