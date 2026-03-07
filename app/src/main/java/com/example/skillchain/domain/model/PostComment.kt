package com.example.skillchain.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class PostComment(
    val id: String,
    val postId: String,
    val userId: String,
    val userName: String,
    val userAvatarUrl: String?,
    val content: String,
    val timestamp: Long
)
