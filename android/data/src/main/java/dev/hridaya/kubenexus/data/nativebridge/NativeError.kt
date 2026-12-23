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
 * Runs a native [call]. What it throws is logged under [tag] and returned, both without
 * credentials. [reasonOf] is asked only about errors Go made: any other may mean that the
 * library did not load.
 */
internal inline fun <T> nativeResult(
    tag: String,
    errorMsg: String,
    reasonOf: (Exception) -> String,
    call: () -> T,
): Result<T> = try {
    Result.Success(call())
} catch (t: Throwable) {
    val message = LogSanitizer.sanitize(t.message)
    Log.e(tag, LogSanitizer.withStackTrace("$errorMsg: $message", t))
    val reason = if (t is Exception && t is Seq.Proxy) reasonOf(t) else ""
    Result.Error(nativeError(reason, message.ifEmpty { errorMsg }, t))
}
