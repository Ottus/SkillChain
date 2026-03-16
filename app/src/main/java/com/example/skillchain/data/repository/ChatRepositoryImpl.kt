package com.example.skillchain.data.repository

import com.example.skillchain.domain.model.Message
import com.example.skillchain.domain.repository.ChatRepository
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val postgrest: Postgrest,
    private val auth: Auth,
    private val realtime: Realtime
) : ChatRepository {

    override fun getMessages(otherUserId: String): Flow<List<Message>> = flow {
        val userId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("Not logged in")
        
        // Initial fetch
        val messages = fetchMessages(userId, otherUserId)
        emit(messages)

        // Real-time updates
        val channel = realtime.channel("messages")
        channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "messages"
        }.collect {
            emit(fetchMessages(userId, otherUserId))
        }
    }

    private suspend fun fetchMessages(userId: String, otherUserId: String): List<Message> {
        val response = postgrest["messages"].select {
            filter {
                or {
                    and {
                        eq("sender_id", userId)
                        eq("receiver_id", otherUserId)
                    }
                    and {
                        eq("sender_id", otherUserId)
                        eq("receiver_id", userId)
                    }
                }
            }
        }.decodeList<MessageDto>()
        
        return response.map { dto ->
            Message(
                id = dto.id,
                senderId = dto.sender_id,
                receiverId = dto.receiver_id,
                text = dto.content,
                timestamp = dto.created_at_long
            )
        }.sortedBy { it.timestamp }
    }

    override suspend fun sendMessage(receiverId: String, text: String, type: String) {
        val userId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("Not logged in")
        postgrest["messages"].insert(mapOf(
            "sender_id" to userId,
            "receiver_id" to receiverId,
            "content" to text,
            "type" to type
        ))
    }

    override fun getChats(): Flow<List<String>> = flow {
        val userId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("Not logged in")
        val messages = postgrest["messages"].select {
            filter {
                or {
                    eq("sender_id", userId)
                    eq("receiver_id", userId)
                }
            }
        }.decodeList<MessageDto>()
        
        val chatUsers = messages.flatMap { listOf(it.sender_id, it.receiver_id) }
            .filter { it != userId }
        emit(chatUsers)
    }

    override suspend fun setTypingStatus(otherUserId: String, isTyping: Boolean) {
        // Not implemented for Supabase yet
    }

    override fun observeTypingStatus(otherUserId: String): Flow<Boolean> = emptyFlow()

    override suspend fun markMessageAsRead(otherUserId: String, messageId: String) {
        // Not implemented for Supabase yet
    }
}

@kotlinx.serialization.Serializable
data class MessageDto(
    val id: String,
    val sender_id: String,
    val receiver_id: String,
    val content: String,
    val type: String,
    val created_at: String
) {
    val created_at_long: Long get() = try {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSSXXX", java.util.Locale.US)
        format.parse(created_at)?.time ?: System.currentTimeMillis()
    } catch (e: Exception) {
        try {
             val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
             format.parse(created_at)?.time ?: System.currentTimeMillis()
        } catch (e2: Exception) {
            System.currentTimeMillis()
        }
    }
}
