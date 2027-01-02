package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.data.source.local.dao.ClusterDao

/** Encrypts kubeconfigs stored by versions that kept them in plain text. */
internal class PlaintextClusterMigration(
    private val clusterDao: ClusterDao,
    private val encryptor: KubeconfigEncryptor,
) {
    suspend fun run() {
        for (cluster in clusterDao.getAllClusters()) {
            if (!encryptor.isEncrypted(cluster.rawKubeconfig)) {
                val encrypted = encryptor.encrypt(cluster.rawKubeconfig)
                clusterDao.updateCluster(cluster.copy(rawKubeconfig = encrypted))
            }
        }
    }
}
