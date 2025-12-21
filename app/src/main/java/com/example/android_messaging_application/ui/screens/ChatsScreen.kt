package com.example.android_messaging_application.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.android_messaging_application.data.model.ChatDto
import com.example.android_messaging_application.data.repository.ChatRepository
import com.example.android_messaging_application.data.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatsState(
    val isLoading: Boolean = true,
    val myUid: String = "",
    val chats: List<Pair<String, ChatDto>> = emptyList(),
    val searchEmail: String = "",
    val isCreatingChat: Boolean = false,
    val error: String? = null
)

class ChatsViewModel(
    private val repo: ChatRepository = ChatRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(
        ChatsState(myUid = auth.currentUser?.uid.orEmpty())
    )
    val state: StateFlow<ChatsState> = _state.asStateFlow()

    init {
        val uid = _state.value.myUid
        if (uid.isNotBlank()) {
            viewModelScope.launch {
                repo.observeChats(uid).collect { list ->
                    val newList = list.map { chat ->
                        chat.copy(
                            second = chat.second.copy(participants = chat.second.participants.map { participantId ->
                                userRepository.getUser(participantId)?.displayName ?: "test"
                            })
                        )
                    }
                    _state.update { it.copy(isLoading = false, chats = newList) }
                }

            }
        } else {
            _state.update { it.copy(isLoading = false, error = "Not authorized") }
        }
    }

    fun onSearchEmailChange(v: String) = _state.update { it.copy(searchEmail = v, error = null) }

    fun createChatByEmail(onOpenChat: (String) -> Unit) {
        val myUid = _state.value.myUid
        val email = _state.value.searchEmail.trim()

        if (email.isBlank()) {
            _state.update { it.copy(error = "Вкажіть email користувача") }
            return
        }

        _state.update { it.copy(isCreatingChat = true, error = null) }

        viewModelScope.launch {
            runCatching {
                val user = repo.findUserByEmail(email) ?: error("Користувача не знайдено")
                if (user.uid == myUid) error("Не можна створити чат із самим собою")
                repo.ensureChat(myUid, user.uid)
            }.onSuccess { chatId ->
                _state.update { it.copy(isCreatingChat = false) }
                onOpenChat(chatId)
            }.onFailure { e ->
                _state.update { it.copy(isCreatingChat = false, error = e.message ?: "Помилка") }
            }
        }
    }
}

@Composable
fun ChatsScreen(
    modifier: Modifier = Modifier,
    vm: ChatsViewModel = viewModel(),
    onOpenChat: (chatId: String) -> Unit
) {
    val state by vm.state.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Чати", style = MaterialTheme.typography.headlineSmall)

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.searchEmail,
            onValueChange = vm::onSearchEmailChange,
            label = { Text("Email користувача") },
            singleLine = true
        )

        Spacer(Modifier.height(8.dp))

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isCreatingChat,
            onClick = { vm.createChatByEmail(onOpenChat) }
        ) {
            Text(if (state.isCreatingChat) "Створення…" else "Написати")
        }

        state.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(12.dp))

        if (state.isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize()
        ) {
            items(state.chats, key = { it.first }) { (chatId, chat) ->
                val title = chat.participants.joinToString(" • ")
                val subtitle = chat.lastMessagePreview.orEmpty().ifBlank { "Немає повідомлень" }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChat(chatId) }
                        .padding(vertical = 12.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(subtitle, style = MaterialTheme.typography.titleSmall)
                }

                Divider()
            }
        }
    }
}