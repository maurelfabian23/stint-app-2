package com.stint.feature.standings

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.stint.core.designsystem.theme.StintTheme
import com.stint.core.model.DataError
import com.stint.core.model.DriverStanding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * UI states of the standings screen (Compose on the JVM with Robolectric). Texts are read from the
 * resources, so the tests do not depend on the device language.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StandingsContentTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun text(id: Int) = context.getString(id)

    private fun render(
        state: StandingsUiState,
        onTabSelected: (StandingsTab) -> Unit = {},
        onRefresh: () -> Unit = {}
    ) {
        compose.setContent {
            StintTheme {
                StandingsContent(
                    uiState = state,
                    onTabSelected = onTabSelected,
                    onRefresh = onRefresh,
                    onRefreshErrorShown = {}
                )
            }
        }
    }

    @Test
    fun error_explainsTheCauseAndRetries_withoutShowingTheTechnicalMessage() {
        var retries = 0
        render(StandingsUiState.Error("java.net.UnknownHostException: api.jolpi.ca", DataError.Network), onRefresh = { retries++ })

        compose.onNodeWithText(text(com.stint.core.designsystem.R.string.error_network)).assertIsDisplayed()
        compose.onNodeWithText("java.net.UnknownHostException: api.jolpi.ca").assertDoesNotExist()

        compose.onNodeWithText(text(com.stint.core.designsystem.R.string.action_retry)).performClick()
        assertEquals(1, retries)
    }

    @Test
    fun success_withoutDrivers_showsTheEmptyMessage() {
        render(StandingsUiState.Success(drivers = emptyList(), constructors = emptyList()))

        compose.onNodeWithText(text(R.string.standings_empty_drivers)).assertIsDisplayed()
    }

    @Test
    fun success_showsDriversAndSwitchesTab() {
        var selected: StandingsTab? = null
        render(
            StandingsUiState.Success(drivers = listOf(driver()), constructors = emptyList()),
            onTabSelected = { selected = it }
        )

        // The card shows the given name and the family name (upper case) as separate texts.
        compose.onNodeWithText("NORRIS").assertIsDisplayed()

        compose.onNodeWithText(text(R.string.standings_tab_constructors)).performClick()
        assertTrue(selected == StandingsTab.CONSTRUCTORS)
    }

    private fun driver() = DriverStanding(
        position = 1,
        positionText = "1",
        points = 100f,
        wins = 3,
        driverId = "norris",
        permanentNumber = "4",
        code = "NOR",
        givenName = "Lando",
        familyName = "Norris",
        nationality = "British",
        constructorId = "mclaren",
        constructorName = "McLaren"
    )
}
