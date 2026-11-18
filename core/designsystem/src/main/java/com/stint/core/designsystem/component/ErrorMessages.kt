package com.stint.core.designsystem.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.stint.core.designsystem.R
import com.stint.core.model.DataError

/** User-facing explanation of [this] failure, in the app's current language. */
@Composable
fun DataError.userMessage(): String = when (this) {
    is DataError.RateLimited -> {
        // Local copy: smart casts on a property declared in another module (:core:model) are impossible.
        val seconds = retryAfterSeconds
        if (seconds != null && seconds > 0) {
            stringResource(R.string.error_rate_limited_seconds, seconds.toInt())
        } else {
            stringResource(R.string.error_rate_limited)
        }
    }
    DataError.AccessDenied -> stringResource(R.string.error_access_denied)
    DataError.NotFound -> stringResource(R.string.error_not_found)
    DataError.Server -> stringResource(R.string.error_server)
    DataError.Network -> stringResource(R.string.error_network)
    DataError.Unknown -> stringResource(R.string.error_unknown)
}

/**
 * Shows [error] once as a snackbar and then calls [onShown] (so the ViewModel clears it and a
 * recomposition or rotation does not show it again). Used for "refresh failed, old data kept".
 */
@Composable
fun RefreshErrorSnackbar(
    error: DataError?,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit
) {
    val message = error?.userMessage()
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(error) {
        if (error != null && message != null) {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
            currentOnShown()
        }
    }
}
