package dev.hridaya.kubenexus.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import dagger.multibindings.IntoSet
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
 * Registers the resource kinds the data layer can list, cache, describe, create
 * and delete. Supporting a new kind on the data side is one codec plus one
 * provider here.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ResourceCodecModule {

    @Provides
    @IntoSet
    fun providePodCodec(): ResourceCodec<*, *> = PodCodec

    @Provides
    @IntoSet
    fun provideDeploymentCodec(): ResourceCodec<*, *> = DeploymentCodec

    @Provides
    @IntoSet
    fun provideServiceCodec(): ResourceCodec<*, *> = ServiceCodec

    @Provides
    @IntoSet
    fun provideIngressCodec(): ResourceCodec<*, *> = IngressCodec

    /** Kinds that need no models of their own: one line each. */
    @Provides
    @ElementsIntoSet
    fun provideGenericCodecs(): Set<ResourceCodec<*, *>> = setOf(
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
}
