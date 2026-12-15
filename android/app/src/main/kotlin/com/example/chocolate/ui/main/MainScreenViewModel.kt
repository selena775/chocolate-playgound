package com.example.chocolate.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chocolate.data.Chocolate
import com.example.chocolate.data.ChocolateRepository
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainScreenViewModel(private val repository: ChocolateRepository) : ViewModel() {
  private val mutableUiState = MutableStateFlow<MainScreenUiState>(MainScreenUiState.Loading)
  val uiState = mutableUiState.asStateFlow()
  private var loadJob: Job? = null

  init {
    refresh()
  }

  fun refresh() {
    if (loadJob?.isActive == true) return
    loadJob = viewModelScope.launch {
      mutableUiState.value = MainScreenUiState.Loading
      mutableUiState.value = try {
        MainScreenUiState.Success(repository.getChocolates())
      } catch (exception: IOException) {
        MainScreenUiState.Error(exception.message ?: "Unable to load the chocolate catalogue.")
      }
    }
  }
}

sealed interface MainScreenUiState {
  data object Loading : MainScreenUiState
  data class Error(val message: String) : MainScreenUiState
  data class Success(val chocolates: List<Chocolate>) : MainScreenUiState
}
