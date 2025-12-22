package com.example.android_messaging_application.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.android_messaging_application.data.repository.ChatRepository
import com.example.android_messaging_application.data.repository.DecryptedMessage
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatState(
    val chatId: String,
    val myUid: String,
    val messages: List<DecryptedMessage> = emptyList(),
    val input: String = "",
    val error: String? = null
)

class OpenedChatViewModel(
    private val chatId: String,
    private val repo: ChatRepository = ChatRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val myUid = auth.currentUser?.uid.orEmpty()

    private val _state = MutableStateFlow(ChatState(chatId = chatId, myUid = myUid))
    val state: StateFlow<ChatState> = _state.asStateFlow()

    init {
        if (myUid.isBlank()) {
            _state.update { it.copy(error = "Not authorized") }
        } else {

            viewModelScope.launch {
                runCatching {
                    repo.ensureMyPublicKeyPublished(myUid)
                }.onFailure { e ->
                    _state.update { it.copy(error = e.message ?: "Key init failed") }
                }
            }

            viewModelScope.launch {
                repo.observeMessagesDecrypted(chatId = chatId, myUid = myUid).collect { msgs ->
                    _state.update { it.copy(messages = msgs, error = null) }
                }
            }
        }
    }

    fun onInputChange(v: String) = _state.update { it.copy(input = v, error = null) }

    fun send() {
        val text = _state.value.input.trim()
        if (text.isBlank()) return

        viewModelScope.launch {
            runCatching {
                repo.sendMessage(chatId, myUid, text)
            }.onSuccess {
                _state.update { it.copy(input = "") }
            }.onFailure { e ->
                _state.update { it.copy(error = e.message ?: "Send failed") }
            }
        }
    }
}

private class OpenedChatVmFactory(private val chatId: String) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return OpenedChatViewModel(chatId) as T
    }
}


@Composable
fun OpenedChatScreen(
    modifier: Modifier = Modifier,
    chatId: String
) {
    val vm: OpenedChatViewModel = viewModel(factory = OpenedChatVmFactory(chatId))
    val state by vm.state.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Чат", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(state.messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == state.myUid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            modifier = Modifier.padding(10.dp),
                            text = msg.text
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                modifier = Modifier.weight(1f),
                value = state.input,
                onValueChange = vm::onInputChange,
                label = { Text("Повідомлення") },
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = vm::send) { Text("Надіслати") }
        }
    }
}