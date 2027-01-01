package dev.hridaya.kubenexus.data.nativebridge

import android.util.Log
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import go.Seq

/**
 * The [AppError] for a failed native call. [reason] is the one the API server gave, or blank
 * when it gave none, as when the cluster was never reached.
 */
internal fun nativeError(reason: String, message: String, cause: Throwable): AppError =
    when (reason) {
        "NotFound" -> AppError.NotFound(message)
        "Conflict" -> AppError.Conflict(message)
        "Forbidden" -> AppError.Forbidden(message)
        "Unauthorized" -> AppError.Unauthorized(message)
        else -> AppError.Unknown(message, cause)
    }

/**
 * How Go words a request that got no answer. Anchored, since Argo CD's own errors can quote the
 * same words about a server it could not reach itself.
 */
private val NO_ANSWER = Regex(
    """^(?:(?:reaching|connecting to) \S+: )?(?:[A-Z][a-z]+ "[^"]*": )?""" +
        """(?:(?:dial|read|write) tcp\b|context deadline exceeded)""",
)

/** Says what to do when Argo CD could not be reached, in place of Go's account of the socket. */
internal fun <T> Result<T>.withReadableConnectionError(): Result<T> {
    val error = exceptionOrNull() as? AppError.Unknown ?: return this
    if (!NO_ANSWER.containsMatchIn(error.message)) return this
    return Result.Error(
        AppError.Network("Couldn't reach Argo CD. Check your connection or VPN, then try again."),
    )
}

/**
 * Runs a native [call]. What it throws is logged under [tag] and returned, both without
 * credentials. [reasonOf] is asked only about errors Go made: any other may mean that the
 * library did not load.
 */
internal inline fun <T> nativeResult(
    tag: String,
    errorMsg: String,
    reasonOf: (Exception) -> String,
    call: () -> T,
): Result<T> = runCatching(call).fold(
    onSuccess = { Result.Success(it) },
    onFailure = { cause ->
        val message = LogSanitizer.sanitize(cause.message)
        Log.e(tag, LogSanitizer.withStackTrace("$errorMsg: $message", cause))
        val reason = if (cause is Exception && cause is Seq.Proxy) reasonOf(cause) else ""
        Result.Error(nativeError(reason, message.ifEmpty { errorMsg }, cause))
    },
)
