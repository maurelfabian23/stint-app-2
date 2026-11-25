package com.stint.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stint.core.designsystem.R
import com.stint.core.model.Session

/**
 * Localized session names. The data layer builds [Session.name] in Spanish (and the type detection
 * still relies on it), so screens show these instead, keyed by the stable [Session.id]
 * (`fp1`, `fp2`, `fp3`, `sq`, `sprint`, `qualy`, `race`). Unknown ids fall back to the raw name.
 */
@Composable
fun Session.displayName(): String = sessionNameRes(id)?.let { stringResource(it) } ?: name

/** Short label (chips, compact lists): "FP1", "Sprint", "Race"… */
@Composable
fun Session.displayShortName(): String =
    sessionShortNameRes(id)?.let { stringResource(it) } ?: shortName.ifBlank { name }

@StringRes
private fun sessionNameRes(id: String): Int? = when (id) {
    "fp1" -> R.string.session_fp1
    "fp2" -> R.string.session_fp2
    "fp3" -> R.string.session_fp3
    "sq" -> R.string.session_sprint_qualifying
    "sprint" -> R.string.session_sprint
    "qualy" -> R.string.session_qualifying
    "race" -> R.string.session_race
    else -> null
}

@StringRes
private fun sessionShortNameRes(id: String): Int? = when (id) {
    "fp1" -> R.string.session_fp1_short
    "fp2" -> R.string.session_fp2_short
    "fp3" -> R.string.session_fp3_short
    "sq" -> R.string.session_sprint_qualifying_short
    "sprint" -> R.string.session_sprint_short
    "qualy" -> R.string.session_qualifying_short
    "race" -> R.string.session_race_short
    else -> null
}
