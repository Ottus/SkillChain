package com.example.skillchain.domain.repository

import com.example.skillchain.domain.model.Message
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun getMessages(otherUserId: String): Flow<List<Message>>
    suspend fun sendMessage(receiverId: String, text: String, type: String = "TEXT")
    fun getChats(): Flow<List<String>> // Returns list of user IDs you have chats with
}
