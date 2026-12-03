package com.stint.feature.results

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.stint.core.designsystem.theme.StintTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResultsContentTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun render(
        selectedRound: Int? = null,
        detailState: RaceDetailUiState = RaceDetailUiState.Loading,
        onOpen: (Int) -> Unit = {},
        onClose: () -> Unit = {},
        selectedSessionId: String = "race",
        sessionState: SessionResultsUiState = SessionResultsUiState.Loading,
        onSelectSession: (String) -> Unit = {},
        selectedTab: DetailTab = DetailTab.RESULTS,
        lapChartState: LapChartUiState = LapChartUiState.Loading,
        onSelectTab: (DetailTab) -> Unit = {},
        seasons: List<String> = emptyList(),
        onSelectSeason: (String) -> Unit = {}
    ) {
        compose.setContent {
            StintTheme {
                ResultsContent(
                    uiState = ResultsUiState.Success(listOf(weekend(22), weekend(21, winner = null))),
                    selectedRound = selectedRound,
                    detailState = detailState,
                    onOpenWeekend = onOpen,
                    onCloseWeekend = onClose,
                    onRefresh = {},
                    onRetryDetail = {},
                    onRefreshErrorShown = {},
                    selectedSessionId = selectedSessionId,
                    sessionState = sessionState,
                    onSelectSession = onSelectSession,
                    selectedTab = selectedTab,
                    lapChartState = lapChartState,
                    onSelectTab = onSelectTab,
                    seasons = seasons,
                    onSelectSeason = onSelectSeason
                )
            }
        }
    }

    @Test
    fun list_showsWinnersAndPendingRaces_andOpensOne() {
        var opened: Int? = null
        render(onOpen = { opened = it })

        compose.onNodeWithText("Kimi Antonelli").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.results_pending)).assertIsDisplayed()

        compose.onNodeWithText("GP 22").performClick()
        compose.waitForIdle()
        assertEquals(22, opened)
    }

    @Test
    fun detail_offersEverySessionOfTheWeekend() {
        var chosen: String? = null
        render(selectedRound = 22, detailState = RaceDetailUiState.Content(race(22)), onSelectSession = { chosen = it })

        compose.onNodeWithText(context.getString(com.stint.core.designsystem.R.string.session_fp1_short))
            .performScrollTo()
            .performClick()
        compose.waitForIdle()

        assertEquals("fp1", chosen)
    }

    @Test
    fun practiceSession_showsItsTimes() {
        render(
            selectedRound = 22,
            selectedSessionId = "fp1",
            sessionState = SessionResultsUiState.Content(listOf(sessionRow()))
        )

        compose.onNodeWithText("RUS").assertIsDisplayed()
        compose.onNodeWithText("1:22.400").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.results_col_laps)).assertIsDisplayed()
    }

    @Test
    fun detail_hasARaceFlowTab() {
        var tab: DetailTab? = null
        render(selectedRound = 22, onSelectTab = { tab = it })

        compose.onNodeWithText(context.getString(R.string.results_tab_flow)).performClick()
        compose.waitForIdle()

        assertEquals(DetailTab.RACE_FLOW, tab)
    }

    @Test
    fun raceFlow_describesTheChart_andListsTheDrivers() {
        render(
            selectedRound = 22,
            selectedTab = DetailTab.RACE_FLOW,
            lapChartState = LapChartUiState.Content(sampleChart())
        )

        val description = context.getString(
            R.string.results_flow_description,
            context.resources.getQuantityString(R.plurals.results_laps, 3, 3),
            2,
            "ANT"
        )
        compose.onNodeWithContentDescription(description).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.results_flow_all_teams)).assertIsDisplayed()
    }

    @Test
    fun raceFlow_selectingADriverChangesTheFilterLabel() {
        render(
            selectedRound = 22,
            selectedTab = DetailTab.RACE_FLOW,
            lapChartState = LapChartUiState.Content(sampleChart())
        )

        compose.onAllNodesWithText("RUS")[0].performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText(context.getString(R.string.results_flow_all_teams)).assertDoesNotExist()
    }

    @Test
    fun detail_showsTheCircuitBelowTheClassification() {
        render(selectedRound = 22, detailState = RaceDetailUiState.Content(race(22), sampleCircuit()))

        // The vertical list (the session chips are a horizontal one).
        compose.onNode(
            hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        ).performScrollToNode(hasText(context.getString(R.string.results_circuit_attribution, 2026)))

        compose.onNodeWithContentDescription(context.getString(R.string.results_circuit_description, "Circuit 22"))
            .assertExists()
    }

    @Test
    fun list_offersEarlierSeasons() {
        var chosen: String? = null
        render(seasons = listOf("2026", "2025", "2024", "2023"), onSelectSeason = { chosen = it })

        compose.onNodeWithText("2024").performClick()
        compose.waitForIdle()

        assertEquals("2024", chosen)
    }

    @Test
    fun detail_showsTheClassification_andGoesBack() {
        var closed = 0
        render(selectedRound = 22, detailState = RaceDetailUiState.Content(race(22)), onClose = { closed++ })

        compose.onNodeWithText(context.getString(R.string.results_podium)).assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.results_back)).performClick()
        assertEquals(1, closed)
    }
}
