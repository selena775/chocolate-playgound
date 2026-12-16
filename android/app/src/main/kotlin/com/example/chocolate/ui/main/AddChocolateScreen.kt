package com.example.chocolate.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.chocolate.R
import com.example.chocolate.data.NewChocolate

@Composable
internal fun AddChocolateScreen(
  state: CreateChocolateUiState,
  onBack: () -> Unit,
  onSave: (NewChocolate) -> Unit,
) {
  var name by rememberSaveable { mutableStateOf("") }
  var description by rememberSaveable { mutableStateOf("") }
  var cocoa by rememberSaveable { mutableStateOf("") }
  var price by rememberSaveable { mutableStateOf("") }
  var currency by rememberSaveable { mutableStateOf("AUD") }
  var showValidationError by rememberSaveable { mutableStateOf(false) }
  val saving = state == CreateChocolateUiState.Saving

  Scaffold { padding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(padding).imePadding()
        .verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Button(onClick = onBack, enabled = !saving) { Text(stringResource(R.string.back)) }
      Text(stringResource(R.string.add_chocolate), style = MaterialTheme.typography.headlineMedium)
      OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(stringResource(R.string.chocolate_name)) }, singleLine = true)
      OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(stringResource(R.string.chocolate_description)) })
      OutlinedTextField(cocoa, { cocoa = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(stringResource(R.string.cocoa_input)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
      OutlinedTextField(price, { price = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(stringResource(R.string.price_input)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
      OutlinedTextField(currency, { currency = it }, Modifier.fillMaxWidth(), enabled = !saving,
        label = { Text(stringResource(R.string.currency_input)) }, singleLine = true)
      if (showValidationError) {
        Text(stringResource(R.string.invalid_chocolate_input), color = MaterialTheme.colorScheme.error)
      }
      if (state is CreateChocolateUiState.Error) {
        Text(state.message, color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.create_error_hint))
      }
      Button(
        enabled = !saving,
        onClick = {
          val cocoaValue = cocoa.toIntOrNull()
          val priceValue = price.toIntOrNull()
          val valid = name.isNotBlank() && description.isNotBlank() &&
            cocoaValue != null && cocoaValue in 0..100 &&
            priceValue != null && priceValue >= 0 && currency.matches(Regex("[A-Z]{3}"))
          showValidationError = !valid
          if (valid) {
            onSave(NewChocolate(name.trim(), description.trim(), cocoaValue, priceValue, currency))
          }
        },
      ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
    }
  }
}
