package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.resources.codec.DeploymentCodec
import dev.hridaya.kubenexus.data.resources.codec.PodCodec
import dev.hridaya.kubenexus.data.resources.codec.ServiceCodec
import dev.hridaya.kubenexus.data.testing.InMemoryClusterDao
import dev.hridaya.kubenexus.data.testing.RecordingResourceBridge
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceRepositoryImplTest {

    private val testDispatcher = StandardTestDispatcher()
    private val encryptor = AesGcmKubeconfigEncryptor(AesGcmKubeconfigEncryptor.generateKey())
    private val clusterDao = InMemoryClusterDao()
    private val bridge = RecordingResourceBridge()

    private val repository = ResourceRepositoryImpl(
        clusterCalls = ClusterCallRunner(
            clusterDao,
            encryptor,
            TestDispatcherProvider(testDispatcher),
        ),
        nativeBridge = bridge,
        codecs = ResourceCodecRegistry(setOf(PodCodec, DeploymentCodec, ServiceCodec)),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    private fun givenCluster() =
        clusterDao.seed(id = CLUSTER, rawKubeconfig = encryptor.encrypt(KUBECONFIG))

    @Test
    fun `a kind without a codec is created as the form's type`() = runTest(testDispatcher) {
        givenCluster()
        val manifest = "apiVersion: batch/v1\nkind: CronJob\nmetadata:\n  name: backup\n"

        assertTrue(repository.create(CLUSTER, manifest) is Result.Error)
        repository.create(CLUSTER, manifest, ResourceKinds.CronJobs.type).getOrThrow()
        repository.checkCreate(CLUSTER, manifest, ResourceKinds.CronJobs.type).getOrThrow()
    }

    // region events and pods

    @Test
    fun `events are newest first and only of the object's API group`() = runTest(testDispatcher) {
        givenCluster()
        fun item(reason: String, apiVersion: String, at: String) =
            """{"reason":"$reason","lastTimestamp":"$at","involvedObject":{"apiVersion":"$apiVersion"}}"""
        bridge.eventsResult = Result.Success(
            """{"items":[
                ${item("Old", "v1", "2026-01-01T00:00:00Z")},
                ${item("Other", "serving.knative.dev/v1", "2026-01-03T00:00:00Z")},
                ${item("New", "v1", "2026-01-02T00:00:00Z")}]}""",
        )

        val events = repository.events(CLUSTER, ResourceKinds.Services.type, "web", "api")

        assertEquals(listOf("New", "Old"), events.getOrThrow().map { it.reason })
    }

    @Test
    fun `a cron job's pods are found through its jobs, and a failed list fails the lot`() =
        runTest(testDispatcher) {
            givenCluster()
            val cronJobs = ResourceType("batch", "v1", "cronjobs", "CronJob")
            fun item(name: String, uid: String, owner: String) =
                """{"metadata":{"name":"$name","namespace":"web","uid":"$uid",
                    "ownerReferences":[{"uid":"$owner"}]}}"""
            bridge.getResult = Result.Success("""{"metadata":{"name":"nightly","uid":"cron"}}""")
            bridge.listResults["jobs"] =
                Result.Success("""{"items":[${item("run", "job", "cron")}]}""")
            bridge.listResults["pods"] = Result.Success(
                """{"items":[${item("run-x", "p1", "job")},${item("stray", "p2", "else")}]}""",
            )

            val pods = repository.relatedPods(CLUSTER, cronJobs, "web", "nightly")
            assertEquals(listOf("run-x"), pods.getOrThrow().map { it.name })

            bridge.listResults["jobs"] = Result.Error(AppError.Network("forbidden"))
            assertTrue(repository.relatedPods(CLUSTER, cronJobs, "web", "nightly").isError)
        }

    @Test
    fun `a route's pods are those of its services, wherever they are`() = runTest(testDispatcher) {
        givenCluster()
        val routes = ResourceType("gateway.networking.k8s.io", "v1", "httproutes", "HTTPRoute")
        bridge.getResults["site"] = Result.Success(
            """{"metadata":{"uid":"route"},"spec":{"rules":[
                {"backendRefs":[{"name":"proxy","namespace":"auth"},{"name":"gone"}]},
                {"backendRefs":[{"kind":"Service","group":"","name":"proxy","namespace":"auth"}]},
                {"filters":[]}]}}""",
        )
        bridge.getResults["proxy"] = Result.Success("""{"spec":{"selector":{"app":"proxy"}}}""")
        bridge.getResults["gone"] = Result.Error(AppError.NotFound("not found"))
        bridge.listResults["pods"] =
            Result.Success("""{"items":[{"metadata":{"name":"proxy-x","namespace":"auth"}}]}""")

        val pods = repository.relatedPods(CLUSTER, routes, "web", "site")

        assertEquals(listOf("proxy-x"), pods.getOrThrow().map { it.name })
        assertTrue(bridge.calls.any { it.namespace == "auth" && it.labelSelector == "app=proxy" })

        bridge.getResults["gone"] = Result.Error(AppError.Forbidden("forbidden"))
        assertTrue(repository.relatedPods(CLUSTER, routes, "web", "site").isError)
    }

    // endregion

    // region sync and observe

    private fun TestScope.collect(
        scope: NamespaceScope = NamespaceScope.All,
        kind: ResourceKind<*, *> = ResourceKinds.Services,
    ): List<List<String>> {
        val emissions = mutableListOf<List<String>>()
        backgroundScope.launch {
            repository.observe(CLUSTER, kind as ResourceKind<KubeObjectSummary, *>, scope)
                .collect { emissions += it.map(KubeObjectSummary::name) }
        }
        runCurrent()
        return emissions
    }

    private fun event(type: String, name: String, version: String, namespace: String = "web") =
        type to """{"metadata":{"name":"$name","namespace":"$namespace","resourceVersion":"$version"}}"""

    private fun RecordingResourceBridge.emit(vararg events: Pair<String, String>, watch: Int = -1) {
        val listener = watches[if (watch < 0) watches.lastIndex else watch].listener
        events.forEach { (type, json) -> listener.onEvent(type, json) }
    }

    @Test
    fun `sync fails when no cluster is selected`() = runTest(testDispatcher) {
        val result = repository.sync(null, ResourceKinds.Services, NamespaceScope.All)

        assertTrue((result as Result.Error).error is AppError.NotFound)
        assertTrue(bridge.calls.isEmpty())
    }

    @Test
    fun `sync lists with the decrypted kubeconfig and an empty namespace for all namespaces`() =
        runTest(testDispatcher) {
            givenCluster()

            repository.sync(CLUSTER, ResourceKinds.Services, NamespaceScope.All)

            val call = bridge.calls.single()
            assertEquals(KUBECONFIG, call.kubeconfig)
            assertEquals(ResourceKinds.Services.type, call.type)
            assertEquals("", call.namespace)
        }

    @Test
    fun `observe emits the listed objects ordered by namespace then name`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.listResult = Result.Success(SERVICES_JSON)

            val emissions = collect()

            // "api" is in team-a, which sorts before web.
            assertEquals(listOf(listOf("api", "nginx")), emissions)
        }

    @Test
    fun `observe decodes the summary of a listed object`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)

        val services =
            repository.observe(CLUSTER, ResourceKinds.Services, NamespaceScope.All).first()

        val nginx = services.single { it.name == "nginx" }
        assertEquals("web", nginx.namespace)
        assertEquals("10.96.0.10", nginx.clusterIP)
        assertEquals(
            listOf(
                ServicePortDetail(
                    port = 80,
                    targetPort = 8080,
                    nodePort = null,
                    protocol = "TCP",
                    name = "http",
                ),
            ),
            nginx.ports,
        )
    }

    @Test
    fun `observe watches from the version of the list it showed`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)

        collect(NamespaceScope.Only("web"))

        val (list, watch) = bridge.calls
        assertEquals("list", list.operation)
        assertEquals("watch", watch.operation)
        assertEquals("web", watch.namespace)
        assertEquals("42", watch.resourceVersion)
        assertEquals(KUBECONFIG, watch.kubeconfig)
    }

    @Test
    fun `watch events add and remove objects`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val emissions = collect()

        bridge.emit(event("ADDED", "web-2", "43"))
        runCurrent()
        bridge.emit(event("DELETED", "nginx", "44"))
        runCurrent()

        assertEquals(
            listOf(
                listOf("api", "nginx"),
                listOf("api", "nginx", "web-2"),
                listOf("api", "web-2"),
            ),
            emissions,
        )
    }

    @Test
    fun `a modified event replaces the object's summary`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val latest = mutableListOf<ServiceSummary>()
        backgroundScope.launch {
            repository.observe(CLUSTER, ResourceKinds.Services, NamespaceScope.All)
                .collect {
                    latest.clear()
                    latest += it
                }
        }
        runCurrent()

        bridge.emit(
            "MODIFIED" to """{"metadata":{"name":"nginx","namespace":"web","resourceVersion":"43"},
                "spec":{"clusterIP":"10.96.9.9"}}""",
        )
        runCurrent()

        assertEquals(listOf("api", "nginx"), latest.map { it.name })
        assertEquals("10.96.9.9", latest.single { it.name == "nginx" }.clusterIP)
    }

    @Test
    fun `events that arrive together are published once`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val emissions = collect()

        bridge.emit(event("ADDED", "a", "43"), event("ADDED", "b", "44"))
        runCurrent()

        assertEquals(
            listOf(listOf("api", "nginx"), listOf("api", "a", "b", "nginx")),
            emissions,
        )
    }

    @Test
    fun `a watch the server closes resumes from the last version without relisting`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.listResult = Result.Success(SERVICES_JSON)
            collect()
            bridge.emit(event("ADDED", "web-2", "43"))
            bridge.emit("BOOKMARK" to """{"metadata":{"resourceVersion":"50"}}""")
            runCurrent()

            bridge.watches.last().listener.onDone()
            advanceTimeBy(2_000)
            runCurrent()

            assertEquals(listOf("list", "watch", "watch"), bridge.calls.map { it.operation })
            assertEquals("50", bridge.calls.last().resourceVersion)
        }

    @Test
    fun `a failed watch relists and shows what changed meanwhile`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val emissions = collect()

        bridge.listResult = Result.Success(
            """{"metadata":{"resourceVersion":"99"},"items":[
                {"metadata":{"name":"fresh","namespace":"web"}}]}""",
        )
        bridge.watches.last().listener.onError("too old resource version: 42")
        advanceTimeBy(2_000)
        runCurrent()

        assertEquals(listOf("list", "watch", "list", "watch"), bridge.calls.map { it.operation })
        assertEquals("99", bridge.calls.last().resourceVersion)
        assertEquals(listOf("fresh"), emissions.last())
    }

    @Test
    fun `an event that cannot be read relists`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        collect()

        bridge.watches.last().listener.onEvent("ADDED", "not json")
        advanceTimeBy(2_000)
        runCurrent()

        assertEquals(listOf("list", "watch", "list", "watch"), bridge.calls.map { it.operation })
    }

    @Test
    fun `a list that fails shows an empty list once and keeps retrying`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.listResult = Result.Error(AppError.Unknown("no route to host"))
            val emissions = collect()

            advanceTimeBy(10_000)
            runCurrent()
            assertEquals(listOf(emptyList<String>()), emissions)
            assertTrue(bridge.calls.count { it.operation == "list" } > 1)

            bridge.listResult = Result.Success(SERVICES_JSON)
            advanceTimeBy(70_000)
            runCurrent()

            assertEquals(listOf("api", "nginx"), emissions.last())
        }

    @Test
    fun `a manual sync is taken at once while the list is backing off`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.listResult = Result.Error(AppError.Unknown("no route to host"))
            val emissions = collect()
            advanceTimeBy(5_000)
            runCurrent()

            bridge.listResult = Result.Success(SERVICES_JSON)
            repository.sync(CLUSTER, ResourceKinds.Services, NamespaceScope.All)
            runCurrent()

            assertEquals(listOf("api", "nginx"), emissions.last())
            assertEquals("42", bridge.calls.last().resourceVersion)
            assertEquals("watch", bridge.calls.last().operation)
        }

    @Test
    fun `a failing watch is reported until live updates recover`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        collect()
        val issues = mutableListOf<String?>()
        backgroundScope.launch {
            repository.observeLiveIssue(CLUSTER, ResourceKinds.Services, NamespaceScope.All)
                .collect { issues += it }
        }
        runCurrent()

        bridge.listResult = Result.Error(AppError.Network("cluster unreachable"))
        bridge.watches.last().listener.onError("connection reset")
        runCurrent()
        assertEquals("connection reset", issues.last())

        bridge.listResult = Result.Success(SERVICES_JSON)
        advanceTimeBy(5_000)
        runCurrent()

        assertNull(issues.last())
    }

    @Test
    fun `stopping collection stops the watch`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val job = backgroundScope.launch {
            repository.observe(CLUSTER, ResourceKinds.Services, NamespaceScope.All).collect {}
        }
        runCurrent()
        val watch = bridge.watches.single()

        job.cancel()
        runCurrent()

        assertTrue(watch.isCancelled)
    }

    @Test
    fun `a manual sync refreshes what is being observed`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val emissions = collect()

        bridge.listResult = Result.Success(
            """{"metadata":{"resourceVersion":"77"},"items":[
                {"metadata":{"name":"only","namespace":"web"}}]}""",
        )
        repository.sync(CLUSTER, ResourceKinds.Services, NamespaceScope.All)
        runCurrent()

        assertEquals(listOf("only"), emissions.last())
        assertTrue(bridge.watches.first().isCancelled)
        assertEquals("77", bridge.calls.last().resourceVersion)
    }

    @Test
    fun `objects without a namespace are listed in default`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success("""{"items":[{"metadata":{"name":"unowned"}}]}""")

        val listed =
            repository.observe(CLUSTER, ResourceKinds.Services, NamespaceScope.Only("default"))
                .first()

        assertEquals("unowned", listed.single().name)
    }

    @Test
    fun `kinds are watched apart from each other`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)
        val services = collect()

        bridge.emit(event("ADDED", "web-2", "43"), watch = 0)
        runCurrent()
        val deployments = collect(kind = ResourceKinds.Deployments)

        assertEquals(2, services.size)
        assertEquals(listOf(listOf("api", "nginx")), deployments)
        assertEquals(
            listOf(ResourceKinds.Services.type, ResourceKinds.Deployments.type),
            bridge.watches.indices.map { index -> bridge.calls.filter { it.operation == "watch" }[index].type },
        )
    }

    @Test
    fun `sync records the time it finished`() = runTest(testDispatcher) {
        givenCluster()
        assertEquals(null, repository.observeLastSynced(CLUSTER, ResourceKinds.Pods).first())

        repository.sync(CLUSTER, ResourceKinds.Pods, NamespaceScope.All)

        assertNotNull(repository.observeLastSynced(CLUSTER, ResourceKinds.Pods).first())
    }

    @Test
    fun `a failed sync reports the sanitized error and records no sync time`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.listResult =
                Result.Error(AppError.Unknown("services denied: token: secret-token-12345 rejected"))

            val result = repository.sync(CLUSTER, ResourceKinds.Services, NamespaceScope.All)

            val error = (result as Result.Error).error
            assertTrue(error is AppError.Network)
            assertEquals("services denied: token: [REDACTED] rejected", error.message)
            assertEquals(
                null,
                repository.observeLastSynced(CLUSTER, ResourceKinds.Services).first(),
            )
        }

    // endregion

    // region list, describe and delete

    @Test
    fun `list asks only for objects with all the labels`() = runTest(testDispatcher) {
        givenCluster()
        bridge.listResult = Result.Success(SERVICES_JSON)

        val result = repository.list(
            CLUSTER,
            ResourceKinds.Services,
            NamespaceScope.Only("web"),
            matchLabels = mapOf("app" to "nginx", "tier" to "frontend"),
        )

        assertEquals(listOf("nginx", "api"), (result as Result.Success).data.map { it.name })
        assertEquals("app=nginx,tier=frontend", bridge.calls.single().labelSelector)
    }

    @Test
    fun `describe decodes the object and attaches its events`() = runTest(testDispatcher) {
        givenCluster()
        bridge.getResult = Result.Success("""{"metadata":{"name":"nginx"}}""")
        bridge.eventsResult =
            Result.Success("""{"items":[{"type":"Warning","reason":"SyncFailed","message":"boom","count":2}]}""")

        val details = repository.describe(CLUSTER, ResourceKinds.Deployments, "web", "nginx")
            .getOrThrow()

        assertEquals("nginx", details.name)
        assertEquals("SyncFailed", details.events.orEmpty().single().reason)
        val events = bridge.calls.single { it.operation == "events" }
        assertEquals("web", events.namespace)
        assertEquals("nginx", events.name)
    }

    @Test
    fun `an object deleted since it was listed is said to be gone`() = runTest(testDispatcher) {
        givenCluster()
        bridge.getResult = Result.Error(AppError.NotFound("getting /v1, Resource=pods: not found"))

        val error = repository.describe(CLUSTER, ResourceKinds.Pods, "web", "nginx").exceptionOrNull()

        assertEquals(AppError.NotFound("Pod \"nginx\" is no longer on the cluster."), error)
    }

    @Test
    fun `a service without a selector has no pods and lists none`() = runTest(testDispatcher) {
        givenCluster()
        bridge.getResult = Result.Success("""{"metadata":{"name":"nginx"},"spec":{}}""")

        val pods = repository.relatedPods(CLUSTER, ResourceKinds.Services.type, "web", "nginx")

        assertTrue(pods.getOrThrow().isEmpty())
        assertTrue(bridge.calls.none { it.operation == "list" })
    }

    @Test
    fun `a service is described without its events, which its screen asks for`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.getResult = Result.Success(SERVICE_JSON)

            repository.describe(CLUSTER, ResourceKinds.Services, "web", "nginx").getOrThrow()

            assertTrue(bridge.calls.none { it.operation == "events" })
        }

    @Test
    fun `describe survives events failing to load and says so`() = runTest(testDispatcher) {
        givenCluster()
        bridge.getResult = Result.Success("""{"metadata":{"name":"nginx"}}""")
        bridge.eventsResult = Result.Error(AppError.Unknown("events are forbidden"))

        val details = repository.describe(CLUSTER, ResourceKinds.Deployments, "web", "nginx")
            .getOrThrow()

        assertNull(details.events)
    }

    @Test
    fun `delete removes the object from the cluster`() = runTest(testDispatcher) {
        givenCluster()

        val result = repository.delete(CLUSTER, ResourceKinds.Services, "web", "nginx")

        assertEquals(Result.Success(Unit), result)
        val call = bridge.calls.single()
        assertEquals("delete", call.operation)
        assertEquals("web", call.namespace)
        assertEquals("nginx", call.name)
    }

    @Test
    fun `a failed delete is reported`() = runTest(testDispatcher) {
        givenCluster()
        bridge.deleteResult = Result.Error(AppError.Unknown("forbidden"))

        val result = repository.delete(CLUSTER, ResourceKinds.Services, "web", "nginx")

        assertTrue(result is Result.Error)
    }

    // endregion

    // region create

    @Test
    fun `create sends each document of a manifest to the type it declares`() =
        runTest(testDispatcher) {
            givenCluster()

            val result = repository.create(CLUSTER, "$DEPLOYMENT_MANIFEST\n---\n$SERVICE_MANIFEST")

            assertEquals(Result.Success(Unit), result)
            val creates = bridge.calls.filter { it.operation == "create" }
            assertEquals(
                listOf(ResourceKinds.Deployments.type, ResourceKinds.Services.type),
                creates.map { it.type },
            )
            assertEquals(listOf(DEPLOYMENT_MANIFEST, SERVICE_MANIFEST), creates.map { it.manifest })
            assertEquals(KUBECONFIG, creates.first().kubeconfig)
        }

    @Test
    fun `create rejects a kind the app does not model without calling the cluster`() =
        runTest(testDispatcher) {
            givenCluster()

            val result =
                repository.create(CLUSTER, "apiVersion: v1\nkind: Secret\nmetadata:\n  name: db")

            assertTrue((result as Result.Error).error is AppError.Validation)
            assertTrue(bridge.calls.isEmpty())
        }

    @Test
    fun `create accepts a custom resource only as the type it was given`() =
        runTest(testDispatcher) {
            givenCluster()
            val widgets = ResourceType("acme.io", "v1", "widgets", "Widget")
            val manifest = "apiVersion: acme.io/v1\nkind: Widget\nmetadata:\n  name: w"

            assertEquals(Result.Success(Unit), repository.create(CLUSTER, manifest, widgets))
            assertEquals(widgets, bridge.calls.single().type)

            val other = repository.create(CLUSTER, manifest.replace("Widget", "Gadget"), widgets)
            assertTrue((other as Result.Error).error is AppError.Validation)
        }

    @Test
    fun `create stops at the first document that fails`() = runTest(testDispatcher) {
        givenCluster()
        bridge.createResults = listOf(Result.Error(AppError.Unknown("deployments are forbidden")))

        val result = repository.create(CLUSTER, "$DEPLOYMENT_MANIFEST\n---\n$SERVICE_MANIFEST")

        assertEquals(Result.Error(AppError.Network("deployments are forbidden")), result)
        assertEquals(1, bridge.calls.count { it.operation == "create" })
    }

    @Test
    fun `checking a manifest reports the first refusal and creates nothing`() =
        runTest(testDispatcher) {
            givenCluster()
            val manifest = "$DEPLOYMENT_MANIFEST\n---\n$SERVICE_MANIFEST"

            assertEquals(Result.Success(Unit), repository.checkCreate(CLUSTER, manifest))
            assertEquals(listOf("check", "check"), bridge.calls.map { it.operation })

            bridge.calls.clear()
            bridge.checkResult = Result.Error(AppError.Validation("unknown field"))
            assertEquals(bridge.checkResult, repository.checkCreate(CLUSTER, manifest))
            assertEquals(listOf("check"), bridge.calls.map { it.operation })
        }

    @Test
    fun `create fails when the cluster id is unknown`() = runTest(testDispatcher) {
        val result = repository.create("missing", SERVICE_MANIFEST)

        assertTrue((result as Result.Error).error is AppError.NotFound)
    }

    @Test
    fun `bridge exceptions become network errors`() = runTest(testDispatcher) {
        givenCluster()
        bridge.errorToThrow = RuntimeException("connection reset by peer")

        val result = repository.create(CLUSTER, SERVICE_MANIFEST)

        assertEquals(Result.Error(AppError.Network("connection reset by peer")), result)
    }

    // A canceled call (the screen closed, or a newer refresh replaced it) is not a failure:
    // it must reach the caller as cancellation, not be logged and returned as an error.
    @Test
    fun `cancellation propagates instead of being reported as a failed request`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.errorToThrow = CancellationException("screen closed")

            val thrown = runCatching {
                repository.sync(
                    CLUSTER,
                    ResourceKinds.Pods,
                    NamespaceScope.All,
                )
            }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
        }

    // endregion

    private companion object {
        const val CLUSTER = "c-1"

        val KUBECONFIG = """
            apiVersion: v1
            kind: Config
            current-context: minikube
            users:
            - name: minikube
              user:
                token: secret-token-12345
        """.trimIndent()

        const val SERVICE_JSON = """
            {"metadata":{"name":"nginx","namespace":"web","creationTimestamp":"2026-03-01T10:00:00Z"},
             "spec":{"type":"ClusterIP","clusterIP":"10.96.0.10",
                     "ports":[{"name":"http","port":80,"targetPort":8080,"protocol":"TCP"}]}}
        """

        const val SERVICES_JSON = """
            {"metadata":{"resourceVersion":"42"},"items":[
              $SERVICE_JSON,
              {"metadata":{"name":"api","namespace":"team-a"},
               "spec":{"type":"NodePort","clusterIP":"10.96.0.11","ports":[{"port":8080,"targetPort":"http","nodePort":31000}]}}
            ]}
        """

        val DEPLOYMENT_MANIFEST = """
            apiVersion: apps/v1
            kind: Deployment
            metadata:
              name: nginx
              namespace: web
        """.trimIndent()

        val SERVICE_MANIFEST = """
            apiVersion: v1
            kind: Service
            metadata:
              name: nginx
              namespace: web
        """.trimIndent()
    }
}
