package com.example.chocolate.ui.main

import androidx.lifecycle.SavedStateHandle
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
    val viewModel = MainScreenViewModel(repository { chocolates })
    assertSame(MainScreenUiState.Loading, viewModel.uiState.value)
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Success(chocolates), viewModel.uiState.value)
  }

  @Test
  fun retriesAfterFailure() = runTest(dispatcher) {
    var attempts = 0
    val viewModel = MainScreenViewModel(repository {
      if (++attempts == 1) throw IOException("Offline")
      emptyList()
    })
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
    val viewModel = MainScreenViewModel(repository {
      attempts++
      emptyList()
    })
    viewModel.refresh()
    viewModel.refresh()
    advanceUntilIdle()
    assertEquals(1, attempts)
  }

  @Test
  fun cancellationIsNotDisplayedAsAnError() = runTest(dispatcher) {
    val viewModel = MainScreenViewModel(repository { throw CancellationException() })
    runCurrent()
    assertSame(MainScreenUiState.Loading, viewModel.uiState.value)
  }

  @Test
  fun selectionLoadsDetailAndBackReturnsToCatalogue() = runTest(dispatcher) {
    val chocolate = Chocolate("1", "Dark", "Rich", 70, 450, "AUD")
    val requestedIds = mutableListOf<String>()
    val viewModel = MainScreenViewModel(repository(detail = { id ->
      requestedIds.add(id)
      chocolate
    }))
    advanceUntilIdle()
    viewModel.selectChocolate("1")
    assertSame(ChocolateDetailUiState.Loading, viewModel.detailState.value)
    advanceUntilIdle()
    assertEquals(listOf("1"), requestedIds)
    assertEquals(ChocolateDetailUiState.Success(chocolate), viewModel.detailState.value)
    viewModel.closeDetail()
    assertEquals(null, viewModel.selectedChocolateId.value)
    assertEquals(MainScreenUiState.Success(emptyList()), viewModel.uiState.value)
  }

  @Test
  fun detailErrorsCanBeRetriedAndMissingItemsAreShown() = runTest(dispatcher) {
    var attempts = 0
    val viewModel = MainScreenViewModel(repository(detail = {
      if (++attempts == 1) throw IOException("Offline")
      null
    }))
    viewModel.selectChocolate("missing")
    advanceUntilIdle()
    assertEquals(ChocolateDetailUiState.Error("Offline"), viewModel.detailState.value)
    viewModel.retryDetail()
    advanceUntilIdle()
    assertSame(ChocolateDetailUiState.NotFound, viewModel.detailState.value)
    assertEquals(2, attempts)
  }

  @Test
  fun restoresSelectedChocolate() = runTest(dispatcher) {
    val chocolate = Chocolate("1", "Dark", "Rich", 70, 450, "AUD")
    val handle = SavedStateHandle(mapOf("selectedChocolateId" to "1"))
    val viewModel = MainScreenViewModel(repository(detail = { chocolate }), handle)
    advanceUntilIdle()
    assertEquals("1", viewModel.selectedChocolateId.value)
    assertEquals(ChocolateDetailUiState.Success(chocolate), viewModel.detailState.value)
  }

  private fun repository(
    detail: suspend (String) -> Chocolate? = { null },
    list: suspend () -> List<Chocolate> = { emptyList() },
  ): ChocolateRepository = object : ChocolateRepository {
    override suspend fun getChocolates(): List<Chocolate> = list()
    override suspend fun getChocolateById(id: String): Chocolate? = detail(id)
  }
}
