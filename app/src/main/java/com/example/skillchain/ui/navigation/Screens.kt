package com.example.skillchain.ui.navigation

import kotlinx.serialization.Serializable

sealed interface Screen {
    @Serializable
    data object Login : Screen

    @Serializable
    data object SignUp : Screen

    @Serializable
    data class Home(val postId: String? = null) : Screen

    @Serializable
    data object Notifications : Screen

    @Serializable
    data object Discover : Screen

    @Serializable
    data object ChatList : Screen

    @Serializable
    data class ChatDetail(val userId: String) : Screen

    @Serializable
    data class Profile(val userId: String? = null) : Screen

    @Serializable
    data object WalletSettings : Screen

    @Serializable
    data object Jobs : Screen

    @Serializable
    data class JobDetail(val jobId: String) : Screen

    @Serializable
    data class CreateJob(val jobId: String? = null) : Screen
}
