package com.example.skillchain.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skillchain.domain.model.Chat
import com.example.skillchain.domain.model.Message
import com.example.skillchain.domain.repository.ChatRepository
import io.github.jan.supabase.auth.Auth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val profileRepository: com.example.skillchain.domain.repository.ProfileRepository,
    private val auth: Auth
) : ViewModel() {

    val currentUserId: String? = auth.currentSessionOrNull()?.user?.id

    private val _recipientName = MutableStateFlow<String?>(null)
    val recipientName: StateFlow<String?> = _recipientName.asStateFlow()

    private val _recipientWalletAddress = MutableStateFlow<String?>(null)
    val recipientWalletAddress: StateFlow<String?> = _recipientWalletAddress.asStateFlow()

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _isRecipientTyping = MutableStateFlow(false)
    val isRecipientTyping: StateFlow<Boolean> = _isRecipientTyping.asStateFlow()

    private val _chats = MutableStateFlow<List<Chat>>(emptyList())
    val chats: StateFlow<List<Chat>> = _chats.asStateFlow()

    fun loadChats() {
        viewModelScope.launch {
            try {
                chatRepository.getChats().collect { userIds ->
                    val chatList = userIds.map { userId ->
                        val profile = profileRepository.getProfile(userId)
                        Chat(
                            id = userId,
                            participantId = userId,
                            participantName = profile?.name ?: "User: ${userId.take(8)}...",
                            participantAvatarUrl = profile?.avatarUrl,
                            lastMessage = "", // Optional: Fetch last message if needed
                            lastMessageTimestamp = System.currentTimeMillis()
                        )
                    }
                    _chats.value = chatList
                }
            } catch (e: Exception) {
                // Silently fail or log, preventing fatal crash
            }
        }
    }

    fun loadMessages(otherUserId: String) {
        viewModelScope.launch {
            loadRecipientProfile(otherUserId)
            observeTypingStatus(otherUserId)
            try {
                chatRepository.getMessages(otherUserId).collect { newMessages ->
                    _messages.value = newMessages
                    // Mark last received message as read if it's from the other user
                    newMessages.lastOrNull { it.senderId == otherUserId && !it.isRead }?.let { unread ->
                        chatRepository.markMessageAsRead(otherUserId, unread.id)
                    }
                }
            } catch (e: Exception) {
                // Silently fail or log
            }
        }
    }

    private fun observeTypingStatus(otherUserId: String) {
        viewModelScope.launch {
            chatRepository.observeTypingStatus(otherUserId).collect {
                _isRecipientTyping.value = it
            }
        }
    }

    fun setTypingStatus(otherUserId: String, isTyping: Boolean) {
        viewModelScope.launch {
            chatRepository.setTypingStatus(otherUserId, isTyping)
        }
    }

    private fun loadRecipientProfile(userId: String) {
        viewModelScope.launch {
            try {
                val profile = profileRepository.getProfile(userId)
                _recipientName.value = profile?.name
                _recipientWalletAddress.value = profile?.walletAddress
            } catch (e: Exception) {
                // Ignore error
            }
        }
    }

    fun sendMessage(receiverId: String, text: String) {
        viewModelScope.launch {
            try {
                chatRepository.sendMessage(receiverId, text)
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
}
