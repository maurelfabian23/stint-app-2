package com.stint.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import com.stint.app.navigation.StintDestination
import com.stint.core.designsystem.motion.MotionTokens
import com.stint.core.designsystem.theme.F1Red
import com.stint.feature.calendar.CalendarScreen
import com.stint.feature.home.HomeRoute
import com.stint.feature.livetiming.LiveTimingScreen
import com.stint.feature.standings.StandingsScreen

@Composable
fun StintApp(
    modifier: Modifier = Modifier
) {
    var currentDestination by rememberSaveable { mutableStateOf(StintDestination.HOME) }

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
            StintDestination.entries.forEach { destination ->
                val isSelected = destination == currentDestination
                item(
                    selected = isSelected,
                    onClick = { currentDestination = destination },
                    icon = {
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.15f else 1.0f,
                            animationSpec = MotionTokens.ExpressiveBouncyFloat,
                            label = "nav_icon_scale"
                        )
                        Icon(
                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = destination.title,
                            tint = if (isSelected) F1Red else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.scale(iconScale)
                        )
                    },
                    label = {
                        Text(
                            text = destination.title,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = navSuiteItemColors
                )
            }
        },
        modifier = modifier.fillMaxSize()
    ) {
        AnimatedContent(
            targetState = currentDestination,
            transitionSpec = {
                val enter = fadeIn(
                    animationSpec = MotionTokens.gentleSpring()
                ) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = MotionTokens.spatialSpring()
                )
                val exit = fadeOut(
                    animationSpec = MotionTokens.gentleSpring()
                ) + scaleOut(
                    targetScale = 1.04f,
                    animationSpec = MotionTokens.spatialSpring()
                )
                enter togetherWith exit
            },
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
