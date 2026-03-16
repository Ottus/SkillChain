package com.example.skillchain.data.repository

import com.example.skillchain.domain.model.Notification
import com.example.skillchain.domain.repository.NotificationRepository
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val postgrest: Postgrest,
    private val auth: Auth,
    private val realtime: Realtime
) : NotificationRepository {

    override fun getNotifications(): Flow<List<Notification>> = flow {
        val userId = auth.currentSessionOrNull()?.user?.id ?: return@flow emit(emptyList())
        
        val notifications = postgrest["notifications"].select {
            filter { eq("user_id", userId) }
        }.decodeList<NotificationDto>()

        if (notifications.isEmpty()) {
            emit(emptyList())
            return@flow
        }

        val senderIds = notifications.map { it.sender_id }.distinct()
        val sendersMap = postgrest["profiles"].select {
            filter { isIn("id", senderIds) }
        }.decodeList<com.example.skillchain.domain.model.UserProfile>()
            .associateBy { it.id }

        val domainNotifications = notifications.map { dto ->
            val sender = sendersMap[dto.sender_id]
            Notification(
                id = dto.id,
                userId = dto.user_id,
                senderId = dto.sender_id,
                senderName = sender?.name ?: "User",
                senderAvatarUrl = sender?.avatarUrl,
                postId = dto.post_id,
                commentId = dto.comment_id,
                content = dto.content,
                isRead = dto.is_read,
                timestamp = dto.created_at_long
            )
        }
        emit(domainNotifications.sortedByDescending { it.timestamp })
    }

    override suspend fun markAsRead(notificationId: String) {
        postgrest["notifications"].update({
            set("is_read", true)
        }) {
            filter { eq("id", notificationId) }
        }
    }

    override fun getUnreadCount(): Flow<Int> = getNotifications().map { list ->
        list.count { !it.isRead }
    }
}

@Serializable
data class NotificationDto(
    val id: String,
    val user_id: String,
    val sender_id: String,
    val post_id: String,
    val comment_id: String? = null,
    val content: String,
    val is_read: Boolean,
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
