package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManifestDraftTest {

    private fun ManifestDraft.fill(vararg answers: String) =
        questions.zip(answers).fold(this) { draft, (question, text) -> draft.answer(question, text) }

    @Test
    fun `a cron job asks for its schedule and image and repeats its name`() {
        val draft = startDraft(ResourceKinds.CronJobs.type)

        assertEquals(listOf("schedule", "image"), draft.questions.map { it.path.last() })
        assertEquals(
            """
            apiVersion: batch/v1
            kind: CronJob
            metadata:
              name: backup
              namespace: team-a
              labels:
                app: backup
            spec:
              schedule: "0 3 * * *"
              jobTemplate:
                spec:
                  template:
                    metadata:
                      labels:
                        app: backup
                    spec:
                      containers:
                        - name: backup
                          image: "busybox:1"
                      restartPolicy: Never

            """.trimIndent().replace("\"busybox:1\"", "busybox:1"),
            draft.named("backup").inNamespace("team-a").fill("0 3 * * *", "busybox:1").manifest(),
        )
    }

    @Test
    fun `every blank is required, and nothing else`() {
        val draft = startDraft(ResourceKinds.Ingresses.type)

        assertEquals(emptyMap<String, String>(), draft.validate(requireAll = false))
        assertEquals(
            draft.questions.map { it.field }.toSet() + "name",
            draft.validate().keys,
        )
        assertEquals(
            emptyMap<String, String>(),
            draft.named("web").fill("example.com", "web", "80").validate(),
        )
    }

    @Test
    fun `text where a number is due is kept and reported`() {
        val draft = startDraft(ResourceKinds.Ingresses.type).named("web").fill("a.com", "web", "http")
        val port = draft.questions.last()

        assertEquals("http", draft.answerTo(port))
        assertEquals(mapOf(port.field to "Must be a whole number"), draft.validate())
    }

    @Test
    fun `a name changed by hand no longer follows the object's`() {
        val label = listOf("metadata", "labels", "app")
        val draft = startDraft(ResourceKinds.Jobs.type).named("one")
        val renamed = draft.copy(root = draft.root.with(label, "mine")).named("two")

        assertEquals("two", renamed.name)
        assertEquals("mine", renamed.root.leaves().toMap()[label])
        assertEquals("two", renamed.root.leaves().toMap()[listOf("spec", "template", "metadata", "labels", "app")])
    }

    @Test
    fun `a removed field is no longer asked for`() {
        val draft = startDraft(ResourceKinds.Jobs.type).named("one")
        val emptied = draft.copy(root = draft.root + ("spec" to emptyMap<String, Any?>()))

        assertNull(emptied.answerTo(draft.questions.single()))
        assertEquals(emptyMap<String, String>(), emptied.validate())
    }

    @Test
    fun `a cluster-scoped kind has no namespace, and one without a starter still opens`() {
        assertEquals(
            emptyMap<String, String>(),
            startDraft(ResourceKinds.Namespaces.type).named("team-a").validate(),
        )
        val widget = startDraft(ResourceType("acme.io", "v1", "widgets", "Widget"))
        assertEquals(emptyList<Question>(), widget.questions)
        assertEquals(setOf("name"), widget.validate().keys)
    }
}
