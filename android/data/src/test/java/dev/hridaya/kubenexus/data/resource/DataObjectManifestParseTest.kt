package dev.hridaya.kubenexus.data.resource

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.DataEntryDraft
import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.util.DataObjectManifests
import org.junit.Assert.assertEquals
import org.junit.Test

class DataObjectManifestParseTest {

    @Test
    fun `a value holding a document separator does not split the manifest`() {
        val draft = DataObjectDraft(
            namespace = "default",
            name = "app",
            entries = listOf(DataEntryDraft("config.yaml", "a: 1\n---\nb: 2\n")),
        )

        val parsed =
            ManifestParser.parse(DataObjectManifests.create(ResourceKinds.ConfigMaps, draft))

        val documents = (parsed as Result.Success).data
        assertEquals(1, documents.size)
        assertEquals("ConfigMap", documents.single().kind)
        assertEquals("app", documents.single().name)
    }
}
