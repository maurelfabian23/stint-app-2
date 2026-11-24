package com.stint.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.designsystem.R

/**
 * Spoken form of a countdown ("2 days, 5 hours, 3 minutes and 10 seconds").
 *
 * The visual countdown is a row of animated single digits and colons; a screen reader would read
 * every fragment separately and in the wrong order of importance.
 */
@Composable
fun CountdownDisplayData.spokenDescription(): String = stringResource(
    R.string.countdown_spoken,
    pluralStringResource(R.plurals.countdown_days, days, days),
    pluralStringResource(R.plurals.countdown_hours, hours, hours),
    pluralStringResource(R.plurals.countdown_minutes, minutes, minutes),
    pluralStringResource(R.plurals.countdown_seconds, seconds, seconds)
)

/**
 * Replaces the semantics of a countdown layout with a single spoken sentence. The text is a
 * content description, not a live region, so it is NOT re-announced every second.
 */
fun Modifier.countdownSemantics(spoken: String): Modifier =
    clearAndSetSemantics { contentDescription = spoken }
