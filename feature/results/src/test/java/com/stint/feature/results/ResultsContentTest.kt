package com.stint.feature.results

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        onClose: () -> Unit = {}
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
                    onRefreshErrorShown = {}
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
    fun detail_showsTheClassification_andGoesBack() {
        var closed = 0
        render(selectedRound = 22, detailState = RaceDetailUiState.Content(race(22)), onClose = { closed++ })

        compose.onNodeWithText(context.getString(R.string.results_podium)).assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.results_back)).performClick()
        assertEquals(1, closed)
    }
}
