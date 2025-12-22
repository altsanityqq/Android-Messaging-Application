package com.example.android_messaging_application.ui.screens

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.android_messaging_application.core.EcdhKeyStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class AuthMode { SIGN_IN, SIGN_UP }

data class AuthState(
    val mode: AuthMode = AuthMode.SIGN_IN,

    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",

    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val userUid: String? = null
)

class AuthViewModel(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    private val _state = MutableStateFlow(
        AuthState(userUid = auth.currentUser?.uid)
    )
    val state: StateFlow<AuthState> = _state

    fun switchMode(mode: AuthMode) {
        _state.update {
            it.copy(
                mode = mode,
                errorMessage = null,
                password = "",
                confirmPassword = ""
            )
        }
    }

    fun onEmailChange(value: String) = _state.update { it.copy(email = value, errorMessage = null) }
    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, errorMessage = null) }

    fun onConfirmPasswordChange(value: String) =
        _state.update { it.copy(confirmPassword = value, errorMessage = null) }

    @RequiresApi(Build.VERSION_CODES.O)
    fun submit() {
        when (_state.value.mode) {
            AuthMode.SIGN_IN -> signIn()
            AuthMode.SIGN_UP -> signUp()
        }
    }

    private fun signIn() {
        val email = _state.value.email.trim()
        val password = _state.value.password

        if (email.isEmpty() || password.isEmpty()) {
            _state.update { it.copy(errorMessage = "Вкажіть email та пароль") }
            return
        }

        _state.update { it.copy(isLoading = true, errorMessage = null) }

        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                viewModelScope.launch {
                    ensureMyPublicKeyPublished(result.user?.uid ?: "")
                }
                _state.update {
                    it.copy(
                        isLoading = false,
                        userUid = result.user?.uid,
                        errorMessage = null
                    )
                }
            }
            .addOnFailureListener { e ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Помилка входу"
                    )
                }
            }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun signUp() {
        val email = _state.value.email.trim()
        val password = _state.value.password
        val confirm = _state.value.confirmPassword

        when {
            email.isEmpty() || password.isEmpty() || confirm.isEmpty() ->
                _state.update { it.copy(errorMessage = "Заповніть усі поля") }

            password.length < 6 ->
                _state.update { it.copy(errorMessage = "Пароль має бути мінімум 6 символів") }

            password != confirm ->
                _state.update { it.copy(errorMessage = "Паролі не співпадають") }

            else -> {
                _state.update { it.copy(isLoading = true, errorMessage = null) }

                auth.createUserWithEmailAndPassword(email, password)
                    .addOnSuccessListener { result ->
                        val uid = result.user?.uid

                        if (uid == null) {
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = "Не вдалося отримати UID користувача"
                                )
                            }
                            return@addOnSuccessListener
                        }

                        viewModelScope.launch {
                            runCatching {
                                db.collection("users")
                                    .document(uid)
                                    .set(
                                        mapOf(
                                            "email" to email,
                                            "displayName" to email.substringBefore("@"),
                                            "createdAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                    .await()
                            }.onFailure { e ->
                                _state.update {
                                    it.copy(
                                        isLoading = false,
                                        errorMessage = e.message
                                            ?: "Не вдалося створити профіль користувача"
                                    )
                                }
                                return@launch
                            }

                            ensureMyPublicKeyPublished(uid)
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    userUid = uid,
                                    errorMessage = null
                                )
                            }
                        }
                    }
                    .addOnFailureListener { e ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = e.message ?: "Помилка реєстрації"
                            )
                        }
                    }
            }
        }
    }

    fun signOut() {
        auth.signOut()
        _state.update {
            it.copy(userUid = null, password = "", confirmPassword = "", errorMessage = null)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun ensureMyPublicKeyPublished(myUid: String) {
        val kp = EcdhKeyStore.getOrCreateKeyPair(myUid)
        val pubB64 = EcdhKeyStore.publicKeyToBase64(kp.public)

        db.collection("users").document(myUid)
            .set(mapOf("publicKey" to pubB64), SetOptions.merge())
            .await()
    }

}

@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    vm: AuthViewModel = viewModel(),
    onAuthorized: (uid: String) -> Unit,
) {
    val state by vm.state.collectAsState()

    LaunchedEffect(state.userUid) {
        state.userUid?.let(onAuthorized)
    }

    val title = when (state.mode) {
        AuthMode.SIGN_IN -> "Вхід"
        AuthMode.SIGN_UP -> "Реєстрація"
    }

    val primaryButtonText = when (state.mode) {
        AuthMode.SIGN_IN -> "Увійти"
        AuthMode.SIGN_UP -> "Зареєструватися"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.email,
            onValueChange = vm::onEmailChange,
            label = { Text("Email") },
            singleLine = true,
            enabled = !state.isLoading
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.password,
            onValueChange = vm::onPasswordChange,
            label = { Text("Пароль") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            enabled = !state.isLoading
        )

        if (state.mode == AuthMode.SIGN_UP) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = state.confirmPassword,
                onValueChange = vm::onConfirmPasswordChange,
                label = { Text("Повторіть пароль") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                enabled = !state.isLoading
            )
        }

        state.errorMessage?.let {
            Spacer(Modifier.height(12.dp))
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(16.dp))

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            onClick = vm::submit
        ) {
            if (state.isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Зачекайте…")
                }
            } else {
                Text(primaryButtonText)
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            onClick = {
                val next =
                    if (state.mode == AuthMode.SIGN_IN) AuthMode.SIGN_UP else AuthMode.SIGN_IN
                vm.switchMode(next)
            }
        ) {
            Text(
                if (state.mode == AuthMode.SIGN_IN) "Немає акаунта? Реєстрація"
                else "Вже є акаунт? Вхід"
            )
        }
    }
}