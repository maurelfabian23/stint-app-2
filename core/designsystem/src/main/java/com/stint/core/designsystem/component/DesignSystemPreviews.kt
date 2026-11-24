package com.stint.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.stint.core.designsystem.theme.StintTheme
import com.stint.core.designsystem.theme.TeamColors

@Preview(name = "Badges", showBackground = true)
@Composable
private fun BadgesPreview() {
    StintTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiveBadge()
            SessionBadge(name = "FP1")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { PositionBadge(position = it) }
            }
        }
    }
}

@Preview(name = "StintCard", showBackground = true)
@Composable
private fun StintCardPreview() {
    StintTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StintCard {
                Text("Static card", style = MaterialTheme.typography.titleMedium)
            }
            StintCard(rippleColor = TeamColors.Ferrari, onClick = { }) {
                Text("Clickable card", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
