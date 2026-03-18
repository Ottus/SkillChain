package com.example.skillchain.data.repository

import com.example.skillchain.domain.model.Post
import com.example.skillchain.domain.repository.PostRepository
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.text.Regex
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Singleton
class PostRepositoryImpl @Inject constructor(
    private val postgrest: Postgrest,
    private val auth: Auth,
    private val storage: Storage
) : PostRepository {

    override fun getPosts(): Flow<List<Post>> = flow {
        val userId = auth.currentSessionOrNull()?.user?.id
        val posts = postgrest["posts"].select().decodeList<PostDto>()
        
        val enhancedPosts = posts.map { dto ->
            val likes = postgrest["likes"].select {
                filter { eq("post_id", dto.id) }
            }.decodeList<LikeDto>()
            
            val comments = postgrest["comments"].select {
                filter { eq("post_id", dto.id) }
            }.decodeList<CommentDto>()

            val authorProfile = postgrest["profiles"].select {
                filter { eq("id", dto.author_id) }
            }.decodeSingle<com.example.skillchain.domain.model.UserProfile>()

            Post(
                id = dto.id,
                authorId = dto.author_id,
                authorName = authorProfile.name ?: "User",
                authorAvatarUrl = authorProfile.avatarUrl,
                content = dto.content,
                imageUrl = dto.image_url,
                timestamp = dto.created_at_long,
                likesCount = likes.size,
                commentsCount = comments.size,
                isLiked = likes.any { it.user_id == userId }
            )
        }
        emit(enhancedPosts.sortedByDescending { it.timestamp })
    }

    override suspend fun createPost(content: String, imageUrl: String?) {
        val userId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("Not logged in")
        
        val postData = mapOf(
            "author_id" to userId,
            "content" to content,
            "image_url" to imageUrl
        )
        postgrest["posts"].insert(postData)
    }

    override suspend fun toggleLike(postId: String) {
        val userId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("Not logged in")
        val existingLike = postgrest["likes"].select {
            filter {
                eq("post_id", postId)
                eq("user_id", userId)
            }
        }.decodeSingleOrNull<LikeDto>()

        if (existingLike == null) {
            postgrest["likes"].insert(mapOf("post_id" to postId, "user_id" to userId))
        } else {
            postgrest["likes"].delete {
                filter {
                    eq("post_id", postId)
                    eq("user_id", userId)
                }
            }
        }
    }

    override suspend fun addComment(postId: String, content: String) {
        val userId = auth.currentSessionOrNull()?.user?.id ?: throw Exception("Not logged in")
        
        // Insert comment and get the result to link in notification
        val commentResponse = postgrest["comments"].insert(mapOf(
            "post_id" to postId,
            "user_id" to userId,
            "content" to content
        )) {
            select()
        }.decodeSingle<CommentDto>()

        // Extract mentions (@Username) from the comment content
        val mentions = Regex("@(\\w+)").findAll(content).map { it.groupValues[1] }.toList()
        
        if (mentions.isNotEmpty()) {
            try {
                // Fetch profiles to match mentions
                val profiles = postgrest["profiles"].select().decodeList<Map<String, JsonElement>>()

                val mentionedUsers = profiles.filter { profile ->
                    val profileId = profile["id"]?.jsonPrimitive?.contentOrNull ?: ""
                    val fullName = profile["name"]?.jsonPrimitive?.contentOrNull ?: ""
                    val email = profile["email"]?.jsonPrimitive?.contentOrNull ?: ""
                    val emailPrefix = email.substringBefore("@")
                    val flatName = fullName.replace(" ", "").trim()
                    
                    val isMatch = mentions.any { tag ->
                        tag.equals(flatName, ignoreCase = true) || 
                        tag.equals(fullName, ignoreCase = true) ||
                        tag.equals(emailPrefix, ignoreCase = true)
                    }
                    isMatch
                }

                mentionedUsers.forEach { targetProfile ->
                    val targetUserId = targetProfile["id"]?.jsonPrimitive?.contentOrNull
                    if (targetUserId != null && targetUserId != userId) {
                        try {
                            val notificationDto = NotificationInsertDto(
                                user_id = targetUserId,
                                sender_id = userId,
                                post_id = postId,
                                comment_id = commentResponse.id,
                                content = "mentioned you in a comment: $content",
                                is_read = false
                            )
                            postgrest["notifications"].insert(notificationDto)
                        } catch (e: Exception) {
                            android.util.Log.e("Mentions", "Failed to insert notification for $targetUserId: ${e.message}")
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("Mentions", "Error in mention processing: ${e.message}")
            }
        }
    }

    override suspend fun uploadPostImage(imageBytes: ByteArray): String {
        val fileName = "${UUID.randomUUID()}.jpg"
        val bucket = storage["post-image"]
        bucket.upload(fileName, imageBytes)
        return bucket.publicUrl(fileName)
    }

    override suspend fun getLikes(postId: String): List<com.example.skillchain.domain.model.UserProfile> {
        val likes = postgrest["likes"].select {
            filter { eq("post_id", postId) }
        }.decodeList<LikeDto>()
        
        if (likes.isEmpty()) return emptyList()
        
        val userIds = likes.map { it.user_id }.distinct()
        return postgrest["profiles"].select {
            filter { isIn("id", userIds) }
        }.decodeList<com.example.skillchain.domain.model.UserProfile>()
    }

    override suspend fun getComments(postId: String): List<com.example.skillchain.domain.model.PostComment> {
        val comments = postgrest["comments"].select {
            filter { eq("post_id", postId) }
        }.decodeList<CommentDto>()
        
        if (comments.isEmpty()) return emptyList()
        
        val userIds = comments.map { it.user_id }.distinct()
        val profilesMap = postgrest["profiles"].select {
            filter { isIn("id", userIds) }
        }.decodeList<com.example.skillchain.domain.model.UserProfile>()
            .associateBy { it.id }
            
        return comments.map { dto ->
            val profile = profilesMap[dto.user_id]
            com.example.skillchain.domain.model.PostComment(
                id = dto.id,
                postId = dto.post_id,
                userId = dto.user_id,
                userName = profile?.name ?: "User",
                userAvatarUrl = profile?.avatarUrl,
                content = dto.content,
                timestamp = System.currentTimeMillis() // Assuming no timestamp in DB yet or simplifying
            )
        }
    }
}

@kotlinx.serialization.Serializable
data class PostDto(
    val id: String,
    val author_id: String,
    val content: String,
    val image_url: String? = null,
    val created_at: String
) {
    val created_at_long: Long get() = try {
        // Simple heuristic for ISO timestamp to epoch (ISO 8601)
        val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSSXXX", java.util.Locale.US)
        format.parse(created_at)?.time ?: System.currentTimeMillis()
    } catch (e: Exception) {
        try {
             // Fallback for without nanos
             val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
             format.parse(created_at)?.time ?: System.currentTimeMillis()
        } catch (e2: Exception) {
            System.currentTimeMillis()
        }
    }
}

@kotlinx.serialization.Serializable
data class LikeDto(val id: String, val user_id: String, val post_id: String)

@kotlinx.serialization.Serializable
data class CommentDto(
    val id: String,
    val user_id: String,
    val post_id: String,
    val content: String,
    val created_at: String? = null
)

@kotlinx.serialization.Serializable
data class NotificationInsertDto(
    val user_id: String,
    val sender_id: String,
    val post_id: String,
    val comment_id: String,
    val content: String,
    val is_read: Boolean
)
