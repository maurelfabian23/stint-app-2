package com.stint.core.data.error

import com.stint.core.model.DataError
import com.stint.core.network.client.ApiException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DataErrorsTest {

    @Test
    fun rateLimit_keepsTheRetryAfterHint() {
        assertEquals(DataError.RateLimited(30), ApiException.RateLimited(30).toDataError())
        assertEquals(DataError.RateLimited(null), ApiException.RateLimited(null).toDataError())
    }

    @Test
    fun httpFailures_areClassifiedByMeaning() {
        assertEquals(DataError.AccessDenied, ApiException.AccessDenied(403).toDataError())
        assertEquals(DataError.NotFound, ApiException.NotFound().toDataError())
        assertEquals(DataError.Server, ApiException.ServerError(503).toDataError())
        assertEquals(DataError.Unknown, ApiException.Unexpected(418).toDataError())
    }

    @Test
    fun connectivityProblems_areNetworkErrors() {
        assertEquals(DataError.Network, UnknownHostException("no dns").toDataError())
        assertEquals(DataError.Network, SocketTimeoutException("slow").toDataError())
        assertEquals(DataError.Network, IOException("reset").toDataError())
    }

    @Test
    fun anythingElse_isUnknown() {
        assertEquals(DataError.Unknown, IllegalStateException("boom").toDataError())
    }
}
