package com.example.skillchain.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Notification(
    val id: String,
    val userId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String? = null,
    val postId: String,
    val commentId: String? = null,
    val content: String,
    val isRead: Boolean,
    val timestamp: Long
)
