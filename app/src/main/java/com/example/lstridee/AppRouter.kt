package com.example.lstridee

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.example.lstridee.data.local.SecureTokenManager
import com.example.lstridee.ui.screens.auth.LoginScreen
import com.example.lstridee.ui.screens.chat.ChatTestScreen
import com.example.lstridee.ui.screens.club.ClubMainScreen
import com.example.lstridee.ui.screens.post.PostMainScreen
import com.example.lstridee.ui.screens.profile.UserMainScreen
import com.example.lstridee.ui.screens.record.RecordMainScreen
import com.example.lstridee.ui.screens.temp.TempMainScreen
import com.example.lstridee.ui.screens.test.TestScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

// 1. ประกาศ Route ทั้งหมดเป็น Type-Safe Object และ Data Class
sealed interface AppRoute {
    @Serializable
    data object Loading : AppRoute
    @Serializable
    data object Login : AppRoute
    @Serializable
    data object Home : AppRoute
    @Serializable
    data object PostMain : AppRoute
    @Serializable
    data object ClubMain : AppRoute
    @Serializable
    data object UserMain : AppRoute
    @Serializable
    data object RecordMain : AppRoute
    @Serializable
    data object TempMain : AppRoute

    @Serializable
    data class Chat(
        val chatId: String = "cmwr5amsm0001e8usq58dzvi7"
    ) : AppRoute
    // ตัวอย่างการเขียนในกรณีรับหายค่า
    /*@Serializable data class PostMain(
        val pid: String,
        val postname: String,
        val username: String
    ) : AppRoute*/

}

object AppRouter {
    var navController: NavHostController? = null

    private fun checkAuth(): Boolean {
        val context = navController?.context ?: return false
        return Firebase.auth.currentUser != null &&
                SecureTokenManager(context).hasAccessToken()
    }

    // 2. ฟังก์ชัน navigateTo รับค่าเป็น AppRoute (ส่ง Object เข้ามาได้เลย)
    fun navigateTo(route: AppRoute, popUpTo: AppRoute? = null) {
        val isPublic = route is AppRoute.Loading || route is AppRoute.Login
        val targetRoute = if (!checkAuth() && !isPublic) {
            AppRoute.Login
        } else {
            route
        }

        navController?.navigate(targetRoute) {
            popUpTo?.let {
                popUpTo(it) { inclusive = true }
            }
            launchSingleTop = true
        }
    }

    fun popBackStack() {
        navController?.popBackStack()
    }

    @Composable
    fun AppNavHost(
        navController: NavHostController,
        modifier: Modifier = Modifier
    ) {
        val context = LocalContext.current
        val currentEntry by navController.currentBackStackEntryAsState()
        val destination = currentEntry?.destination

        // 3. Route Guard แบบใหม่: ใช้ .hasRoute<...>() เช็กหน้าปัจจุบันแทน String
        LaunchedEffect(destination) {
            if (destination != null) {
                val isPublic = destination.hasRoute<AppRoute.Loading>() ||
                        destination.hasRoute<AppRoute.Login>()

                if (!isPublic) {
                    val isAuthenticated = Firebase.auth.currentUser != null &&
                            SecureTokenManager(context).hasAccessToken()
                    if (!isAuthenticated) {
                        navController.navigate(AppRoute.Login) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            }
        }

        NavHost(
            navController = navController,
            startDestination = AppRoute.Loading,
            modifier = modifier
        ) {
            composable<AppRoute.Loading> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            composable<AppRoute.Login> {
                LoginScreen()
            }

            composable<AppRoute.Home> {
                TestScreen()
            }

            // รับค่าจาก Chat แบบสั้นๆ ไม่ต้องใช้ navArgument แล้ว
            composable<AppRoute.Chat> { backStackEntry ->
                val args = backStackEntry.toRoute<AppRoute.Chat>()
                ChatTestScreen(chatId = args.chatId)
            }

            composable<AppRoute.ClubMain> {
                ClubMainScreen()
            }

            composable<AppRoute.PostMain> { backStackEntry ->
                PostMainScreen()
            }

            composable<AppRoute.UserMain> {
                UserMainScreen()
            }

            composable<AppRoute.RecordMain> {
                RecordMainScreen()
            }

            composable<AppRoute.TempMain> {
                TempMainScreen()
            }

            // ตัวอย่างการเขียนในหน้ารับหลายค่า pid, postname, username แบบ Type-Safe
            /*composable<AppRoute.PostMain> { backStackEntry ->
                val args = backStackEntry.toRoute<AppRoute.PostMain>()
                PostMainScreen(
                    pid = args.pid,
                    postname = args.postname,
                    username = args.username
                )
            }*/

        }
    }
}
