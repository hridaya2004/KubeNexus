package dev.hridaya.kubenexus.domain.resources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceGraphTest {

    private val objects = mutableMapOf<ResourceType, MutableList<KubeObjectSummary>>()

    private fun given(
        kind: ResourceKind<*, *>,
        name: String,
        links: ObjectLinks = ObjectLinks(),
        namespace: String = "shop",
    ) {
        objects.getOrPut(kind.type) { mutableListOf() } +=
            GenericObjectSummary("${namespace}_$name", name, namespace, null, links)
    }

    private fun owned(uid: String, vararg owners: String) =
        ObjectLinks(uid = uid, ownerUids = owners.toList())

    private fun uses(kind: ResourceKind<*, *>, name: String) =
        ObjectLinks(uses = setOf(ObjectReference(kind.type, name)))

    private fun edges(): Set<Pair<String, String>> = groupConnected(objects)
        .flatMap { it.edges }
        .map { it.from.short() to it.to.short() }
        .toSet()

    /** `apps/v1/deployments/shop/web` as `deployments/web`. */
    private fun String.short() = split('/').let { "${it[it.size - 3]}/${it.last()}" }

    @Test
    fun `an owner points to what it owns, whatever the kinds`() {
        val rollouts = ResourceKinds.generic(
            ResourceType("argoproj.io", "v1alpha1", "rollouts", "Rollout"),
        )
        given(rollouts, "web", owned("1"))
        given(ResourceKinds.ReplicaSets, "web-a", owned("2", "1"))
        given(ResourceKinds.Pods, "web-a-x", owned("3", "2"))

        assertEquals(
            setOf("rollouts/web" to "replicasets/web-a", "replicasets/web-a" to "pods/web-a-x"),
            edges(),
        )
    }

    @Test
    fun `a service points to the pods that carry every label it selects`() {
        given(
            ResourceKinds.Services,
            "web",
            ObjectLinks(selector = mapOf("app" to "web", "tier" to "ui")),
        )
        given(
            ResourceKinds.Pods,
            "match",
            ObjectLinks(labels = mapOf("app" to "web", "tier" to "ui", "x" to "y")),
        )
        given(ResourceKinds.Pods, "partial", ObjectLinks(labels = mapOf("app" to "web")))

        assertEquals(setOf("services/web" to "pods/match"), edges())
    }

    @Test
    fun `a service without a selector selects nothing`() {
        given(ResourceKinds.Services, "external")
        given(ResourceKinds.Pods, "web", ObjectLinks(labels = mapOf("app" to "web")))

        assertEquals(emptySet<Any>(), edges())
        assertEquals(2, groupConnected(objects).size)
    }

    @Test
    fun `an ingress points to its services`() {
        given(ResourceKinds.Ingresses, "web", ObjectLinks(backends = setOf("ui", "api")))
        given(ResourceKinds.Services, "ui")
        given(ResourceKinds.Services, "api")

        assertEquals(
            setOf("ingresses/web" to "services/ui", "ingresses/web" to "services/api"),
            edges(),
        )
    }

    @Test
    fun `configuration and storage point to the pod that uses them`() {
        val kinds = listOf(
            ResourceKinds.ConfigMaps,
            ResourceKinds.Secrets,
            ResourceKinds.PersistentVolumeClaims,
        )
        kinds.forEach { given(it, "data") }
        given(
            ResourceKinds.Pods,
            "db",
            ObjectLinks(uses = kinds.map { ObjectReference(it.type, "data") }.toSet()),
        )

        assertEquals(kinds.map { "${it.type.plural}/data" to "pods/db" }.toSet(), edges())
    }

    @Test
    fun `references to objects that are not listed are left out`() {
        given(ResourceKinds.Pods, "web", uses(ResourceKinds.Secrets, "hidden").copy(ownerUids = listOf("gone")))
        given(ResourceKinds.Ingresses, "web", ObjectLinks(backends = setOf("gone")))

        val groups = groupConnected(objects)

        assertEquals(2, groups.size)
        assertTrue(groups.all { it.nodes.size == 1 && it.edges.isEmpty() })
    }

    @Test
    fun `a name is only looked up in the namespace it was written in`() {
        given(ResourceKinds.Pods, "web", uses(ResourceKinds.ConfigMaps, "settings"))
        given(ResourceKinds.ConfigMaps, "settings", namespace = "other")

        assertEquals(emptySet<Any>(), edges())
    }

    @Test
    fun `the certificate every pod mounts does not join them`() {
        given(ResourceKinds.ConfigMaps, "kube-root-ca.crt")
        given(ResourceKinds.Pods, "a", uses(ResourceKinds.ConfigMaps, "kube-root-ca.crt"))
        given(ResourceKinds.Pods, "b", uses(ResourceKinds.ConfigMaps, "kube-root-ca.crt"))

        assertEquals(3, groupConnected(objects).size)
    }

    @Test
    fun `owners in a circle, or owning themselves, still form one group`() {
        given(ResourceKinds.Jobs, "a", owned("1", "2"))
        given(ResourceKinds.Jobs, "b", owned("2", "1"))
        given(ResourceKinds.Jobs, "self", owned("3", "3"))

        val groups = groupConnected(objects)

        assertEquals(listOf(2, 1), groups.map { it.nodes.size })
        assertEquals(setOf("jobs/a" to "jobs/b", "jobs/b" to "jobs/a"), edges())
    }

    @Test
    fun `groups are named after their main workload and the largest comes first`() {
        given(ResourceKinds.ConfigMaps, "alone")
        given(ResourceKinds.Services, "a-web", ObjectLinks(selector = mapOf("app" to "web")))
        given(ResourceKinds.Pods, "web-x", owned("3", "2").copy(labels = mapOf("app" to "web")))
        given(ResourceKinds.ReplicaSets, "web-a", owned("2", "1"))
        given(ResourceKinds.Deployments, "web", owned("1"))

        val groups = groupConnected(objects)

        assertEquals(listOf("web", "alone"), groups.map { it.main.summary.name })
        assertEquals(ResourceKinds.Deployments.type, groups.first().main.type)
        assertEquals(4, groups.first().nodes.size)
    }

    private fun givenReplicaSet(uid: String, revision: Long?, owner: String? = "web") = given(
        ResourceKinds.ReplicaSets,
        uid,
        ObjectLinks(uid = uid, ownerUids = listOfNotNull(owner), revision = revision),
    )

    private fun latestReplicaSets() =
        withoutSuperseded(objects)[ResourceKinds.ReplicaSets.type].orEmpty().map { it.name }

    @Test
    fun `only the newest replica set of each deployment is the latest, compared as numbers`() {
        given(ResourceKinds.Deployments, "web", owned("web"))
        given(ResourceKinds.Deployments, "api", owned("api"))
        givenReplicaSet("web-9", 9)
        givenReplicaSet("web-10", 10)
        givenReplicaSet("web-8", 8)
        givenReplicaSet("api-2", 2, owner = "api")
        givenReplicaSet("api-1", 1, owner = "api")
        given(ResourceKinds.Pods, "web-10-x", owned("x", "web-10"))

        assertEquals(listOf("web-10", "api-2"), latestReplicaSets())
        assertEquals(
            objects - ResourceKinds.ReplicaSets.type,
            withoutSuperseded(objects) - ResourceKinds.ReplicaSets.type,
        )
    }

    @Test
    fun `an older replica set stays while a rollout has not taken its last pod`() {
        given(ResourceKinds.Deployments, "web", owned("web"))
        givenReplicaSet("web-1", 1)
        givenReplicaSet("web-2", 2)
        givenReplicaSet("web-3", 3)
        given(ResourceKinds.Pods, "web-2-x", owned("x", "web-2"))

        assertEquals(listOf("web-2", "web-3"), latestReplicaSets())
    }

    @Test
    fun `a deployment scaled to zero keeps its newest replica set`() {
        given(ResourceKinds.Deployments, "web", owned("web"))
        givenReplicaSet("web-1", 1)
        givenReplicaSet("web-2", 2)

        assertEquals(listOf("web-2"), latestReplicaSets())
    }

    @Test
    fun `a replica set without a deployment or a revision is never left out`() {
        given(ResourceKinds.Deployments, "web", owned("web"))
        givenReplicaSet("web-2", 2)
        givenReplicaSet("unnumbered", null)
        givenReplicaSet("alone-1", 1, owner = null)
        givenReplicaSet("alone-2", 2, owner = null)
        givenReplicaSet("rollout-1", 1, owner = "rollout")
        givenReplicaSet("rollout-2", 2, owner = "rollout")

        assertEquals(
            listOf("web-2", "unnumbered", "alone-1", "alone-2", "rollout-1", "rollout-2"),
            latestReplicaSets(),
        )
    }
}
