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
    composeTestRule.setContent {
      ChocolatePlaygroundTheme {
        MainScreen(
          MainScreenUiState.Success(listOf(Chocolate("1", "Dark", "Rich", 70, 450, "AUD"))),
          onRefresh = { refreshed = true },
        )
      }
    }
    composeTestRule.onNodeWithText("Dark").assertExists()
    composeTestRule.onNodeWithText("70% cocoa").assertExists()
    composeTestRule.onNodeWithText("Refresh").performClick()
    assertTrue(refreshed)
  }

  @Test
  fun displaysErrorAndRetryAction() {
    var retried = false
    composeTestRule.setContent {
      ChocolatePlaygroundTheme {
        MainScreen(MainScreenUiState.Error("Offline"), onRefresh = { retried = true })
      }
    }
    composeTestRule.onNodeWithText("Offline").assertExists()
    composeTestRule.onNodeWithText("Retry").performClick()
    assertTrue(retried)
  }
}
