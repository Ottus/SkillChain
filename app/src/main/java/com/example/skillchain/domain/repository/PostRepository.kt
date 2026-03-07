package com.example.skillchain.domain.repository

import com.example.skillchain.domain.model.Post
import kotlinx.coroutines.flow.Flow

interface PostRepository {
    fun getPosts(): Flow<List<Post>>
    suspend fun createPost(content: String, imageUrl: String? = null)
    suspend fun toggleLike(postId: String)
    suspend fun addComment(postId: String, content: String)
    suspend fun uploadPostImage(imageBytes: ByteArray): String
    suspend fun getLikes(postId: String): List<com.example.skillchain.domain.model.UserProfile>
    suspend fun getComments(postId: String): List<com.example.skillchain.domain.model.PostComment>
}
