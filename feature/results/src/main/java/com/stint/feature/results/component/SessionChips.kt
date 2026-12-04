package com.stint.feature.results.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stint.core.designsystem.component.displayShortName
import com.stint.core.designsystem.motion.expressiveBounceClickable
import com.stint.core.designsystem.theme.F1Red
import com.stint.core.model.Session

/** One chip per session of the weekend, in chronological order. */
@Composable
internal fun SessionChips(
    sessions: List<Session>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = sessions.associate { it.id to it.displayShortName() }
    SelectionChips(sessions.map { it.id }, selectedId, { labels.getValue(it) }, onSelect, modifier)
}

/** A scrollable row of single-choice chips, identified by [ids]. */
@Composable
internal fun SelectionChips(
    ids: List<String>,
    selectedId: String,
    label: (String) -> String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Starts scrolled to the selected chip (the race, last in the row, is the default).
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = ids.indexOf(selectedId).coerceAtLeast(0)
    )

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ids, key = { it }) { id ->
            val isSelected = id == selectedId
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .clip(shape)
                    .expressiveBounceClickable { onSelect(id) }
                    .semantics {
                        selected = isSelected
                        role = Role.Tab
                    }
                    .background(if (isSelected) F1Red else MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) F1Red else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = shape
                    )
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(id),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
