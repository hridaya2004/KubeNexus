package dev.hridaya.kubenexus.data.resources

import org.junit.Assert.assertEquals
import org.junit.Test

class PodReferencesTest {

    private fun references(spec: String) = podReferences("""{"spec":$spec}""", namespace = "web")
        .map { "${it.type.kind} ${it.namespace}/${it.name}" }

    @Test
    fun `finds what each kind sends traffic to or acts on`() {
        val specs = mapOf(
            // HTTPRoute, whose backends are Services unless they say otherwise.
            """{"parentRefs":[{"kind":"Gateway","name":"edge"}],"rules":[{"backendRefs":[
                {"name":"api"},{"group":"","kind":"Service","name":"proxy","namespace":"auth"}]}]}""" to
                    listOf("Service web/api", "Service auth/proxy"),
            // Ingress
            """{"defaultBackend":{"service":{"name":"fallback","port":{"number":80}}},"rules":[{"http":{
                "paths":[{"path":"/","backend":{"service":{"name":"api","port":{"name":"http"}}}}]}}]}""" to
                    listOf("Service web/fallback", "Service web/api"),
            // Traefik IngressRoute
            """{"routes":[{"kind":"Rule","services":[{"name":"api","port":80}]}]}""" to
                    listOf("Service web/api"),
            // KEDA ScaledObject and the like
            """{"scaleTargetRef":{"apiVersion":"apps/v1","kind":"Deployment","name":"worker"}}""" to
                    listOf("Deployment web/worker"),
        )

        for ((spec, expected) in specs) assertEquals(spec, expected, references(spec))
    }

    @Test
    fun `a reference is listed once, and one to another group's kind not at all`() {
        assertEquals(
            listOf("Service web/api"),
            references("""{"rules":[{"backendRefs":[{"name":"api"}]},{"backendRefs":[{"name":"api"}]}]}"""),
        )
        assertEquals(
            emptyList<String>(),
            references(
                """{"a":{"apiVersion":"serving.knative.dev/v1","kind":"Service","name":"x"},
                    "backendRefs":[{"group":"example.com","kind":"Bucket","name":"y"}],
                    "containers":[{"name":"app"}],"services":["plain-text"]}""",
            ),
        )
    }

    @Test
    fun `an object without a spec refers to nothing`() {
        assertEquals(emptyList<PodReference>(), podReferences("""{"data":{"a":"b"}}""", "web"))
    }
}
