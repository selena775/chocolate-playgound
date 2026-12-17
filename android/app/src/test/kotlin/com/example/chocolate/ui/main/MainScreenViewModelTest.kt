package com.example.chocolate.ui.main

import androidx.lifecycle.SavedStateHandle
import com.example.chocolate.data.Chocolate
import com.example.chocolate.data.ChocolateRepository
import com.example.chocolate.data.NewChocolate
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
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
    viewModel.retrySubscription()
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Success(emptyList()), viewModel.uiState.value)
    assertEquals(2, attempts)
  }

  @Test
  fun retryRestartsSubscription() = runTest(dispatcher) {
    var attempts = 0
    val viewModel = MainScreenViewModel(repository {
      attempts++
      emptyList()
    })
    viewModel.retrySubscription()
    viewModel.retrySubscription()
    advanceUntilIdle()
    assertEquals(1, attempts)
    viewModel.retrySubscription()
    advanceUntilIdle()
    assertEquals(2, attempts)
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

  @Test
  fun subscriptionUpdatesCatalogueAndRetryReconnectsAfterFailure() = runTest(dispatcher) {
    val first = Chocolate("1", "Dark", "Rich", 70, 450, "AUD")
    val second = Chocolate("2", "Milk", "Smooth", 35, 350, "AUD")
    val updates = MutableSharedFlow<List<Chocolate>>(replay = 1)
    updates.emit(listOf(first))
    var connections = 0
    val viewModel = MainScreenViewModel(repository(observe = {
      connections++
      if (connections == 1) flow { throw IOException("Disconnected") } else updates
    }))
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Error("Disconnected"), viewModel.uiState.value)
    viewModel.retrySubscription()
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Success(listOf(first)), viewModel.uiState.value)
    updates.emit(listOf(first, second))
    runCurrent()
    assertEquals(MainScreenUiState.Success(listOf(first, second)), viewModel.uiState.value)
    assertEquals(2, connections)
  }

  @Test
  fun completedSubscriptionIsReportedAsAnError() = runTest(dispatcher) {
    val viewModel = MainScreenViewModel(repository(observe = { flow { emit(emptyList()) } }))
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Error("The catalogue subscription ended. Please retry."), viewModel.uiState.value)
  }

  @Test
  fun fetchRunsQueryWithoutRestartingSubscription() = runTest(dispatcher) {
    val first = Chocolate("1", "Dark", "Rich", 70, 450, "AUD")
    val second = Chocolate("2", "Milk", "Smooth", 35, 350, "AUD")
    val updates = MutableSharedFlow<List<Chocolate>>(replay = 1)
    updates.emit(listOf(first))
    var connections = 0
    var queries = 0
    val viewModel = MainScreenViewModel(repository(
      observe = { connections++; updates },
      list = { queries++; listOf(second) },
    ))
    advanceUntilIdle()
    viewModel.fetchChocolates()
    viewModel.fetchChocolates()
    advanceUntilIdle()
    assertEquals(1, queries)
    assertEquals(1, connections)
    assertEquals(MainScreenUiState.Success(listOf(second)), viewModel.uiState.value)
    assertEquals(CatalogQueryUiState.Idle, viewModel.queryState.value)
    updates.emit(listOf(first, second))
    runCurrent()
    assertEquals(MainScreenUiState.Success(listOf(first, second)), viewModel.uiState.value)
  }

  @Test
  fun subscriptionUpdateIsNotOverwrittenByEarlierQuery() = runTest(dispatcher) {
    val old = Chocolate("1", "Dark", "Rich", 70, 450, "AUD")
    val latest = Chocolate("2", "Milk", "Smooth", 35, 350, "AUD")
    val updates = MutableSharedFlow<List<Chocolate>>(replay = 1)
    updates.emit(listOf(old))
    val response = CompletableDeferred<List<Chocolate>>()
    val viewModel = MainScreenViewModel(repository(observe = { updates }, list = { response.await() }))
    advanceUntilIdle()
    viewModel.fetchChocolates()
    runCurrent()
    assertEquals(CatalogQueryUiState.Loading, viewModel.queryState.value)
    updates.emit(listOf(latest))
    runCurrent()
    response.complete(listOf(old))
    advanceUntilIdle()
    assertEquals(MainScreenUiState.Success(listOf(latest)), viewModel.uiState.value)
    assertEquals(CatalogQueryUiState.Idle, viewModel.queryState.value)
  }

  @Test
  fun queryErrorDoesNotDisconnectSubscription() = runTest(dispatcher) {
    val updates = MutableSharedFlow<List<Chocolate>>(replay = 1)
    updates.emit(emptyList())
    val chocolate = Chocolate("1", "Dark", "Rich", 70, 450, "AUD")
    val viewModel = MainScreenViewModel(repository(
      observe = { updates },
      list = { throw IOException("Query failed") },
    ))
    advanceUntilIdle()
    viewModel.fetchChocolates()
    advanceUntilIdle()
    assertEquals(CatalogQueryUiState.Error("Query failed"), viewModel.queryState.value)
    assertEquals(MainScreenUiState.Success(emptyList()), viewModel.uiState.value)
    updates.emit(listOf(chocolate))
    runCurrent()
    assertEquals(MainScreenUiState.Success(listOf(chocolate)), viewModel.uiState.value)
  }

  @Test
  fun successfulCreateReceivesCatalogueUpdateAndPreventsDuplicateSubmissions() = runTest(dispatcher) {
    val input = NewChocolate("Dark", "Rich", 70, 450, "AUD")
    val chocolate = Chocolate("new", "Dark", "Rich", 70, 450, "AUD")
    var creates = 0
    var listCalls = 0
    val updates = MutableSharedFlow<List<Chocolate>>(replay = 1)
    updates.emit(emptyList())
    val viewModel = MainScreenViewModel(repository(
      create = {
        assertEquals(input, it)
        creates++
        updates.emit(listOf(chocolate))
        chocolate
      },
      observe = { updates },
      list = {
        listCalls++
        if (creates > 0) listOf(chocolate) else emptyList()
      },
    ))
    advanceUntilIdle()
    viewModel.openAddChocolate()
    viewModel.createChocolate(input)
    viewModel.createChocolate(input)
    viewModel.closeAddChocolate()
    assertEquals(true, viewModel.isAddingChocolate.value)
    assertSame(CreateChocolateUiState.Saving, viewModel.createState.value)
    advanceUntilIdle()
    assertEquals(1, creates)
    assertEquals(0, listCalls)
    assertEquals(false, viewModel.isAddingChocolate.value)
    assertEquals(MainScreenUiState.Success(listOf(chocolate)), viewModel.uiState.value)
  }

  @Test
  fun failedCreateKeepsFormOpenAndReportsError() = runTest(dispatcher) {
    val viewModel = MainScreenViewModel(repository(create = { throw IOException("Offline") }))
    viewModel.openAddChocolate()
    viewModel.createChocolate(NewChocolate("Dark", "Rich", 70, 450, "AUD"))
    advanceUntilIdle()
    assertEquals(true, viewModel.isAddingChocolate.value)
    assertEquals(CreateChocolateUiState.Error("Offline"), viewModel.createState.value)
    viewModel.closeAddChocolate()
    assertEquals(false, viewModel.isAddingChocolate.value)
  }

  @Test
  fun restoresAddScreen() = runTest(dispatcher) {
    val viewModel = MainScreenViewModel(repository(), SavedStateHandle(mapOf("isAddingChocolate" to true)))
    assertEquals(true, viewModel.isAddingChocolate.value)
  }

  private fun repository(
    detail: suspend (String) -> Chocolate? = { null },
    create: suspend (NewChocolate) -> Chocolate = { error("Unexpected create") },
    observe: (() -> Flow<List<Chocolate>>)? = null,
    list: suspend () -> List<Chocolate> = { emptyList() },
  ): ChocolateRepository = object : ChocolateRepository {
    override suspend fun getChocolates(): List<Chocolate> = list()
    override fun observeChocolates(): Flow<List<Chocolate>> = observe?.invoke() ?: flow {
      emit(list())
      awaitCancellation()
    }
    override suspend fun getChocolateById(id: String): Chocolate? = detail(id)
    override suspend fun createChocolate(chocolate: NewChocolate): Chocolate = create(chocolate)
  }
}
