package com.example.skillchain.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillchain.domain.model.Post
import com.example.skillchain.domain.repository.PostRepository
import com.example.skillchain.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.skillchain.util.toUserFriendlyMessage
import javax.inject.Inject

@HiltViewModel
class HomeFeedViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeFeedUiState>(HomeFeedUiState.Loading)
    val uiState: StateFlow<HomeFeedUiState> = _uiState.asStateFlow()

    init {
        loadPosts()
    }

    fun loadPosts() {
        viewModelScope.launch {
            _uiState.value = HomeFeedUiState.Loading
            try {
                postRepository.getPosts().collect { posts ->
                    _uiState.value = HomeFeedUiState.Success(posts)
                }
            } catch (e: Exception) {
                _uiState.value = HomeFeedUiState.Error(e.toUserFriendlyMessage())
            }
        }
    }

    fun createPost(content: String, imageBytes: ByteArray? = null) {
        viewModelScope.launch {
            try {
                val imageUrl = imageBytes?.let { postRepository.uploadPostImage(it) }
                postRepository.createPost(content, imageUrl)
                loadPosts() // Refresh feed
            } catch (e: Exception) {
                _uiState.value = HomeFeedUiState.Error("Failed to create post: ${e.toUserFriendlyMessage()}")
            }
        }
    }

    fun toggleLike(postId: String) {
        viewModelScope.launch {
            try {
                postRepository.toggleLike(postId)
                loadPosts() // Refresh feed to see updated counts
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    private val _likers = MutableStateFlow<List<com.example.skillchain.domain.model.UserProfile>>(emptyList())
    val likers: StateFlow<List<com.example.skillchain.domain.model.UserProfile>> = _likers.asStateFlow()

    private val _postComments = MutableStateFlow<List<com.example.skillchain.domain.model.PostComment>>(emptyList())
    val postComments: StateFlow<List<com.example.skillchain.domain.model.PostComment>> = _postComments.asStateFlow()

    fun fetchLikers(postId: String) {
        viewModelScope.launch {
            try {
                _likers.value = postRepository.getLikes(postId)
            } catch (e: Exception) {
                _likers.value = emptyList()
            }
        }
    }

    fun fetchComments(postId: String) {
        viewModelScope.launch {
            try {
                _postComments.value = postRepository.getComments(postId)
            } catch (e: Exception) {
                _postComments.value = emptyList()
            }
        }
    }

    fun addComment(postId: String, content: String) {
        viewModelScope.launch {
            try {
                postRepository.addComment(postId, content)
                loadPosts() // Refresh feed to see updated counts
                fetchComments(postId) // Also refresh the comment list
            } catch (e: Exception) {
                // Handle error
            }
        }
    }

    // --- Mention Logic ---
    private val _mentionSearchResults = MutableStateFlow<List<com.example.skillchain.domain.model.UserProfile>>(emptyList())
    val mentionSearchResults: StateFlow<List<com.example.skillchain.domain.model.UserProfile>> = _mentionSearchResults.asStateFlow()

    fun searchUsersForMention(query: String) {
        if (query.isBlank()) {
            _mentionSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                profileRepository.getProfiles().collect { profiles ->
                    _mentionSearchResults.value = profiles.filter {
                        it.name?.contains(query, ignoreCase = true) == true
                    }.take(5) // Limit results
                }
            } catch (e: Exception) {
                _mentionSearchResults.value = emptyList()
            }
        }
    }

    fun clearMentionSearch() {
        _mentionSearchResults.value = emptyList()
    }
}

sealed class HomeFeedUiState {
    object Loading : HomeFeedUiState()
    data class Success(val posts: List<Post>) : HomeFeedUiState()
    data class Error(val message: String) : HomeFeedUiState()
}
