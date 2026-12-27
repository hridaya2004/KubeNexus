package dev.hridaya.kubenexus.presentation.common

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class MetricFormattersTest {

    private val locale = Locale.getDefault()

    @Before
    fun setUp() = Locale.setDefault(Locale.US)

    @After
    fun tearDown() = Locale.setDefault(locale)

    @Test
    fun `decimals show only when they say something`() {
        assertEquals("8 core", formatCores(8.0))
        assertEquals("4.5 core", formatCores(4.5))
        assertEquals("4.56 core", formatCores(4.56))
        assertEquals("711m", formatCores(0.711))
        assertEquals("23 GiB", formatBytes(23L * GIB))
        assertEquals("8.5 GiB", formatBytes(17L * GIB / 2))
    }

    private companion object {
        const val GIB = 1024L * 1024 * 1024
    }
}
