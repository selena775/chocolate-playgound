package com.example.chocolate.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.chocolate.data.Chocolate
import com.example.chocolate.data.ChocolateRepository
import com.example.chocolate.data.NewChocolate
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainScreenViewModel(
  private val repository: ChocolateRepository,
  private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
  private val mutableUiState = MutableStateFlow<MainScreenUiState>(MainScreenUiState.Loading)
  val uiState = mutableUiState.asStateFlow()
  private val mutableDetailState = MutableStateFlow<ChocolateDetailUiState>(ChocolateDetailUiState.Loading)
  val detailState = mutableDetailState.asStateFlow()
  val selectedChocolateId = savedStateHandle.getStateFlow<String?>("selectedChocolateId", null)
  val isAddingChocolate = savedStateHandle.getStateFlow("isAddingChocolate", false)
  private val mutableCreateState = MutableStateFlow<CreateChocolateUiState>(CreateChocolateUiState.Idle)
  val createState = mutableCreateState.asStateFlow()
  private var loadJob: Job? = null
  private var detailJob: Job? = null
  private var createJob: Job? = null

  init {
    refresh()
    selectedChocolateId.value?.let { loadDetail(it) }
  }

  fun refresh() {
    loadJob?.cancel()
    mutableUiState.value = MainScreenUiState.Loading
    loadJob = viewModelScope.launch {
      try {
        repository.observeChocolates().collect {
          mutableUiState.value = MainScreenUiState.Success(it)
        }
        mutableUiState.value = MainScreenUiState.Error("The catalogue subscription ended. Please retry.")
      } catch (exception: IOException) {
        mutableUiState.value = MainScreenUiState.Error(exception.message ?: "Unable to load the chocolate catalogue.")
      }
    }
  }

  fun selectChocolate(id: String) {
    savedStateHandle["selectedChocolateId"] = id
    loadDetail(id)
  }

  fun retryDetail() {
    selectedChocolateId.value?.let { loadDetail(it) }
  }

  fun closeDetail() {
    detailJob?.cancel()
    savedStateHandle["selectedChocolateId"] = null
  }

  fun openAddChocolate() {
    mutableCreateState.value = CreateChocolateUiState.Idle
    savedStateHandle["isAddingChocolate"] = true
  }

  fun closeAddChocolate() {
    if (createJob?.isActive == true) return
    savedStateHandle["isAddingChocolate"] = false
    mutableCreateState.value = CreateChocolateUiState.Idle
  }

  fun createChocolate(chocolate: NewChocolate) {
    if (createJob?.isActive == true) return
    mutableCreateState.value = CreateChocolateUiState.Saving
    createJob = viewModelScope.launch {
      try {
        repository.createChocolate(chocolate)
        savedStateHandle["isAddingChocolate"] = false
        mutableCreateState.value = CreateChocolateUiState.Idle
      } catch (exception: IOException) {
        mutableCreateState.value = CreateChocolateUiState.Error(
          exception.message ?: "Unable to add the chocolate."
        )
      }
    }
  }

  private fun loadDetail(id: String) {
    detailJob?.cancel()
    mutableDetailState.value = ChocolateDetailUiState.Loading
    detailJob = viewModelScope.launch {
      mutableDetailState.value = try {
        repository.getChocolateById(id)?.let(ChocolateDetailUiState::Success)
          ?: ChocolateDetailUiState.NotFound
      } catch (exception: IOException) {
        ChocolateDetailUiState.Error(exception.message ?: "Unable to load the chocolate.")
      }
    }
  }
}

sealed interface MainScreenUiState {
  data object Loading : MainScreenUiState
  data class Error(val message: String) : MainScreenUiState
  data class Success(val chocolates: List<Chocolate>) : MainScreenUiState
}

sealed interface ChocolateDetailUiState {
  data object Loading : ChocolateDetailUiState
  data object NotFound : ChocolateDetailUiState
  data class Error(val message: String) : ChocolateDetailUiState
  data class Success(val chocolate: Chocolate) : ChocolateDetailUiState
}

sealed interface CreateChocolateUiState {
  data object Idle : CreateChocolateUiState
  data object Saving : CreateChocolateUiState
  data class Error(val message: String) : CreateChocolateUiState
}
