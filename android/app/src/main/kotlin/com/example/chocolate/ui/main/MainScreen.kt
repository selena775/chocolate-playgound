package com.example.chocolate.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
  MainScreen(state, viewModel::refresh)
}

@Composable
internal fun MainScreen(
  state: MainScreenUiState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(modifier = modifier) { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
      Text(stringResource(R.string.architecture_label), style = MaterialTheme.typography.bodySmall)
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
          Button(onClick = onRefresh) { Text(stringResource(R.string.retry)) }
        }
        is MainScreenUiState.Success -> {
          Button(onClick = onRefresh) { Text(stringResource(R.string.refresh)) }
          if (state.chocolates.isEmpty()) {
            Text(stringResource(R.string.empty_catalog))
          }
          LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(state.chocolates, key = { it.id }) { ChocolateCard(it) }
          }
        }
      }
    }
  }
}

@Composable
private fun ChocolateCard(chocolate: Chocolate) {
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(chocolate.name, style = MaterialTheme.typography.titleLarge)
      Text(chocolate.description)
      Text(stringResource(R.string.cocoa_percentage, chocolate.cocoaPercentage))
      val price = NumberFormat.getCurrencyInstance().apply {
        currency = Currency.getInstance(chocolate.currency)
      }.format(BigDecimal.valueOf(chocolate.priceInCents.toLong(), 2))
      Text(price, style = MaterialTheme.typography.titleMedium)
    }
  }
}
