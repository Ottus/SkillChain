package com.example.skillchain.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillchain.domain.model.UserProfile
import com.example.skillchain.domain.repository.ProfileRepository
import io.github.jan.supabase.auth.Auth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.skillchain.util.toUserFriendlyMessage
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val authRepository: com.example.skillchain.domain.repository.AuthRepository,
    private val auth: Auth
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    val currentUserId: String? get() = auth.currentSessionOrNull()?.user?.id

    fun loadProfile(userId: String? = null) {
        viewModelScope.launch {
            _uiState.value = ProfileUiState.Loading
            try {
                val idToLoad = userId ?: currentUserId ?: throw Exception("Not logged in")
                val profile = profileRepository.getProfile(idToLoad)
                if (profile != null) {
                    _uiState.value = ProfileUiState.Success(profile)
                } else {
                    _uiState.value = ProfileUiState.Error("Profile not found")
                }
            } catch (e: Exception) {
                _uiState.value = ProfileUiState.Error(e.toUserFriendlyMessage())
            }
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            try {
                profileRepository.updateProfile(profile)
                _uiState.value = ProfileUiState.Success(profile)
            } catch (e: Exception) {
                _uiState.value = ProfileUiState.Error("Failed to update profile: ${e.toUserFriendlyMessage()}")
            }
        }
    }

    fun updateAvatar(imageBytes: ByteArray) {
        viewModelScope.launch {
            try {
                val url = profileRepository.uploadAvatar(imageBytes)
                val currentState = _uiState.value
                if (currentState is ProfileUiState.Success) {
                    val updatedProfile = currentState.profile.copy(avatarUrl = url)
                    updateProfile(updatedProfile)
                }
            } catch (e: Exception) {
                _uiState.value = ProfileUiState.Error("Failed to upload avatar: ${e.toUserFriendlyMessage()}")
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            try {
                authRepository.signOut()
            } catch (e: Exception) {
                // Handle or ignore
            }
        }
    }

    fun updateName(newName: String) {
        viewModelScope.launch {
            try {
                authRepository.updateName(newName)
            } catch (e: Exception) {
                _uiState.value = ProfileUiState.Error("Failed to update name: ${e.toUserFriendlyMessage()}")
            }
        }
    }

    fun updateEmail(newEmail: String) {
        viewModelScope.launch {
            try {
                authRepository.updateEmail(newEmail)
            } catch (e: Exception) {
                _uiState.value = ProfileUiState.Error("Failed to update email: ${e.toUserFriendlyMessage()}")
            }
        }
    }
}

sealed class ProfileUiState {
    object Loading : ProfileUiState()
    data class Success(val profile: UserProfile) : ProfileUiState()
    data class Error(val message: String) : ProfileUiState()
}
