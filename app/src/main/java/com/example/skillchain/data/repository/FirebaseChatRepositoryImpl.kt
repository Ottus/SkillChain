package com.example.skillchain.data.repository

import android.util.Log
import com.example.skillchain.domain.model.Message
import com.example.skillchain.domain.model.MessageType
import com.example.skillchain.domain.repository.ChatRepository
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import io.github.jan.supabase.auth.Auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseChatRepositoryImpl @Inject constructor(
    private val database: FirebaseDatabase,
    private val auth: Auth
) : ChatRepository {

    private val TAG = "FirebaseChatRepo"

    override fun getMessages(otherUserId: String): Flow<List<Message>> = callbackFlow {
        val currentUserId = auth.currentSessionOrNull()?.user?.id ?: run {
            Log.e(TAG, "getMessages failed: User not logged in to Supabase")
            return@callbackFlow
        }
        val chatId = getChatId(currentUserId, otherUserId)
        Log.d(TAG, "Listening for messages in chat: $chatId")
        
        val messagesRef = database.getReference("chats").child(chatId).child("messages")
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                Log.d(TAG, "Data changed in $chatId. Child count: ${snapshot.childrenCount}")
                val messages = snapshot.children.mapNotNull { child ->
                    val map = child.value as? Map<*, *> ?: return@mapNotNull null
                    try {
                        Message(
                            id = child.key ?: "",
                            senderId = map["senderId"] as? String ?: "",
                            receiverId = map["receiverId"] as? String ?: "",
                            text = map["text"] as? String ?: "",
                            timestamp = (map["timestamp"] as? Number)?.toLong() ?: 0L,
                            type = MessageType.valueOf(map["type"] as? String ?: "TEXT"),
                            isRead = map["isRead"] as? Boolean ?: false
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing message: ${e.message}")
                        null
                    }
                }.sortedBy { it.timestamp }
                trySend(messages)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Firebase load cancelled: ${error.message}")
                close(error.toException())
            }
        }
        
        messagesRef.addValueEventListener(listener)
        awaitClose { messagesRef.removeEventListener(listener) }
    }

    override suspend fun sendMessage(receiverId: String, text: String, type: String) {
        val currentUserId = auth.currentSessionOrNull()?.user?.id ?: run {
            Log.e(TAG, "sendMessage failed: User not logged in")
            throw Exception("Not logged in")
        }
        val chatId = getChatId(currentUserId, receiverId)
        Log.d(TAG, "Sending message to chat: $chatId")
        
        val messagesRef = database.getReference("chats").child(chatId).child("messages")
        val newMessageRef = messagesRef.push()
        
        val messageMap = mapOf(
            "senderId" to currentUserId,
            "receiverId" to receiverId,
            "text" to text,
            "timestamp" to System.currentTimeMillis(),
            "type" to type
        )
        
        try {
            newMessageRef.setValue(messageMap).await()
            Log.d(TAG, "Message sent successfully to Firebase")
            updateChatNode(currentUserId, receiverId, text)
        } catch (e: Exception) {
            Log.e(TAG, "Error sending message to Firebase: ${e.message}")
            throw e
        }
    }

    private suspend fun updateChatNode(userId: String, otherUserId: String, lastMessage: String) {
        val timestamp = System.currentTimeMillis()
        val data = mapOf(
            "lastMessage" to lastMessage,
            "timestamp" to timestamp
        )
        
        try {
            database.getReference("user_chats").child(userId).child(otherUserId).updateChildren(data).await()
            database.getReference("user_chats").child(otherUserId).child(userId).updateChildren(data).await()
            Log.d(TAG, "Chat node updated with last message")
        } catch (e: Exception) {
            Log.e(TAG, "Error updating chat nodes: ${e.message}")
        }
    }

    override fun getChats(): Flow<List<String>> = callbackFlow {
        val userId = auth.currentSessionOrNull()?.user?.id ?: run {
            Log.e(TAG, "getChats failed: No user ID")
            return@callbackFlow
        }
        val chatsRef = database.getReference("user_chats").child(userId)
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val otherUserIds = snapshot.children.mapNotNull { it.key }
                trySend(otherUserIds)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        
        chatsRef.addValueEventListener(listener)
        awaitClose { chatsRef.removeEventListener(listener) }
    }

    override suspend fun setTypingStatus(otherUserId: String, isTyping: Boolean) {
        val currentUserId = auth.currentSessionOrNull()?.user?.id ?: return
        val chatId = getChatId(currentUserId, otherUserId)
        database.getReference("chats").child(chatId).child("typing").child(currentUserId).setValue(isTyping).await()
    }

    override fun observeTypingStatus(otherUserId: String): Flow<Boolean> = callbackFlow {
        val currentUserId = auth.currentSessionOrNull()?.user?.id ?: run {
            trySend(false)
            return@callbackFlow
        }
        val chatId = getChatId(currentUserId, otherUserId)
        val typingRef = database.getReference("chats").child(chatId).child("typing").child(otherUserId)
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(Boolean::class.java) ?: false)
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(false)
            }
        }
        typingRef.addValueEventListener(listener)
        awaitClose { typingRef.removeEventListener(listener) }
    }

    override suspend fun markMessageAsRead(otherUserId: String, messageId: String) {
        val currentUserId = auth.currentSessionOrNull()?.user?.id ?: return
        val chatId = getChatId(currentUserId, otherUserId)
        database.getReference("chats").child(chatId).child("messages").child(messageId).child("isRead").setValue(true).await()
    }

    private fun getChatId(u1: String, u2: String): String {
        return listOf(u1, u2).sorted().joinToString("_")
    }
}
