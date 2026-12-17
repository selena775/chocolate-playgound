package com.example.chocolate.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chocolate.R
import com.example.chocolate.data.Chocolate
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency

@Composable
fun MainScreen(viewModel: MainScreenViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val queryState by viewModel.queryState.collectAsStateWithLifecycle()
  val selectedId by viewModel.selectedChocolateId.collectAsStateWithLifecycle()
  val detailState by viewModel.detailState.collectAsStateWithLifecycle()
  val isAdding by viewModel.isAddingChocolate.collectAsStateWithLifecycle()
  val createState by viewModel.createState.collectAsStateWithLifecycle()
  val stateHolder = rememberSaveableStateHolder()
  if (isAdding) {
    BackHandler { viewModel.closeAddChocolate() }
    AddChocolateScreen(createState, viewModel::closeAddChocolate, viewModel::createChocolate)
  } else if (selectedId == null) {
    stateHolder.SaveableStateProvider("catalogue") {
      MainScreen(
        state, queryState, viewModel::fetchChocolates, viewModel::retrySubscription,
        viewModel::selectChocolate, viewModel::openAddChocolate,
      )
    }
  } else {
    BackHandler(onBack = viewModel::closeDetail)
    ChocolateDetailScreen(detailState, viewModel::closeDetail, viewModel::retryDetail)
  }
}

@Composable
internal fun MainScreen(
  state: MainScreenUiState,
  queryState: CatalogQueryUiState,
  onFetch: () -> Unit,
  onRetrySubscription: () -> Unit,
  onChocolateClick: (String) -> Unit,
  onAddChocolate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(modifier = modifier) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
      Text(stringResource(R.string.architecture_label), style = MaterialTheme.typography.bodySmall)
      Button(onClick = onAddChocolate) { Text(stringResource(R.string.add_chocolate)) }
      when (state) {
        MainScreenUiState.Loading -> Box(
          modifier = Modifier.fillMaxWidth().weight(1f),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
        is MainScreenUiState.Error -> {
          Text(state.message, color = MaterialTheme.colorScheme.error)
          Text(stringResource(R.string.connection_hint))
          Button(onClick = onRetrySubscription) { Text(stringResource(R.string.retry)) }
        }
        is MainScreenUiState.Success -> {
          Button(onClick = onFetch, enabled = queryState != CatalogQueryUiState.Loading) {
            Text(stringResource(R.string.fetch_chocolates))
          }
          if (queryState is CatalogQueryUiState.Error) {
            Text(queryState.message, color = MaterialTheme.colorScheme.error)
          }
          if (state.chocolates.isEmpty()) {
            Text(stringResource(R.string.empty_catalog))
          }
          LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(state.chocolates, key = { it.id }) { chocolate ->
              ChocolateCard(chocolate, onClick = { onChocolateClick(chocolate.id) })
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChocolateCard(chocolate: Chocolate, onClick: () -> Unit) {
  Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    ChocolateContent(chocolate, Modifier.padding(16.dp))
  }
}

@Composable
internal fun ChocolateDetailScreen(
  state: ChocolateDetailUiState,
  onBack: () -> Unit,
  onRetry: () -> Unit,
) {
  Scaffold { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Button(onClick = onBack) { Text(stringResource(R.string.back)) }
      when (state) {
        ChocolateDetailUiState.Loading -> Box(
          modifier = Modifier.fillMaxWidth().weight(1f),
          contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }
        ChocolateDetailUiState.NotFound -> Text(stringResource(R.string.chocolate_not_found))
        is ChocolateDetailUiState.Error -> {
          Text(state.message, color = MaterialTheme.colorScheme.error)
          Text(stringResource(R.string.connection_hint))
          Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
        is ChocolateDetailUiState.Success -> Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
        ) {
          ChocolateContent(state.chocolate)
        }
      }
    }
  }
}

@Composable
private fun ChocolateContent(chocolate: Chocolate, modifier: Modifier = Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(chocolate.name, style = MaterialTheme.typography.titleLarge)
    Text(chocolate.description)
    Text(stringResource(R.string.cocoa_percentage, chocolate.cocoaPercentage))
    val price = NumberFormat.getCurrencyInstance().apply {
      currency = Currency.getInstance(chocolate.currency)
    }.format(BigDecimal.valueOf(chocolate.priceInCents.toLong(), 2))
    Text(price, style = MaterialTheme.typography.titleMedium)
  }
}
