package dev.hridaya.kubenexus.data.testing

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.data.nativebridge.FakeKubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.WatchHandle
import dev.hridaya.kubenexus.data.nativebridge.WatchListener
import dev.hridaya.kubenexus.domain.resources.ResourceType

/**
 * Records the generic resource calls and answers with configurable results.
 * Setting [errorToThrow] makes every resource call throw instead.
 */
internal class RecordingResourceBridge : FakeKubeNexusNativeBridge() {

    data class Call(
        val operation: String,
        val kubeconfig: String,
        val type: ResourceType?,
        val namespace: String = "",
        val name: String = "",
        val labelSelector: String = "",
        val manifest: String = "",
        val resourceVersion: String = "",
    )

    /** A watch the code under test opened; drive it through [listener], and see whether it was [isCancelled]. */
    class Watch(val listener: WatchListener) {
        var isCancelled = false
    }

    val calls = mutableListOf<Call>()
    val watches = mutableListOf<Watch>()
    var watchResult: Result<Unit> = Result.Success(Unit)

    var listResult: Result<String> = Result.Success(EMPTY_LIST_JSON)

    /** Answers for particular plurals, ahead of [listResult]. */
    val listResults = mutableMapOf<String, Result<String>>()
    var getResult: Result<String> = Result.Success("{}")

    /** Answers for particular object names, ahead of [getResult]. */
    val getResults = mutableMapOf<String, Result<String>>()
    var eventsResult: Result<String> = Result.Success(EMPTY_LIST_JSON)
    var deleteResult: Result<Unit> = Result.Success(Unit)

    /** Answers creates in order; the last answer repeats once they run out. */
    var createResults: List<Result<String>> = listOf(Result.Success("{}"))
    var checkResult: Result<Unit> = Result.Success(Unit)
    var errorToThrow: Throwable? = null

    override fun listResources(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        labelSelector: String,
    ): Result<String> = record(
        Call(
            "list",
            rawKubeconfig,
            type,
            namespace,
            labelSelector = labelSelector,
        ),
    ) { listResults[type.plural] ?: listResult }

    override fun watchResources(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        resourceVersion: String,
        listener: WatchListener,
    ): Result<WatchHandle> = record(
        Call("watch", rawKubeconfig, type, namespace, resourceVersion = resourceVersion),
    ) {
        when (val result = watchResult) {
            is Result.Error -> result
            is Result.Success -> {
                val watch = Watch(listener).also { watches += it }
                Result.Success(WatchHandle { watch.isCancelled = true })
            }
        }
    }

    override fun getResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<String> =
        record(Call("get", rawKubeconfig, type, namespace, name)) { getResults[name] ?: getResult }

    override fun createResource(
        rawKubeconfig: String,
        type: ResourceType,
        manifest: String,
    ): Result<String> {
        val index = calls.count { it.operation == "create" }
        return record(Call("create", rawKubeconfig, type, manifest = manifest)) {
            createResults.getOrElse(index) { createResults.last() }
        }
    }

    override fun checkResource(
        rawKubeconfig: String,
        type: ResourceType,
        manifest: String,
    ): Result<Unit> = record(Call("check", rawKubeconfig, type, manifest = manifest)) { checkResult }

    override fun deleteResource(
        rawKubeconfig: String,
        type: ResourceType,
        namespace: String,
        name: String,
    ): Result<Unit> =
        record(Call("delete", rawKubeconfig, type, namespace, name)) { deleteResult }

    override fun listEvents(
        rawKubeconfig: String,
        namespace: String,
        involvedKind: String,
        involvedName: String,
    ): Result<String> =
        record(Call("events", rawKubeconfig, type = null, namespace, involvedName)) { eventsResult }

    private fun <T> record(call: Call, answer: () -> T): T {
        calls += call
        errorToThrow?.let { throw it }
        return answer()
    }
}
