package com.stint.app.navigation

import com.stint.app.R
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.ui.graphics.vector.ImageVector

enum class StintDestination(
    @StringRes val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        titleRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    LIVE(
        titleRes = R.string.nav_live,
        selectedIcon = Icons.Filled.Radio,
        unselectedIcon = Icons.Outlined.Radio
    ),
    CALENDAR(
        titleRes = R.string.nav_calendar,
        selectedIcon = Icons.Filled.DateRange,
        unselectedIcon = Icons.Outlined.DateRange
    ),
    RESULTS(
        titleRes = R.string.nav_results,
        selectedIcon = Icons.Filled.SportsScore,
        unselectedIcon = Icons.Outlined.SportsScore
    ),
    STANDINGS(
        titleRes = R.string.nav_standings,
        selectedIcon = Icons.Filled.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents
    )
}
