package com.stint.feature.results.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stint.core.designsystem.component.RaceFlowChart
import com.stint.core.designsystem.motion.expressiveBounceClickable
import com.stint.core.designsystem.theme.TeamColors
import com.stint.core.model.LapChart
import com.stint.core.model.LapChartDriver
import com.stint.feature.results.R

/** The race flow tab: team filter, chart, driver chips and positions gained or lost. */
@Composable
internal fun RaceFlowContent(chart: LapChart, modifier: Modifier = Modifier) {
    // Saved as one comma-separated string (driver ids have no commas): it survives rotation.
    var selection by rememberSaveable { mutableStateOf("") }
    var entryAnimated by rememberSaveable { mutableStateOf(false) }
    val highlighted = remember(selection) { selection.split(',').filter { it.isNotEmpty() }.toSet() }
    fun select(driverIds: Collection<String>) {
        selection = driverIds.joinToString(",")
    }
    fun toggle(driverId: String) {
        select(if (driverId in highlighted) highlighted - driverId else highlighted + driverId)
    }

    // Biggest climbers first; pit-lane starters have no grid slot to compare with and go last.
    val summary = remember(chart) {
        chart.drivers.sortedWith(
            compareByDescending<LapChartDriver> { it.positionsGained ?: Int.MIN_VALUE }.thenBy { it.finalPosition }
        )
    }
    val winner = chart.drivers.firstOrNull { it.finalPosition == 1 }?.code.orEmpty()
    val description = stringResource(
        R.string.results_flow_description,
        pluralStringResource(R.plurals.results_laps, chart.totalLaps, chart.totalLaps),
        chart.drivers.size,
        winner
    )

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "filter") {
            TeamFilter(chart, highlighted, onSelect = ::select)
        }
        item(key = "chart") {
            RaceFlowChart(
                chart = chart,
                highlighted = highlighted,
                onDriverTapped = ::toggle,
                contentDescription = description,
                startLabel = stringResource(R.string.results_flow_start),
                animateEntry = !entryAnimated,
                onEntryAnimated = { entryAnimated = true }
            )
        }
        item(key = "legend") {
            Text(
                text = stringResource(R.string.results_flow_legend),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item(key = "chips") {
            DriverChips(chart.drivers, highlighted, ::toggle)
        }
        item(key = "summary_title") {
            Text(
                text = stringResource(R.string.results_flow_summary),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        items(summary, key = { it.driverId }) { driver -> SummaryRow(driver) }
    }
}

@Composable
private fun TeamFilter(chart: LapChart, highlighted: Set<String>, onSelect: (Collection<String>) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val teams = remember(chart) {
        chart.drivers.groupBy { it.constructorId }.values
            .map { team -> team.first().constructorName to team.map { it.driverId } }
            .sortedBy { it.first }
    }
    val label = when {
        highlighted.isEmpty() -> stringResource(R.string.results_flow_all_teams)
        else -> teams.firstOrNull { it.second.toSet() == highlighted }?.first
            ?: stringResource(R.string.results_flow_custom_selection)
    }

    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(label)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.results_flow_all_teams)) },
                onClick = {
                    onSelect(emptyList())
                    expanded = false
                }
            )
            teams.forEach { (name, driverIds) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        onSelect(driverIds)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun NumberCircle(driver: LapChartDriver) {
    val teamColor = TeamColors.forConstructor(driver.constructorId)
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(teamColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = driver.number,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
            color = if (teamColor.luminance() > 0.45f) Color.Black else Color.White,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DriverChips(drivers: List<LapChartDriver>, highlighted: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        drivers.forEach { driver ->
            val isSelected = driver.driverId in highlighted
            val shape = RoundedCornerShape(20.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .expressiveBounceClickable { onToggle(driver.driverId) }
                    .semantics {
                        selected = isSelected
                        role = Role.Checkbox
                    }
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            TeamColors.forConstructor(driver.constructorId)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        },
                        shape = shape
                    )
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NumberCircle(driver)
                Spacer(modifier = Modifier.width(6.dp))
                Text(driver.code, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

/** Grid slot -> classified position, with the places gained or lost. */
@Composable
private fun SummaryRow(driver: LapChartDriver) {
    val start = driver.grid?.let { "P$it" } ?: stringResource(R.string.results_flow_pit_lane)
    val outcome = "$start → P${driver.finalPosition}" +
        if (driver.finished) "" else " · ${driver.status}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NumberCircle(driver)
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(driver.code, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
            Text(
                text = outcome,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        driver.positionsGained?.let { DeltaIndicator(positionsGained = it) }
    }
}
