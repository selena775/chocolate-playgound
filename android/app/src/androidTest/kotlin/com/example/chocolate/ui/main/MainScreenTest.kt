package com.example.chocolate.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.chocolate.data.Chocolate
import com.example.chocolate.ui.theme.ChocolatePlaygroundTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun displaysChocolateAndRefreshAction() {
    var refreshed = false
    var selectedId: String? = null
    composeTestRule.setContent {
      ChocolatePlaygroundTheme {
        MainScreen(
          MainScreenUiState.Success(listOf(Chocolate("1", "Dark", "Rich", 70, 450, "AUD"))),
          onRefresh = { refreshed = true },
          onChocolateClick = { selectedId = it },
        )
      }
    }
    composeTestRule.onNodeWithText("Dark").assertExists()
    composeTestRule.onNodeWithText("70% cocoa").assertExists()
    composeTestRule.onNodeWithText("Dark").performClick()
    assertTrue(selectedId == "1")
    composeTestRule.onNodeWithText("Refresh").performClick()
    assertTrue(refreshed)
  }

  @Test
  fun displaysErrorAndRetryAction() {
    var retried = false
    composeTestRule.setContent {
      ChocolatePlaygroundTheme {
        MainScreen(MainScreenUiState.Error("Offline"), onRefresh = { retried = true }, onChocolateClick = {})
      }
    }
    composeTestRule.onNodeWithText("Offline").assertExists()
    composeTestRule.onNodeWithText("Retry").performClick()
    assertTrue(retried)
  }

  @Test
  fun detailDisplaysChocolateAndBackAction() {
    var back = false
    composeTestRule.setContent {
      ChocolatePlaygroundTheme {
        ChocolateDetailScreen(
          ChocolateDetailUiState.Success(Chocolate("1", "Dark", "Rich", 70, 450, "AUD")),
          onBack = { back = true },
          onRetry = {},
        )
      }
    }
    composeTestRule.onNodeWithText("Dark").assertExists()
    composeTestRule.onNodeWithText("Rich").assertExists()
    composeTestRule.onNodeWithText("Back").performClick()
    assertTrue(back)
  }
}
