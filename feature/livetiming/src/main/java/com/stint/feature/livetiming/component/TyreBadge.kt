package com.stint.feature.livetiming.component

import com.stint.feature.livetiming.R
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import com.stint.core.designsystem.theme.TABULAR_NUMBERS
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.model.TyreCompound

/**
 * Styling attributes for Pirelli Formula 1 tyre compounds.
 */
data class TyreCompoundStyle(
    val letter: String,
    val color: Color,
    val textColorOnColor: Color,
    @StringRes val nameRes: Int
)

/**
 * Maps a [TyreCompound] enum to its official Pirelli color palette and display letter.
 */
fun TyreCompound.toStyle(): TyreCompoundStyle = when (this) {
    TyreCompound.SOFT -> TyreCompoundStyle(
        letter = "S",
        color = Color(0xFFEF4444),
        textColorOnColor = Color.White,
        nameRes = R.string.livetiming_tyre_soft
    )
    TyreCompound.MEDIUM -> TyreCompoundStyle(
        letter = "M",
        color = Color(0xFFFACC15),
        textColorOnColor = Color.Black,
        nameRes = R.string.livetiming_tyre_medium
    )
    TyreCompound.HARD -> TyreCompoundStyle(
        letter = "H",
        color = Color(0xFFFFFFFF),
        textColorOnColor = Color.Black,
        nameRes = R.string.livetiming_tyre_hard
    )
    TyreCompound.INTERMEDIATE -> TyreCompoundStyle(
        letter = "I",
        color = Color(0xFF22C55E),
        textColorOnColor = Color.White,
        nameRes = R.string.livetiming_tyre_intermediate
    )
    TyreCompound.WET -> TyreCompoundStyle(
        letter = "W",
        color = Color(0xFF3B82F6),
        textColorOnColor = Color.White,
        nameRes = R.string.livetiming_tyre_wet
    )
    TyreCompound.UNKNOWN -> TyreCompoundStyle(
        letter = "?",
        color = Color(0xFF9CA3AF),
        textColorOnColor = Color.White,
        nameRes = R.string.livetiming_tyre_unknown
    )
}

/**
 * Circular Pirelli compound icon with official tyre ring border and compound letter.
 */
@Composable
fun TyreCircleIcon(
    compound: TyreCompound,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val style = compound.toStyle()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF15151E))
            .border(width = 1.8.dp, color = style.color, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = style.letter,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = GoogleSansFlexFamily,
                fontFeatureSettings = TABULAR_NUMBERS,
                fontSize = (size.value * 0.55f).sp
            ),
            color = style.color
        )
    }
}

/**
 * Formula 1 Pirelli Tyre Badge.
 *
 * Displays the compound ring indicator and lap age (e.g. `[M] 18L` or `[S] 8`).
 */
@Composable
fun TyreBadge(
    compound: TyreCompound,
    laps: Int,
    modifier: Modifier = Modifier,
    showLaps: Boolean = true,
    compact: Boolean = false
) {
    val style = compound.toStyle()
    val lapText = if (laps > 0) "${laps}L" else if (laps == 0) "NEW" else "-"
    val compoundName = stringResource(style.nameRes)
    val spoken = when {
        !showLaps || laps < 0 -> stringResource(R.string.livetiming_tyre_description, compoundName)
        laps == 0 -> stringResource(R.string.livetiming_tyre_description_new, compoundName)
        else -> pluralStringResource(R.plurals.livetiming_tyre_description_laps, laps, compoundName, laps)
    }

    Row(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 2.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TyreCircleIcon(
            compound = compound,
            size = if (compact) 16.dp else 19.dp
        )
        if (showLaps) {
            Spacer(modifier = Modifier.width(if (compact) 3.dp else 5.dp))
            Text(
                text = lapText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansFlexFamily,
                    fontFeatureSettings = TABULAR_NUMBERS,
                    fontSize = if (compact) 10.sp else 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
