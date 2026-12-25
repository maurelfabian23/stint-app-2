package com.stint.app.ui

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextOverflow
import com.stint.app.navigation.StintDestination
import com.stint.core.designsystem.motion.MotionTokens
import com.stint.core.designsystem.theme.F1Red
import com.stint.feature.calendar.CalendarScreen
import com.stint.feature.home.HomeRoute
import com.stint.feature.livetiming.LiveTimingScreen
import com.stint.feature.results.ResultsRoute
import com.stint.feature.standings.StandingsScreen
import kotlinx.coroutines.launch

@Composable
fun StintApp(
    modifier: Modifier = Modifier
) {
    val destinations = remember { StintDestination.entries }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { destinations.size })
    val coroutineScope = rememberCoroutineScope()

    val goTo: (StintDestination) -> Unit = { destination ->
        coroutineScope.launch { pagerState.animateScrollToPage(destinations.indexOf(destination)) }
    }

    // Features don't know each other: a round asked for by the calendar travels through here.
    var requestedResultsRound by rememberSaveable { mutableStateOf<Int?>(null) }

    // Back from any other tab returns to Home first; only from Home does it leave the app.
    BackHandler(enabled = pagerState.currentPage != destinations.indexOf(StintDestination.HOME)) {
        goTo(StintDestination.HOME)
    }

    val navSuiteItemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = F1Red,
            selectedTextColor = F1Red,
            indicatorColor = F1Red.copy(alpha = 0.12f),
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        navigationRailItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = F1Red,
            selectedTextColor = F1Red,
            indicatorColor = F1Red.copy(alpha = 0.12f),
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        navigationDrawerItemColors = NavigationDrawerItemDefaults.colors(
            selectedIconColor = F1Red,
            selectedTextColor = F1Red,
            selectedContainerColor = F1Red.copy(alpha = 0.12f),
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            destinations.forEachIndexed { index, destination ->
                val isSelected = pagerState.currentPage == index
                item(
                    selected = isSelected,
                    onClick = { coroutineScope.launch { pagerState.animateScrollToPage(index) } },
                    icon = {
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.15f else 1.0f,
                            animationSpec = MotionTokens.ExpressiveBouncyFloat,
                            label = "nav_icon_scale"
                        )
                        Icon(
                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = null,
                            tint = if (isSelected) F1Red else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.scale(iconScale)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(destination.titleRes),
                            style = MaterialTheme.typography.labelSmall,
                            // Five tabs: never wrap a label onto a second line.
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navSuiteItemColors
                )
            }
        },
        modifier = modifier.fillMaxSize()
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            when (destinations[page]) {
                StintDestination.HOME -> HomeRoute(
                    onOpenLive = { goTo(StintDestination.LIVE) },
                    onOpenCalendar = { goTo(StintDestination.CALENDAR) },
                    onOpenResults = { goTo(StintDestination.RESULTS) },
                    onOpenStandings = { goTo(StintDestination.STANDINGS) },
                    modifier = Modifier.fillMaxSize()
                )
                StintDestination.LIVE -> LiveTimingScreen(
                    modifier = Modifier.fillMaxSize(),
                    isPageVisible = pagerState.currentPage == page
                )
                StintDestination.CALENDAR -> CalendarScreen(
                    onOpenRaceResults = { round ->
                        requestedResultsRound = round
                        goTo(StintDestination.RESULTS)
                    },
                    modifier = Modifier.fillMaxSize()
                )
                StintDestination.RESULTS -> ResultsRoute(
                    modifier = Modifier.fillMaxSize(),
                    isPageVisible = pagerState.currentPage == page,
                    requestedRound = requestedResultsRound,
                    onRequestedRoundHandled = { requestedResultsRound = null }
                )
                StintDestination.STANDINGS -> StandingsScreen(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
