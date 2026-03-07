package com.example.skillchain.data.repository

import com.example.skillchain.domain.model.UserProfile
import com.example.skillchain.domain.repository.ProfileRepository
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val postgrest: Postgrest,
    private val storage: Storage
) : ProfileRepository {

    override fun getProfiles(): Flow<List<UserProfile>> = flow {
        val profiles = postgrest["profiles"].select().decodeList<UserProfile>()
        emit(profiles)
    }

    override suspend fun getProfile(id: String): UserProfile? {
        return postgrest["profiles"].select {
            filter { eq("id", id) }
        }.decodeSingleOrNull<UserProfile>()
    }

    override suspend fun updateProfile(profile: UserProfile) {
        postgrest["profiles"].update(profile) {
            filter { eq("id", profile.id) }
        }
    }

    override suspend fun uploadAvatar(imageBytes: ByteArray): String {
        val fileName = "${UUID.randomUUID()}.jpg"
        val bucket = storage["avatars"]
        bucket.upload(fileName, imageBytes)
        return bucket.publicUrl(fileName)
    }
}
