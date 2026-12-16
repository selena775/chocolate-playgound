package com.example.chocolate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.createSavedStateHandle
import com.example.chocolate.ui.main.MainScreen
import com.example.chocolate.ui.main.MainScreenViewModel
import com.example.chocolate.ui.theme.ChocolatePlaygroundTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      ChocolatePlaygroundTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          val viewModel = viewModel {
            MainScreenViewModel((application as ChocolateApplication).repository, createSavedStateHandle())
          }
          MainScreen(viewModel)
        }
      }
    }
  }
}
