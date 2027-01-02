package dev.hridaya.kubenexus.data.di

import dev.hridaya.kubenexus.data.resources.ResourceCodec
import dev.hridaya.kubenexus.data.resources.codec.DeploymentCodec
import dev.hridaya.kubenexus.data.resources.codec.EventCodec
import dev.hridaya.kubenexus.data.resources.codec.GenericResourceCodec
import dev.hridaya.kubenexus.data.resources.codec.IngressCodec
import dev.hridaya.kubenexus.data.resources.codec.PodCodec
import dev.hridaya.kubenexus.data.resources.codec.ServiceCodec
import dev.hridaya.kubenexus.data.resources.codec.StatusCodec
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

/**
 * The resource kinds the data layer can list, cache, describe, create and delete. Supporting a
 * new kind on the data side is one codec plus one line here.
 */
internal val resourceCodecs: Set<ResourceCodec<*, *>> = setOf(
    PodCodec,
    DeploymentCodec,
    ServiceCodec,
    IngressCodec,
    // Kinds that need no models of their own.
    GenericResourceCodec(ResourceKinds.ConfigMaps),
    GenericResourceCodec(ResourceKinds.Secrets),
    StatusCodec.ReplicaSets,
    StatusCodec.StatefulSets,
    StatusCodec.DaemonSets,
    StatusCodec.Jobs,
    StatusCodec.CronJobs,
    StatusCodec.PersistentVolumeClaims,
    StatusCodec.Nodes,
    EventCodec,
)
