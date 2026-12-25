package com.stint.feature.results.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stint.core.designsystem.component.CircuitMap
import com.stint.core.designsystem.component.StintCard
import com.stint.core.designsystem.theme.SectorColors
import com.stint.core.model.CircuitOutline
import com.stint.core.model.PastRace
import com.stint.feature.results.R

/** The track of the race: map by sectors, direction, race laps and where the shape comes from. */
@Composable
internal fun CircuitCard(race: PastRace, circuit: CircuitOutline, modifier: Modifier = Modifier) {
    val laps = race.winner?.laps ?: 0
    val direction = stringResource(
        if (circuit.isClockwise) R.string.results_circuit_clockwise else R.string.results_circuit_counterclockwise
    )

    StintCard(modifier = modifier, contentPadding = 14.dp) {
        Column {
            Text(
                text = race.circuitName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = if (laps > 0) stringResource(R.string.results_circuit_laps, laps, direction) else direction,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            CircuitMap(
                outline = circuit,
                contentDescription = stringResource(R.string.results_circuit_description, race.circuitName)
            )
            if (circuit.sectorStarts.size == 3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                ) {
                    SectorLegend("S1", SectorColors.S1)
                    SectorLegend("S2", SectorColors.S2)
                    SectorLegend("S3", SectorColors.S3)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.results_circuit_attribution, circuit.sourceSeason),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectorLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                // unslop-anything-ignore status-dot — track sector legend swatch
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
    }
}
