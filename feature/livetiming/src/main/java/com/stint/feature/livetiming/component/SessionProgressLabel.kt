package com.stint.feature.livetiming.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stint.core.model.LiveSessionData
import com.stint.core.model.SessionType
import com.stint.feature.livetiming.R
import java.util.Locale

/**
 * Localized session progress for the Race Control banner ("LAP 12 / 57", "CHEQUERED FLAG",
 * "0:42:10"…), built from structured fields instead of the source's Spanish `lapOrTimeString`.
 * Nothing is invented: the total laps only appear when the source provides them.
 */
@Composable
internal fun LiveSessionData.progressLabel(): String {
    // Locals: smart casts on properties declared in another module (:core:model) are impossible.
    val lap = currentLap
    val total = totalLaps
    val remaining = remainingTimeSeconds
    return when {
        isSessionFinished -> stringResource(R.string.livetiming_progress_chequered)
        lap != null && lap > 0 && total != null && total > 0 ->
            stringResource(R.string.livetiming_progress_lap_of, lap, total)
        lap != null && lap > 0 -> stringResource(R.string.livetiming_progress_lap, lap)
        remaining != null && remaining >= 0 -> formatRemaining(remaining)
        sessionType == SessionType.PRACTICE -> stringResource(R.string.livetiming_progress_practice)
        sessionType == SessionType.QUALIFYING -> stringResource(R.string.livetiming_progress_qualifying)
        else -> stringResource(R.string.livetiming_in_progress)
    }
}

private fun formatRemaining(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
}
