package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerAddressTest {

    @Test
    fun `the usual port is left out and any other is kept`() {
        assertEquals(ServerAddress("192.168.2.5", null), serverAddress("https://192.168.2.5:6443"))
        assertEquals(ServerAddress("192.168.2.5", null), serverAddress("192.168.2.5:6443"))
        assertEquals(ServerAddress("10.0.2.2", 16443), serverAddress("https://10.0.2.2:16443"))
        assertEquals(ServerAddress("k8s.example.com", 443), serverAddress("https://k8s.example.com"))
        assertEquals(ServerAddress("fd00::1", null), serverAddress("https://[fd00::1]:6443"))
    }

    @Test
    fun `only an address is called an IP`() {
        assertEquals("IP", english(serverAddress("https://192.168.2.5:6443").label))
        assertEquals("IP", english(serverAddress("https://[fd00::1]:6443").label))
        assertEquals("Host", english(serverAddress("https://k8s.example.com:6443").label))
    }

    @Test
    fun `a server that cannot be read is shown as it is`() {
        assertEquals(ServerAddress("https://my_host:6443", null), serverAddress("https://my_host:6443"))
    }
}
