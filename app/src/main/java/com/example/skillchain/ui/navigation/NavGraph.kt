package com.example.skillchain.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.skillchain.ui.screens.auth.LoginScreen
import com.example.skillchain.ui.screens.auth.SignUpScreen
import com.example.skillchain.ui.screens.home.HomeFeedScreen
import com.example.skillchain.ui.screens.chat.ChatListScreen
import com.example.skillchain.ui.screens.chat.ChatDetailScreen
import com.example.skillchain.ui.screens.search.DiscoverScreen
import com.example.skillchain.ui.screens.profile.ProfileScreen
import com.example.skillchain.ui.screens.wallet.WalletSettingsScreen
import com.example.skillchain.ui.screens.notifications.NotificationScreen
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.skillchain.ui.screens.jobs.JobsScreen
import com.example.skillchain.ui.screens.jobs.CreateJobScreen
import com.example.skillchain.ui.screens.jobs.JobDetailScreen
import com.example.skillchain.ui.screens.auth.AuthViewModel
import com.example.skillchain.ui.navigation.Screen

@Composable
fun SkillChainNavGraph(
    navController: NavHostController,
    intentSender: ActivityResultSender,
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val currentUser by authViewModel.currentUser.collectAsState(initial = null)
    
    NavHost(
        navController = navController,
        startDestination = if (currentUser != null) Screen.Home() else Screen.Login
    ) {
        composable<Screen.Login> {
            LoginScreen(
                onSuccess = {
                    navController.navigate(Screen.Home()) {
                        popUpTo(Screen.Login) { inclusive = true }
                    }
                },
                onNavigateToSignUp = {
                    navController.navigate(Screen.SignUp)
                }
            )
        }
        composable<Screen.SignUp> {
            SignUpScreen(
                intentSender = intentSender,
                onSuccess = {
                    navController.navigate(Screen.Home()) {
                        popUpTo(Screen.SignUp) { inclusive = true }
                    }
                }
            )
        }
        composable<Screen.Home> { backStackEntry ->
            val home: Screen.Home = backStackEntry.toRoute()
            HomeFeedScreen(
                initialPostId = home.postId,
                onNotificationsClick = {
                    navController.navigate(Screen.Notifications)
                }
            )
        }
        composable<Screen.Notifications> {
            NotificationScreen(
                onBackClick = { navController.popBackStack() },
                onNotificationClick = { postId, _ ->
                    navController.navigate(Screen.Home(postId))
                }
            )
        }
        composable<Screen.Discover> {
            DiscoverScreen(
                onUserClick = { userId ->
                    navController.navigate(Screen.Profile(userId))
                }
            )
        }
        composable<Screen.ChatList> {
            ChatListScreen(
                onChatClick = { userId ->
                    navController.navigate(Screen.ChatDetail(userId))
                }
            )
        }
        composable<Screen.ChatDetail> { backStackEntry ->
            val chatDetail: Screen.ChatDetail = backStackEntry.toRoute()
            ChatDetailScreen(
                userId = chatDetail.userId,
                intentSender = intentSender,
                onBackClick = { navController.popBackStack() }
            )
        }
        composable<Screen.Profile> { backStackEntry ->
            val profile: Screen.Profile = backStackEntry.toRoute()
            ProfileScreen(
                userId = profile.userId,
                onNavigateToWalletSettings = {
                    navController.navigate(Screen.WalletSettings)
                },
                onNavigateToChat = { userId ->
                    navController.navigate(Screen.ChatDetail(userId))
                }
            )
        }
        composable<Screen.Jobs> {
            JobsScreen(
                onPostJobClick = { navController.navigate(Screen.CreateJob()) },
                onJobClick = { job ->
                    navController.navigate(Screen.JobDetail(job.id ?: ""))
                }
            )
        }
        composable<Screen.CreateJob> { backStackEntry ->
            val createJob: Screen.CreateJob = backStackEntry.toRoute()
            CreateJobScreen(
                jobId = createJob.jobId,
                onBackClick = { navController.popBackStack() }
            )
        }
        composable<Screen.JobDetail> { backStackEntry ->
            val detail: Screen.JobDetail = backStackEntry.toRoute()
            // We'll create this component next
            JobDetailScreen(
                jobId = detail.jobId,
                onBackClick = { navController.popBackStack() },
                onEditClick = { jobId ->
                    navController.navigate(Screen.CreateJob(jobId))
                }
            )
        }
        composable<Screen.WalletSettings> {
            WalletSettingsScreen(intentSender = intentSender)
        }
    }
}
