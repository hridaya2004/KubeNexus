package dev.hridaya.kubenexus.core.common.result

import kotlin.coroutines.cancellation.CancellationException

sealed interface Result<out T> {
    data class Success<out T>(val data: T) : Result<T>
    data class Error(val error: AppError) : Result<Nothing>

    val isSuccess: Boolean
        get() = this is Success

    val isError: Boolean
        get() = this is Error

    fun getOrNull(): T? = when (this) {
        is Success -> data
        else -> null
    }

    fun getOrThrow(): T = when (this) {
        is Success -> data
        is Error -> throw (error as? AppError.Unknown)?.throwable ?: RuntimeException(error.message)
    }

    fun exceptionOrNull(): AppError? = when (this) {
        is Error -> error
        else -> null
    }
}

/**
 * Runs [block], turning whatever it throws into the error [toError] makes of it. Cancellation is
 * thrown on.
 */
inline fun <T> catchingResult(toError: (Throwable) -> AppError, block: () -> Result<T>): Result<T> =
    runCatching(block).getOrElse { cause ->
        if (cause is CancellationException) throw cause
        Result.Error(toError(cause))
    }

inline fun <T, R> Result<T>.map(transform: (T) -> R): Result<R> = when (this) {
    is Result.Success -> Result.Success(transform(data))
    is Result.Error -> Result.Error(error)
}

inline fun <T, R> Result<T>.flatMap(transform: (T) -> Result<R>): Result<R> = when (this) {
    is Result.Success -> transform(data)
    is Result.Error -> Result.Error(error)
}

inline fun <T> Result<T>.onSuccess(action: (T) -> Unit): Result<T> {
    if (this is Result.Success) action(data)
    return this
}

inline fun <T> Result<T>.onError(action: (AppError) -> Unit): Result<T> {
    if (this is Result.Error) action(error)
    return this
}
