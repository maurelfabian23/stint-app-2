package com.stint.core.network.client

import java.io.IOException

/**
 * Typed failure of a remote call. Extends [IOException] so every generic "network problem" handler
 * keeps working, while callers that care (e.g. to say "rate limited, try again in 30 s") can match.
 */
sealed class ApiException(
    message: String,
    /** HTTP status code, or `null` when the failure did not come from a response. */
    val statusCode: Int?,
    cause: Throwable? = null
) : IOException(message, cause) {

    /** 429: the provider is throttling us. [retryAfterSeconds] comes from `Retry-After`, if sent. */
    class RateLimited(val retryAfterSeconds: Long?, cause: Throwable? = null) :
        ApiException("Rate limited" + (retryAfterSeconds?.let { " (retry in ${it}s)" } ?: ""), 429, cause)

    /** 401/403: not allowed (e.g. OpenF1 real-time data needs a paid subscription). */
    class AccessDenied(statusCode: Int, cause: Throwable? = null) :
        ApiException("Access denied ($statusCode)", statusCode, cause)

    /** 404: that resource does not exist (yet). */
    class NotFound(cause: Throwable? = null) : ApiException("Not found", 404, cause)

    /** 5xx: the provider failed. */
    class ServerError(statusCode: Int, cause: Throwable? = null) :
        ApiException("Server error ($statusCode)", statusCode, cause)

    /** Any other non-success status. */
    class Unexpected(statusCode: Int, cause: Throwable? = null) :
        ApiException("Unexpected HTTP status $statusCode", statusCode, cause)
}
