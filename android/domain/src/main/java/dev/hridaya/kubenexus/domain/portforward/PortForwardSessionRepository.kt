package dev.hridaya.kubenexus.domain.portforward

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.StateFlow

/** The app's port-forwards, opened by cluster id so credentials stay in the data layer. */
interface PortForwardSessionRepository {

    val sessions: StateFlow<List<ActivePortForwardSession>>

    /** True while any forward is open or being opened, which is as long as the app must stay alive. */
    val isForwarding: StateFlow<Boolean>

    /** Opens [forward] and returns its handle id. */
    suspend fun start(clusterId: String?, forward: ServiceForward): Result<String>

    suspend fun stop(handleId: String): Result<Unit>

    /** Closes every forward. Give a [message] when it was not the user's doing. */
    fun stopAll(message: String? = null)

    /** Reopens a stopped forward on the same port and target; a failure shows on its session. */
    suspend fun restart(handleId: String)

    /** Forgets a stopped forward. */
    fun dismiss(handleId: String)
}
