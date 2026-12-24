package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.domain.resources.ObjectLinks
import dev.hridaya.kubenexus.domain.resources.ObjectReference
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ObjectLinksTest {

    private fun ref(kind: ResourceKind<*, *>, name: String) = ObjectReference(kind.type, name)

    private val podJson = """
        {
          "metadata": {
            "name": "web-x", "namespace": "shop", "uid": "pod-1", "labels": {"app": "web"},
            "ownerReferences": [{"kind": "ReplicaSet", "name": "web-a", "uid": "rs-1"}]
          },
          "spec": {
            "imagePullSecrets": [{"name": "registry"}, {}],
            "initContainers": [{
              "name": "setup",
              "env": [{"name": "A", "valueFrom": {"secretKeyRef": {"name": "init-env", "key": "k"}}}],
              "envFrom": [{"configMapRef": {"name": "init-from"}}]
            }],
            "containers": [{
              "name": "app",
              "env": [
                {"name": "PASSWORD", "value": "hunter2"},
                {"name": "B", "valueFrom": {"configMapKeyRef": {"name": "env", "key": "k"}}},
                {"name": "C", "valueFrom": {"fieldRef": {"fieldPath": "status.podIP"}}}
              ],
              "envFrom": [{"secretRef": {"name": "from"}}]
            }],
            "volumes": [
              {"name": "a", "configMap": {"name": "files"}},
              {"name": "b", "secret": {"secretName": "tls"}},
              {"name": "c", "persistentVolumeClaim": {"claimName": "data"}},
              {"name": "d", "projected": {"sources": [
                {"serviceAccountToken": {"path": "token"}},
                {"configMap": {"name": "projected-files"}},
                {"secret": {"name": "projected-tls"}}
              ]}},
              {"name": "e", "emptyDir": {}}
            ]
          }
        }
    """.trimIndent()

    @Test
    fun `a pod names what its volumes, containers and image pulls use`() {
        val links = PodCodec.decodeObject(podJson).summary.links

        assertEquals("pod-1", links.uid)
        assertEquals(listOf("rs-1"), links.ownerUids)
        assertEquals(mapOf("app" to "web"), links.labels)
        assertEquals(
            setOf(
                ref(ResourceKinds.ConfigMaps, "files"),
                ref(ResourceKinds.ConfigMaps, "projected-files"),
                ref(ResourceKinds.ConfigMaps, "env"),
                ref(ResourceKinds.ConfigMaps, "init-from"),
                ref(ResourceKinds.Secrets, "tls"),
                ref(ResourceKinds.Secrets, "projected-tls"),
                ref(ResourceKinds.Secrets, "init-env"),
                ref(ResourceKinds.Secrets, "from"),
                ref(ResourceKinds.Secrets, "registry"),
                ref(ResourceKinds.PersistentVolumeClaims, "data"),
            ),
            links.uses,
        )
    }

    @Test
    fun `the value of a variable is not kept`() {
        assertFalse("hunter2" in PodCodec.decodeObject(podJson).summary.toString())
    }

    @Test
    fun `a service keeps its selector`() {
        val service = ServiceCodec.decodeObject(
            """{"metadata":{"name":"web","uid":"s-1"},"spec":{"selector":{"app":"web"}}}""",
        )
        assertEquals(
            ObjectLinks(uid = "s-1", selector = mapOf("app" to "web")),
            service.summary.links,
        )
    }

    @Test
    fun `an ingress names the services of its rules and its default backend`() {
        val ingress = IngressCodec.decodeObject(
            """
            {
              "metadata": {"name": "web", "namespace": "shop"},
              "spec": {
                "defaultBackend": {"service": {"name": "fallback", "port": {"number": 80}}},
                "rules": [
                  {"host": "a", "http": {"paths": [
                    {"path": "/", "backend": {"service": {"name": "ui"}}},
                    {"path": "/api", "backend": {"service": {"name": "api"}}},
                    {"path": "/files", "backend": {"resource": {"kind": "Bucket", "name": "files"}}}
                  ]}},
                  {"host": "b"}
                ]
              }
            }
            """.trimIndent(),
        )
        assertEquals(setOf("fallback", "ui", "api"), ingress.summary.links.backends)
        assertEquals("shop_web", ingress.summary.id)
    }

    @Test
    fun `an ingress is described like any generic kind`() {
        val json = """{"metadata":{"name":"web"},"spec":{"ingressClassName":"nginx"}}"""
        assertEquals(
            GenericResourceCodec(ResourceKinds.Ingresses).toDetails(json, emptyList()),
            IngressCodec.toDetails(json, emptyList()),
        )
    }

    @Test
    fun `other kinds keep their owners`() {
        val json =
            """{"metadata":{"name":"web-a","uid":"rs-1","ownerReferences":[{"uid":"d-1"}]}}"""
        val expected = ObjectLinks(uid = "rs-1", ownerUids = listOf("d-1"))

        assertEquals(expected, DeploymentCodec.decodeObject(json).summary.links)
        assertEquals(
            expected,
            GenericResourceCodec(ResourceKinds.ReplicaSets).decodeObject(json).summary.links,
        )
    }

    @Test
    fun `a replica set keeps its revision and no other annotation`() {
        fun replicaSet(revision: String) = GenericResourceCodec(ResourceKinds.ReplicaSets).decodeObject(
            """
            {"metadata": {"name": "web-a", "annotations": {
              "deployment.kubernetes.io/revision": "$revision",
              "kubectl.kubernetes.io/last-applied-configuration": "hunter2"
            }}}
            """.trimIndent(),
        ).summary

        assertEquals(10L, replicaSet("10").links.revision)
        assertNull(replicaSet("ten").links.revision)
        assertFalse("hunter2" in replicaSet("10").toString())
    }
}
