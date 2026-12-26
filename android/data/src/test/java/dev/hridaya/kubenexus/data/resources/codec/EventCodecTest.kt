package dev.hridaya.kubenexus.data.resources.codec

import org.junit.Assert.assertEquals
import org.junit.Test

class EventCodecTest {

    @Test
    fun `an event is listed under the object it is about, and followed under its own name`() {
        val event = EventCodec.decodeObject(
            """
            {
              "metadata": {"name": "web.18a", "namespace": "shop", "creationTimestamp": "2026-01-01T00:00:00Z"},
              "involvedObject": {"apiVersion": "apps/v1", "kind": "Deployment", "name": "web"},
              "type": "Warning", "reason": "BackOff", "count": 4,
              "lastTimestamp": "2026-01-01T00:01:00Z"
            }
            """,
        )

        assertEquals("shop/web.18a", event.key)
        assertEquals("web", event.summary.name)
        assertEquals("apps", event.summary.involvedGroup)
        assertEquals("Deployment", event.summary.event.involvedKind)
        assertEquals(1_767_225_660_000, event.summary.creationTimestampMillis)
    }
}
