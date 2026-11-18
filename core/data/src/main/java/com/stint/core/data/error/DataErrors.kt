package com.stint.core.data.error

import com.stint.core.model.DataError
import com.stint.core.network.client.ApiException
import java.io.IOException

/** Classifies any failure into something the UI can explain. */
fun Throwable.toDataError(): DataError = when (this) {
    is ApiException.RateLimited -> DataError.RateLimited(retryAfterSeconds)
    is ApiException.AccessDenied -> DataError.AccessDenied
    is ApiException.NotFound -> DataError.NotFound
    is ApiException.ServerError -> DataError.Server
    is ApiException.Unexpected -> DataError.Unknown
    is IOException -> DataError.Network   // timeouts, DNS, connection reset...
    else -> DataError.Unknown
}
