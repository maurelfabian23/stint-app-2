package com.stint.feature.home.component

import com.stint.core.designsystem.component.countdownSemantics
import com.stint.core.designsystem.component.spokenDescription
import com.stint.feature.home.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import com.stint.core.common.time.CountdownDisplayData
import com.stint.core.designsystem.component.rememberCountdown
import java.time.Instant
import com.stint.core.designsystem.motion.RollingDigitsText
import com.stint.core.designsystem.theme.GoogleSansFlexFamily
import com.stint.core.designsystem.theme.TABULAR_NUMBERS

/**
 * Countdown blocks that tick on their own. The per-second state is read HERE, so only these four
 * digit blocks recompose each second, not the card or the list that contains them.
 */
@Composable
fun LiveCountdownDisplay(targetTime: Instant?, modifier: Modifier = Modifier) {
    val countdown by rememberCountdown(targetTime)
    CountdownDisplay(countdown = countdown, modifier = modifier)
}

@Composable
fun CountdownDisplay(
    countdown: CountdownDisplayData,
    modifier: Modifier = Modifier
) {
    val spoken = countdown.spokenDescription()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .countdownSemantics(spoken),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimeUnitBox(
            value = countdown.formattedDays,
            label = stringResource(R.string.home_unit_days),
            modifier = Modifier.weight(1f)
        )
        CountdownColon()
        TimeUnitBox(
            value = countdown.formattedHours,
            label = stringResource(R.string.home_unit_hours),
            modifier = Modifier.weight(1f)
        )
        CountdownColon()
        TimeUnitBox(
            value = countdown.formattedMinutes,
            label = stringResource(R.string.home_unit_minutes),
            modifier = Modifier.weight(1f)
        )
        CountdownColon()
        TimeUnitBox(
            value = countdown.formattedSeconds,
            label = stringResource(R.string.home_unit_seconds),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TimeUnitBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RollingDigitsText(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = GoogleSansFlexFamily,
                fontFeatureSettings = TABULAR_NUMBERS,
                fontSize = 19.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CountdownColon(
    modifier: Modifier = Modifier
) {
    Text(
        text = ":",
        modifier = modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        ),
        color = MaterialTheme.colorScheme.primary
    )
}
