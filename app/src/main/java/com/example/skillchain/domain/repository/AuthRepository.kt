package com.example.skillchain.domain.repository

import com.example.skillchain.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUser: Flow<UserProfile?>
    suspend fun signUp(email: String, password: String, walletAddress: String, name: String)
    suspend fun signIn(email: String, password: String)
    suspend fun signOut()
    suspend fun updateProfile(profile: UserProfile)
    suspend fun updateEmail(newEmail: String)
    suspend fun updateName(newName: String)
    suspend fun sendPasswordResetEmail(email: String)
}
