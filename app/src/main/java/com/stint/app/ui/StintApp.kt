package com.stint.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.stint.app.navigation.StintDestination
import com.stint.feature.calendar.CalendarScreen
import com.stint.feature.home.HomeRoute
import com.stint.feature.livetiming.LiveTimingScreen
import com.stint.feature.standings.StandingsScreen

@Composable
fun StintApp(
    modifier: Modifier = Modifier
) {
    var currentDestination by rememberSaveable { mutableStateOf(StintDestination.HOME) }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            StintDestination.entries.forEach { destination ->
                val isSelected = destination == currentDestination
                item(
                    selected = isSelected,
                    onClick = { currentDestination = destination },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = destination.title
                        )
                    },
                    label = {
                        Text(
                            text = destination.title,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize()
    ) {
        Crossfade(
            targetState = currentDestination,
            label = "ScreenTransition"
        ) { destination ->
            when (destination) {
                StintDestination.HOME -> HomeRoute(modifier = Modifier.fillMaxSize())
                StintDestination.LIVE -> LiveTimingScreen(modifier = Modifier.fillMaxSize())
                StintDestination.CALENDAR -> CalendarScreen(modifier = Modifier.fillMaxSize())
                StintDestination.STANDINGS -> StandingsScreen(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
