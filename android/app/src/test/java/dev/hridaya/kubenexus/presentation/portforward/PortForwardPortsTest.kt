package dev.hridaya.kubenexus.presentation.portforward

import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortForwardPortsTest {

    @Test
    fun `default local port is remote plus 2000 and skips taken ports`() {
        assertEquals(10080, defaultLocalPort(8080))
        assertEquals(10082, defaultLocalPort(8080, setOf(10080, 10081)))
    }

    @Test
    fun `default local port is raised to the first unprivileged port`() {
        assertEquals(2080, defaultLocalPort(80))
    }

    @Test
    fun `default local port is null when every port above the start is taken`() {
        assertEquals(65535, defaultLocalPort(63535 + 1999, setOf(65534)))
        assertNull(defaultLocalPort(65000, (63000..65535).toSet()))
    }

    @Test
    fun `local port validation covers empty, text, range and taken`() {
        assertEquals("Enter a local port", validateLocalPort(" ", emptySet())?.english)
        assertEquals("Port must be a whole number", validateLocalPort("80a", emptySet())?.english)
        assertEquals("Port must be between 1024 and 65535", validateLocalPort("1023", emptySet())?.english)
        assertEquals("Port must be between 1024 and 65535", validateLocalPort("65536", emptySet())?.english)
        assertEquals("Port 8080 is already forwarded", validateLocalPort("8080", setOf(8080))?.english)
        assertNull(validateLocalPort("8080", setOf(9090)))
    }
}
