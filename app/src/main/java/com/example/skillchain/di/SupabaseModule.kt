package com.example.skillchain.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.SettingsSessionManager
import com.russhwolf.settings.SharedPreferencesSettings
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.realtime
import com.example.skillchain.domain.repository.ChatRepository
import com.example.skillchain.data.repository.ChatRepositoryImpl
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import com.example.skillchain.domain.repository.PostRepository
import com.example.skillchain.data.repository.PostRepositoryImpl
import com.example.skillchain.domain.repository.JobRepository
import com.example.skillchain.data.repository.JobRepositoryImpl
import com.example.skillchain.domain.repository.ProfileRepository
import com.example.skillchain.data.repository.ProfileRepositoryImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {

    @Provides
    @Singleton
    fun provideSupabaseClient(@ApplicationContext context: Context): SupabaseClient {
        return createSupabaseClient(
            supabaseUrl = "https://cxoihlzzwetwiblkusxy.supabase.co",
            supabaseKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImN4b2lobHp6d2V0d2libGt1c3h5Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3NzI2MTA2MDYsImV4cCI6MjA4ODE4NjYwNn0.rdK591GnlAj8BA4_cgRzpyGVttSlfp7P3vYRmrO-jCk"
        ) {
            install(Postgrest)
            install(Auth) {
                sessionManager = SettingsSessionManager(SharedPreferencesSettings(context.getSharedPreferences("skillchain_prefs", Context.MODE_PRIVATE)))
            }
            install(Realtime)
            install(Storage)
        }
    }

    @Provides
    @Singleton
    fun provideSupabaseAuth(client: SupabaseClient): Auth {
        return client.auth
    }

    @Provides
    @Singleton
    fun provideSupabaseDatabase(client: SupabaseClient): Postgrest {
        return client.postgrest
    }

    @Provides
    @Singleton
    fun provideSupabaseStorage(client: SupabaseClient): Storage {
        return client.storage
    }


    @Provides
    @Singleton
    fun provideSupabaseRealtime(client: SupabaseClient): Realtime {
        return client.realtime
    }

    @Provides
    @Singleton
    fun providePostRepository(
        postgrest: Postgrest,
        auth: Auth,
        storage: Storage
    ): PostRepository = PostRepositoryImpl(postgrest, auth, storage)

    @Provides
    @Singleton
    fun provideProfileRepository(
        postgrest: Postgrest,
        storage: Storage
    ): ProfileRepository = ProfileRepositoryImpl(postgrest, storage)

    @Provides
    @Singleton
    fun provideChatRepository(
        postgrest: Postgrest,
        auth: Auth,
        realtime: Realtime
    ): ChatRepository = ChatRepositoryImpl(postgrest, auth, realtime)

    @Provides
    @Singleton
    fun provideJobRepository(
        postgrest: Postgrest,
        auth: Auth
    ): JobRepository = JobRepositoryImpl(postgrest, auth)
}
