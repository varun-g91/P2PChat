package com.example.peerdirect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.peerdirect.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UserProfileState(
    private val username: String = "",
    private val profileImageUri: String? = null
)

class UserProfileViewModel(
    private val repository: UserProfileRepository
) : ViewModel() {
    private val _userExists = MutableStateFlow(false)
    val userExists: Flow<Boolean> = _userExists.asStateFlow()

    val userProfile = repository.userProfile
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun checkUserExistance() {
        viewModelScope.launch {
            val exists = repository.userExists()
            _userExists.value = exists
        }
    }

    fun updateProfileImage(newUri: String) {
        val currentProfile = userProfile.value
        if (currentProfile != null) {
            viewModelScope.launch {
                repository.saveProfile(currentProfile.username, newUri)
            }
        }
    }
}