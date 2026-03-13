package com.example.skillchain.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillchain.domain.model.UserProfile
import com.example.skillchain.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.skillchain.util.toUserFriendlyMessage
import javax.inject.Inject

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DiscoverUiState>(DiscoverUiState.Loading)
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    init {
        loadProfiles()
    }

    fun loadProfiles() {
        viewModelScope.launch {
            _uiState.value = DiscoverUiState.Loading
            try {
                profileRepository.getProfiles().collect { profiles ->
                    _uiState.value = DiscoverUiState.Success(profiles)
                }
            } catch (e: Exception) {
                _uiState.value = DiscoverUiState.Error(e.toUserFriendlyMessage())
            }
        }
    }
}

sealed class DiscoverUiState {
    object Loading : DiscoverUiState()
    data class Success(val profiles: List<UserProfile>) : DiscoverUiState()
    data class Error(val message: String) : DiscoverUiState()
}
