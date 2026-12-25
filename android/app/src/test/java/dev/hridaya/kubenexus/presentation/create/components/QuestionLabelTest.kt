package dev.hridaya.kubenexus.presentation.create.components

import dev.hridaya.kubenexus.domain.create.Question
import dev.hridaya.kubenexus.domain.explore.SchemaType
import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionLabelTest {

    private fun labels(vararg paths: String): List<String> {
        val questions = paths.map { Question(it.split("/"), SchemaType.TEXT) }
        return questions.map { questionLabel(it, questions) }
    }

    @Test
    fun `a question is named by its field, with its owner where that is unclear`() {
        assertEquals(
            listOf("Image", "Port number", "Issuer ref name", "Dns names"),
            labels(
                "spec/containers/0/image",
                "spec/port/number",
                "spec/issuerRef/name",
                "spec/dnsNames/0",
            ),
        )
        assertEquals(
            listOf("Selector app", "Port", "Target port"),
            labels("spec/selector/app", "spec/ports/0/port", "spec/ports/0/targetPort"),
        )
        assertEquals(
            listOf("Client key", "Server key"),
            labels("spec/client/key", "spec/server/key"),
        )
    }
}
