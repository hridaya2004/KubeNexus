package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Creates, edits and deletes any Kubernetes resource the app models. */
interface ResourceChangeRepository {

    /** Deletes one object from the cluster; observers see it go through the watch. */
    suspend fun delete(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit>

    /**
     * Creates every object in [manifest] (YAML or JSON, one or more documents),
     * each in the namespace its own metadata names. The kind of each document is
     * read from the manifest; creation stops at the first failure. Kinds without
     * a screen of their own are only accepted as the [formType], the kind the form was for.
     */
    suspend fun create(
        clusterId: String?,
        manifest: String,
        formType: ResourceType? = null,
    ): Result<Unit>

    /**
     * The first reason the cluster has to refuse an object in [manifest], without creating any.
     * Unlike [create], it also refuses a field that the kind does not have.
     */
    suspend fun checkCreate(
        clusterId: String?,
        manifest: String,
        formType: ResourceType? = null,
    ): Result<Unit>

    /**
     * Applies [mergePatch], a JSON merge patch (RFC 7386), to one object: a key set to null
     * is removed, any other key is set, and the rest of the object is left as it is.
     */
    suspend fun patch(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<Unit>

    /** Creates a Job from the template of CronJob [name] and returns the Job's name. */
    suspend fun startCronJob(clusterId: String?, namespace: String, name: String): Result<String>

    /**
     * The object as editable JSON. Fails for a sensitive kind, whose values must not be shown
     * as one document.
     */
    suspend fun editableManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest>

    /**
     * Saves [edit] as a merge patch of only what changed.
     * Succeeds without calling the cluster when nothing changed.
     */
    suspend fun patchManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        edit: ManifestEdit,
    ): Result<Unit>
}
