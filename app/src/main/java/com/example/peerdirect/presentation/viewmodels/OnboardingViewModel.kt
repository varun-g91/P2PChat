package com.example.peerdirect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.peerdirect.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val username: String = "",
    val profileImageUri: String? = null,
    val isSaveSuccessful: Boolean = false
)

class OnboardingViewModel(
    private val repository: UserProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState = _uiState.asStateFlow()

    fun onUsernameChanged(username: String) {
        _uiState.update { it.copy(username = username) }
    }

    fun onProfileImageChanged(uri: String?) {
        _uiState.update { it.copy(profileImageUri = uri) }
    }

    fun userExists(): Boolean {
        var exists: Boolean = false;
        viewModelScope.launch {
            exists = repository.userExists()
        }
        return exists
    }
    fun saveProfile() {
        if (_uiState.value.username.isBlank()) {
            // TODO: Show an error to the user
            return
        }

        viewModelScope.launch {
            repository.saveProfile(
                username = _uiState.value.username,
                imageUri = _uiState.value.profileImageUri
            )
            _uiState.update { it.copy(isSaveSuccessful = true) }
        }
    }
}