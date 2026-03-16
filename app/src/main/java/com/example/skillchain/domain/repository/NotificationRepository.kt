package com.example.skillchain.domain.repository

import com.example.skillchain.domain.model.Notification
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun getNotifications(): Flow<List<Notification>>
    suspend fun markAsRead(notificationId: String)
    fun getUnreadCount(): Flow<Int>
}
