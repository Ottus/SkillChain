package com.example.skillchain.data.repository

import com.example.skillchain.domain.model.UserProfile
import com.example.skillchain.domain.repository.AuthRepository
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.github.jan.supabase.auth.status.SessionStatus
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val auth: Auth,
    private val postgrest: Postgrest
) : AuthRepository {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: Flow<UserProfile?> = _currentUser.asStateFlow()

    init {
        scope.launch {
            auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        loadProfile(status.session.user?.id ?: "")
                    }
                    is SessionStatus.NotAuthenticated -> {
                        _currentUser.value = null
                    }
                    else -> {}
                }
            }
        }
    }

    private suspend fun loadProfile(userId: String) {
        if (userId.isEmpty()) return
        try {
            val profile = postgrest["profiles"].select {
                filter {
                    eq("id", userId)
                }
            }.decodeSingleOrNull<UserProfile>()
            _currentUser.value = profile
        } catch (e: Exception) {
            // Handle error
        }
    }

    override suspend fun signUp(email: String, password: String, walletAddress: String, name: String) {
        val userInfo = auth.signUpWith(Email) {
            this.email = email
            this.password = password
            data = buildJsonObject {
                put("name", name)
                put("walletAddress", walletAddress)
            }
        }
        
        val profile = UserProfile(
            id = userInfo?.id ?: throw Exception("Auth failed"),
            email = email,
            walletAddress = walletAddress,
            name = name
        )
        
        // Manual insert removed - handled by Postgres Trigger
        _currentUser.value = profile
    }

    override suspend fun signIn(email: String, password: String) {
        auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        // Fetch profile after sign in
        val user = auth.currentSessionOrNull()?.user
        user?.let {
            try {
                val profile = postgrest["profiles"].select {
                    filter {
                        eq("id", it.id)
                    }
                }.decodeSingleOrNull<UserProfile>()
                
                if (profile == null) {
                    // If profile is missing, create a temporary one or throw a specific error
                    throw Exception("Profile not found. Please sign up again or complete your profile.")
                }
                
                _currentUser.value = profile
            } catch (e: Exception) {
                // Handle "list is empty" or other Postgrest errors
                throw Exception("Failed to load user profile: ${e.message}")
            }
        }
    }

    override suspend fun signOut() {
        auth.signOut()
        _currentUser.value = null
    }

    override suspend fun updateProfile(profile: UserProfile) {
        postgrest["profiles"].update(profile) {
            filter {
                eq("id", profile.id)
            }
        }
        _currentUser.value = profile
    }

    override suspend fun updateEmail(newEmail: String) {
        auth.updateUser {
            email = newEmail
        }
    }

    override suspend fun updateName(newName: String) {
        auth.updateUser {
            data = buildJsonObject {
                put("name", newName)
            }
        }
    }

    override suspend fun sendPasswordResetEmail(email: String) {
        auth.resetPasswordForEmail(email)
    }
}
