package com.stint.feature.livetiming

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stint.core.designsystem.component.userMessage
import com.stint.core.model.DataError

/**
 * Explains a Live failure. Live is the one screen where "access denied" has a specific, honest
 * meaning: the provider charges for real-time data, but the official times are free once the session
 * ends. Everything else uses the shared [userMessage] (or [fallbackRes] for an unclassified error).
 */
@Composable
internal fun DataError.liveMessage(@StringRes fallbackRes: Int? = null): String = when (this) {
    DataError.AccessDenied -> stringResource(R.string.livetiming_access_denied)
    DataError.Unknown -> if (fallbackRes != null) stringResource(fallbackRes) else userMessage()
    else -> userMessage()
}
