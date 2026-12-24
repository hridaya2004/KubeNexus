package dev.hridaya.kubenexus.presentation.argocd.applications

import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerInfoSheetTest {

    private val server = ArgoCdServer("https://10.0.0.5:30443")

    @Test
    fun `the hidden address is not given away elsewhere`() {
        assertEquals("Argo CD single sign-on", signInName("https://10.0.0.5:30443/api/dex", server).english)
        assertEquals("id.example.com", signInName("https://id.example.com", server).english)
        assertEquals("Local account", signInName(null, server).english)
        assertEquals("dial tcp •••:30443: refused", withoutHost("dial tcp 10.0.0.5:30443: refused", server))
    }

    @Test
    fun `a fingerprint breaks between bytes`() {
        val lines = fingerprintLines(List(32) { "AB" }.joinToString(":")).lines()

        assertEquals(List(4) { List(8) { "AB" }.joinToString(":") }, lines)
    }
}
