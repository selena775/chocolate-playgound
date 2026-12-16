package com.example.chocolate.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.chocolate.data.Chocolate
import com.example.chocolate.data.NewChocolate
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
          onAddChocolate = {},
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
        MainScreen(MainScreenUiState.Error("Offline"), onRefresh = { retried = true }, onChocolateClick = {}, onAddChocolate = {})
      }
    }
    composeTestRule.onNodeWithText("Offline").assertExists()
    composeTestRule.onNodeWithText("Retry").performClick()
    assertTrue(retried)
  }

  @Test
  fun addFormValidatesAndSubmitsChocolate() {
    var submitted: NewChocolate? = null
    composeTestRule.setContent {
      ChocolatePlaygroundTheme {
        AddChocolateScreen(CreateChocolateUiState.Idle, onBack = {}, onSave = { submitted = it })
      }
    }
    composeTestRule.onNodeWithText("Save").performScrollTo().performClick()
    composeTestRule.onNodeWithText(
      "Enter a name and description, cocoa from 0 to 100, a non-negative price in cents, and a three-letter uppercase currency code."
    ).assertExists()
    composeTestRule.onNodeWithText("Name").performScrollTo().performTextInput("Dark")
    composeTestRule.onNodeWithText("Description").performScrollTo().performTextInput("Rich")
    composeTestRule.onNodeWithText("Cocoa percentage (0–100)").performScrollTo().performTextInput("70")
    composeTestRule.onNodeWithText("Price in cents").performScrollTo().performTextInput("450")
    composeTestRule.onNodeWithText("Save").performScrollTo().performClick()
    assertTrue(submitted == NewChocolate("Dark", "Rich", 70, 450, "AUD"))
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
