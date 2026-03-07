package com.example.skillchain.domain.repository

import com.example.skillchain.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun getProfiles(): Flow<List<UserProfile>>
    suspend fun getProfile(id: String): UserProfile?
    suspend fun updateProfile(profile: UserProfile)
    suspend fun uploadAvatar(imageBytes: ByteArray): String
}
