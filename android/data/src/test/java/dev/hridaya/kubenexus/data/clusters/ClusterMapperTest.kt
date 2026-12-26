package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.core.security.KubeconfigDecryptionException
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.NoOpKubeconfigEncryptor
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.domain.clusters.Cluster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClusterMapperTest {

    @Test
    fun `toDomain converts entity to domain model correctly`() {
        val entity = ClusterEntity(
            id = "c-1",
            name = "Production",
            serverUrl = "https://k8s.example.com:6443",
            rawKubeconfig = "apiVersion: v1...",
            contextName = "prod-ctx",
            userName = "admin",
            namespace = "default",
            isActive = true,
            createdAt = 1000L,
        )

        val domain = entity.toDomain(NoOpKubeconfigEncryptor)

        assertEquals("c-1", domain.id)
        assertEquals("Production", domain.name)
        assertEquals("https://k8s.example.com:6443", domain.serverUrl)
        assertEquals(true, domain.isActive)
        assertFalse(domain.areCredentialsUnavailable)
    }

    @Test
    fun `toEntity converts domain to entity model correctly`() {
        val domain = Cluster(
            id = "c-2",
            name = "Staging",
            serverUrl = "https://staging.k8s.example.com",
            contextName = "staging-ctx",
            userName = "developer",
            namespace = "kube-system",
            isActive = false,
        )

        val entity = domain.toEntity("apiVersion: v1...", NoOpKubeconfigEncryptor, createdAt = 3000L)

        assertEquals("c-2", entity.id)
        assertEquals("Staging", entity.name)
        assertEquals(false, entity.isActive)
        assertEquals(3000L, entity.createdAt)
        assertEquals("apiVersion: v1...", entity.rawKubeconfig)
    }

    @Test
    fun `toEntity encrypts the kubeconfig and toDomain can still read it`() {
        val encryptor = AesGcmKubeconfigEncryptor(AesGcmKubeconfigEncryptor.generateKey())
        val plainKubeconfig =
            "apiVersion: v1\nkind: Config\nusers:\n- name: admin\n  user:\n    token: test-token"

        val domain = Cluster(
            id = "c-3",
            name = "Secure Cluster",
            serverUrl = "https://secure.k8s.example.com",
            contextName = "secure-ctx",
        )

        val entity = domain.toEntity(plainKubeconfig, encryptor, createdAt = 0L)
        assertTrue(entity.rawKubeconfig.startsWith("enc:v1:"))
        assertEquals(plainKubeconfig, encryptor.decrypt(entity.rawKubeconfig))

        assertFalse(entity.toDomain(encryptor).areCredentialsUnavailable)
    }

    @Test
    fun `toDomain says when the kubeconfig skips TLS verification`() {
        fun skips(value: Boolean) = Cluster(id = "c", name = "c", serverUrl = "", contextName = "c")
            .toEntity(
                """
                current-context: c
                contexts: [{name: c, context: {cluster: c}}]
                clusters: [{name: c, cluster: {server: "https://c:6443", insecure-skip-tls-verify: $value}}]
                """.trimIndent(),
                NoOpKubeconfigEncryptor,
                createdAt = 0L,
            )
            .toDomain(NoOpKubeconfigEncryptor)
            .shouldSkipTlsVerify

        assertTrue(skips(true))
        assertFalse(skips(false))
    }

    // One unreadable row must not break the cluster list: it maps with the flag set.
    @Test
    fun `an entity whose credentials cannot be decrypted maps with credentialsUnavailable`() {
        val unreadable = object : KubeconfigEncryptor {
            override fun encrypt(plainText: String) = plainText
            override fun decrypt(cipherText: String): String =
                throw KubeconfigDecryptionException("key lost")

            override fun isEncrypted(text: String) = true
        }
        val entity = ClusterEntity(
            id = "c1",
            name = "prod",
            serverUrl = "https://prod.example:6443",
            rawKubeconfig = "enc:v1:AAAA",
            contextName = "prod",
            userName = "admin",
            namespace = "default",
            isActive = true,
            createdAt = 0L,
        )

        val cluster = entity.toDomain(unreadable)

        assertTrue(cluster.areCredentialsUnavailable)
        assertEquals("prod", cluster.name)
    }
}
