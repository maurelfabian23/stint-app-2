package com.stint.core.model

/**
 * Why loading data failed, in terms the UI can explain to the user (it picks the wording and language).
 *
 * Mapped from exceptions by the data layer; features never inspect HTTP or Ktor types.
 */
sealed interface DataError {

    /** The provider is throttling us; [retryAfterSeconds] when it told us how long to wait. */
    data class RateLimited(val retryAfterSeconds: Long? = null) : DataError

    /** Not allowed (401/403): e.g. live data from OpenF1 needs a paid subscription. */
    data object AccessDenied : DataError

    /** The requested data does not exist (yet). */
    data object NotFound : DataError

    /** The provider failed (5xx). */
    data object Server : DataError

    /** No connection, timeout or any other I/O problem. */
    data object Network : DataError

    data object Unknown : DataError
}
