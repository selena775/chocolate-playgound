package com.example.chocolate.ui.main

import com.example.chocolate.data.Chocolate
import com.example.chocolate.data.ChocolateRepository
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainScreenViewModelTest {
  private val dispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun loadsCatalogue() = runTest(dispatcher) {
    val chocolates = listOf(Chocolate("1", "Dark", "Rich", 70, 450, "AUD"))
    val viewModel = MainScreenViewModel { chocolates }
    assertSame(MainScreenUiState.Loading, viewModel.uiState.value)
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Success(chocolates), viewModel.uiState.value)
  }

  @Test
  fun retriesAfterFailure() = runTest(dispatcher) {
    var attempts = 0
    val viewModel = MainScreenViewModel {
      if (++attempts == 1) throw IOException("Offline")
      emptyList()
    }
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Error("Offline"), viewModel.uiState.value)
    viewModel.refresh()
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Success(emptyList()), viewModel.uiState.value)
    assertEquals(2, attempts)
  }

  @Test
  fun ignoresDuplicateRefreshWhileLoading() = runTest(dispatcher) {
    var attempts = 0
    val viewModel = MainScreenViewModel {
      attempts++
      emptyList()
    }
    viewModel.refresh()
    viewModel.refresh()
    advanceUntilIdle()
    assertEquals(1, attempts)
  }

  @Test
  fun cancellationIsNotDisplayedAsAnError() = runTest(dispatcher) {
    val viewModel = MainScreenViewModel(ChocolateRepository { throw CancellationException() })
    runCurrent()
    assertSame(MainScreenUiState.Loading, viewModel.uiState.value)
  }
}
