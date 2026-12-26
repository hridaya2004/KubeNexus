package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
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
    fun `a pod is one container, named and labelled like it`() {
        assertEquals(
            """
            apiVersion: v1
            kind: Pod
            metadata:
              name: nginx
              namespace: default
              labels:
                app: nginx
            spec:
              containers:
                - name: nginx
                  image: nginx:1.27

            """.trimIndent(),
            startDraft(ResourceKinds.Pods.type).named("nginx").fill("nginx:1.27").manifest(),
        )
    }

    @Test
    fun `a deployment selects the pods it makes, whatever YAML would make of its name`() {
        assertEquals(
            """
            apiVersion: apps/v1
            kind: Deployment
            metadata:
              name: "yes"
              namespace: "123"
              labels:
                app: "yes"
            spec:
              replicas: 1
              selector:
                matchLabels:
                  app: "yes"
              template:
                metadata:
                  labels:
                    app: "yes"
                spec:
                  containers:
                    - name: "yes"
                      image: nginx

            """.trimIndent(),
            startDraft(ResourceKinds.Deployments.type).named("yes").inNamespace("123")
                .fill("nginx").manifest(),
        )
    }

    @Test
    fun `a service asks which pods to send traffic to, and on which ports`() {
        assertEquals(
            """
            apiVersion: v1
            kind: Service
            metadata:
              name: web
              namespace: default
              labels:
                app: web
            spec:
              selector:
                app: my_app
              ports:
                - port: 80
                  targetPort: 8080
              type: ClusterIP

            """.trimIndent(),
            startDraft(ResourceKinds.Services.type).named("web").fill("my_app", "80", "8080").manifest(),
        )
    }

    @Test
    fun `a selector must be a label value and a port a port`() {
        val service = startDraft(ResourceKinds.Services.type).named("web")
        val (app, port) = service.questions

        listOf("MyApp", "web.v2", "42-web").forEach {
            assertEquals(it, emptyMap<String, String>(), service.fill(it, "80", "8080").validate())
        }
        assertEquals(setOf(app.field), service.fill("-web", "80", "8080").validate().keys)
        assertEquals(
            mapOf(port.field to "Port must be between 1 and 65535"),
            service.fill("web", "65536", "8080").validate(),
        )
        assertEquals(
            setOf("name", "namespace"),
            service.named("Web").inNamespace("").fill("web", "80", "8080").validate().keys,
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
        assertEquals(mapOf(port.field to "Port must be a whole number"), draft.validate())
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
    fun `every built-in kind of the generic form has a starter`() {
        val kinds = ResourceKinds.run {
            listOf(
                Pods, Deployments, Services, ReplicaSets, StatefulSets, DaemonSets, Jobs, CronJobs, Ingresses,
                PersistentVolumeClaims, Namespaces,
            )
        }

        assertEquals(emptyList<Any>(), kinds.filterNot { startDraft(it.type).hasStarter })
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

    private fun schema(
        vararg fields: Pair<String, SchemaNode>,
        required: Set<String> = fields.map { it.first }.toSet(),
    ) = SchemaNode(SchemaType.OBJECT, required = required, fields = { mapOf(*fields) })

    private val text = SchemaNode(SchemaType.TEXT)

    @Test
    fun `a kind without a starter asks for what its schema requires`() {
        val spec = schema(
            "issuer" to schema("name" to text, "group" to text, required = setOf("name")),
            "hosts" to SchemaNode(SchemaType.LIST, items = { text }),
            "port" to SchemaNode(SchemaType.INTEGER_OR_TEXT),
            "ratio" to SchemaNode(SchemaType.NUMBER),
            "policy" to SchemaNode(SchemaType.TEXT, choices = listOf("Only")),
            "enabled" to SchemaNode(SchemaType.BOOLEAN),
            "extra" to SchemaNode(SchemaType.ANY),
        )
        val draft = startDraft(ResourceType("acme.io", "v1", "widgets", "Widget"))
            .named("w")
            .withRequired(schema("metadata" to text, "status" to text, "spec" to spec, required = setOf("metadata")))

        assertEquals(
            listOf("spec/hosts/0", "spec/issuer/name", "spec/port", "spec/ratio"),
            draft.questions.map { it.field },
        )
        assertEquals(
            mapOf(
                "enabled" to false,
                "hosts" to listOf("a.com"),
                "issuer" to mapOf("name" to "ca"),
                "policy" to "Only",
                "port" to 80L,
                "ratio" to 0.5,
            ),
            draft.fill("a.com", "ca", "80", "0.5").root["spec"],
        )
        assertEquals("w", draft.name)
    }

    @Test
    fun `a fraction is kept as typed until it is one`() {
        val spec = schema("ratio" to SchemaNode(SchemaType.NUMBER))
        val draft = startDraft(ResourceType("acme.io", "v1", "widgets", "Widget"))
            .named("w").withRequired(schema("spec" to spec))
        val ratio = draft.questions.single()

        assertEquals("1.", draft.fill("1.").answerTo(ratio))
        assertEquals(mapOf(ratio.field to "Must be a number"), draft.fill("1.").validate())
        assertEquals(emptyMap<String, String>(), draft.fill("1.5").validate())
    }

    @Test
    fun `a list that requires itself comes to an end`() {
        lateinit var node: SchemaNode
        node = SchemaNode(
            SchemaType.OBJECT,
            required = setOf("children"),
            fields = { mapOf("children" to SchemaNode(SchemaType.LIST, items = { node })) },
        )

        val draft = startDraft(ResourceType("acme.io", "v1", "trees", "Tree"))
            .withRequired(schema("spec" to node))

        assertEquals(emptyList<Question>(), draft.questions)
    }
}
