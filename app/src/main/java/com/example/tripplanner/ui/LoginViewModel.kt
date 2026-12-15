package com.example.tripplanner.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.data.AuthRepository
import com.example.tripplanner.data.remote.fieldErrors
import com.example.tripplanner.data.remote.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class LoginUiState(
    val isSignUp: Boolean = false,
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val password2: String = "",
    val errors: Map<String, String> = emptyMap(),   // field → message; "form" = general message
    val isLoading: Boolean = false,
    val isDone: Boolean = false,
)

class LoginViewModel(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState(isSignUp = savedStateHandle.get<Boolean>("signup") ?: false))
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun setSignUp(value: Boolean) = _uiState.update {
        LoginUiState(isSignUp = value)        // switching the mode clears the form
    }

    fun onUsernameChange(value: String) = edit("username") { it.copy(username = value) }
    fun onEmailChange(value: String) = edit("email") { it.copy(email = value) }
    fun onPasswordChange(value: String) = edit("password") { it.copy(password = value) }
    fun onPassword2Change(value: String) = edit("password2") { it.copy(password2 = value) }

    /** Typing in a field hides its error. */
    private fun edit(field: String, change: (LoginUiState) -> LoginUiState) = _uiState.update {
        change(it).copy(errors = it.errors - field - "form")
    }

    /** The same rules as the server, so most mistakes are shown without a request. */
    private fun validate(state: LoginUiState): Map<String, String> = buildMap {
        if (state.username.isBlank()) put("username", "Enter a username")
        if (state.password.isEmpty()) put("password", "Enter a password")
        if (state.isSignUp) {
            if (state.email.isNotBlank() && !EMAIL.matches(state.email.trim())) put("email", "Enter a valid email")
            if (state.password.isNotEmpty() && state.password.length < 8) put("password", "At least 8 characters")
            if (state.password2 != state.password) put("password2", "The passwords don't match")
        }
    }

    fun submit() {
        val state = _uiState.value
        val found = validate(state)
        if (found.isNotEmpty()) {
            _uiState.update { it.copy(errors = found) }
            return
        }
        _uiState.update { it.copy(isLoading = true, errors = emptyMap()) }
        viewModelScope.launch {
            try {
                if (state.isSignUp) {
                    authRepository.register(state.username.trim(), state.email.trim(), state.password)
                } else {
                    authRepository.login(state.username.trim(), state.password)
                }
                _uiState.update { it.copy(isLoading = false, isDone = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errors = e.toErrors(state.isSignUp)) }
            }
        }
    }

    private fun Exception.toErrors(isSignUp: Boolean): Map<String, String> {
        if (this is HttpException && code() == 401 && !isSignUp) {
            return mapOf("form" to "Wrong username or password")
        }
        if (this is HttpException && code() == 400) {
            // {"username": ["A user with that username already exists."], "password": ["This password is too common."]}
            val server = fieldErrors()
            if (server.isNotEmpty()) {
                return server.mapKeys { (field, _) -> if (field in FIELDS) field else "form" }
            }
        }
        return mapOf("form" to toUserMessage())
    }

    companion object {
        private val EMAIL = Regex("^\\S+@\\S+\\.\\S+$")
        private val FIELDS = setOf("username", "email", "password")

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TripPlannerApplication
                LoginViewModel(createSavedStateHandle(), app.authRepository)
            }
        }
    }
}