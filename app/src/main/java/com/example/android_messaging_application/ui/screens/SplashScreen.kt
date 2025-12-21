package com.example.android_messaging_application.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

sealed interface SplashDestination {
    object Auth : SplashDestination
    object Chats : SplashDestination
}

data class SplashState(
    val isLoading: Boolean = true,
    val destination: SplashDestination? = null
)

class SplashViewModel(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _state = MutableStateFlow(SplashState())
    val state: StateFlow<SplashState> = _state

    init {
        resolveStartDestination()
    }

    private fun resolveStartDestination() {
        viewModelScope.launch {
            delay(600)

            val destination = if (auth.currentUser != null) {
                SplashDestination.Chats
            } else {
                SplashDestination.Auth
            }

            _state.update {
                it.copy(
                    isLoading = false,
                    destination = destination
                )
            }
        }
    }
}

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    viewModel: SplashViewModel = viewModel(),
    onNavigateToAuth: () -> Unit,
    onNavigateToChats: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.destination) {
        when (state.destination) {
            SplashDestination.Auth -> onNavigateToAuth()
            SplashDestination.Chats -> onNavigateToChats()
            null -> Unit
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "SecureChat",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator()
        }
    }
}