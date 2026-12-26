package dev.hridaya.kubenexus.core.common.result

sealed interface AppError {
    val message: String

    data class Network(
        override val message: String = "Network connection failed. Please check your connection.",
    ) : AppError

    data class Database(override val message: String = "Failed to access local database.") :
        AppError

    data class Validation(override val message: String) : AppError

    data class NotFound(override val message: String = "The requested resource was not found.") :
        AppError

    /** The object changed on the cluster after it was read, so the write was refused. */
    data class Conflict(override val message: String) : AppError

    /** The cluster answered, but does not let this user do it. */
    data class Forbidden(override val message: String) : AppError

    /** The server does not accept the sign-in, or no longer does. */
    data class Unauthorized(override val message: String) : AppError

    data class Unknown(
        override val message: String = "An unexpected error occurred.",
        val throwable: Throwable? = null,
    ) : AppError
}
