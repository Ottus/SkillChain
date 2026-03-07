package com.example.skillchain.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val text: String,
    val timestamp: Long,
    val isRead: Boolean = false,
    val type: MessageType = MessageType.TEXT
)

enum class MessageType {
    TEXT, OFFER, PAYMENT_REQUEST
}

@Serializable
data class Chat(
    val id: String,
    val participantId: String,
    val participantName: String,
    val participantAvatarUrl: String? = null,
    val lastMessage: String,
    val lastMessageTimestamp: Long,
    val unreadCount: Int = 0
)
