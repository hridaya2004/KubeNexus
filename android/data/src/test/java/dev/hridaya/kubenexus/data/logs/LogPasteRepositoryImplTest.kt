package dev.hridaya.kubenexus.data.logs

import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.domain.logs.LogPasteSettings
import dev.hridaya.kubenexus.domain.logs.PasteApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogPasteRepositoryImplTest {

    private fun request(provider: LogPasteProvider) =
        LogPasteRepositoryImpl.request(provider, "line one\nline two")

    @Test
    fun `there is always one server chosen from the list`() {
        val mine = LogPasteProvider("paste.example.com", PasteApi.PINNWAND)

        assertEquals(LogPasteProvider.DEFAULT, LogPasteSettings.of(emptyList(), null).selected)
        assertEquals(LogPasteProvider.DEFAULT, LogPasteSettings.of(emptyList(), mine).selected)
        assertEquals(mine, LogPasteSettings.of(listOf(mine), LogPasteProvider.DEFAULT).selected)
        assertEquals(mine, LogPasteRepositoryImpl.decode(LogPasteRepositoryImpl.encode(mine)))
        assertNull(LogPasteRepositoryImpl.decode("garbage"))
    }

    @Test
    fun `only hosts usable over https can be added`() {
        assertEquals(
            "paste.example.com:8443",
            LogPasteProvider.custom(" https://Paste.example.com:8443/ ", PasteApi.DPASTE)?.host,
        )
        for (input in listOf(
            "http://paste.example.com",
            "paste.example.com/api",
            "a,b.com",
            "host",
            "",
        )) {
            assertNull(input, LogPasteProvider.custom(input, PasteApi.DPASTE))
        }
    }

    @Test
    fun `dpaste takes a form with its expires field in seconds`() {
        val request = request(LogPasteProvider.DEFAULT)

        assertTrue(request.body.contains("expires=604800"))
        assertTrue(request.body.contains("content=line+one%0Aline+two"))
        assertEquals("https://dpaste.org/AbCd", request.linkOf("https://dpaste.org/AbCd\n"))
    }

    @Test
    fun `bpaste takes json and answers with a link`() {
        val request = request(LogPasteProvider("paste.example.org", PasteApi.PINNWAND))

        assertEquals(
            """{"expiry":"1week","files":[{"lexer":"text","content":"line one\nline two"}]}""",
            request.body,
        )
        assertEquals(
            "https://paste.example.org/XYZ",
            request.linkOf(
                """{"link":"https://paste.example.org/XYZ","removal":"https://paste.example.org/remove/1"}""",
            ),
        )
    }

    @Test
    fun `rustbin takes the log as a file with its expiry in seconds`() {
        val request = request(LogPasteProvider("paste.example.net", PasteApi.RUSTBIN))
        val boundary = request.contentType.substringAfter("boundary=")

        assertEquals("https://paste.example.net/", request.url)
        assertTrue(request.body.contains("name=\"expires_in\"\r\n\r\n604800\r\n"))
        assertTrue(request.body.contains("\r\n\r\nline one\nline two\r\n--$boundary--"))
    }

    @Test
    fun `wastebin takes json and answers with a path`() {
        val request = request(LogPasteProvider("paste.example.net", PasteApi.WASTEBIN))

        assertEquals("""{"text":"line one\nline two","expires":604800}""", request.body)
        assertEquals(
            "https://paste.example.net/AbC",
            request.linkOf("""{"path":"/AbC","owner":"token"}"""),
        )
        assertNull(request.linkOf("""{"path":"@elsewhere.example"}"""))
    }

    @Test
    fun `a server is told apart by what it answers`() {
        fun apiOf(status: Int, body: String, dpaste: Int, front: String = "") =
            LogPasteRepositoryImpl.apiOf(status to body, { dpaste }, { front })

        assertEquals(PasteApi.PINNWAND, apiOf(200, """{"text":"Text"}""", 404))
        assertEquals(PasteApi.DPASTE, apiOf(404, "", 405))
        assertEquals(PasteApi.DPASTE, apiOf(200, "<html></html>", 405))
        assertEquals(PasteApi.RUSTBIN, apiOf(404, "", 404, "rustbin — minimalist pastebin"))
        val wastebin = """<meta name="generator" content="wastebin 3.0.0">"""
        assertEquals(PasteApi.WASTEBIN, apiOf(404, "", 404, wastebin))
        assertNull(apiOf(404, "", 200))
    }
}
