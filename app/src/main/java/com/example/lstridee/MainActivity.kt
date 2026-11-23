package com.example.lstridee

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.*
import com.example.lstridee.data.api.SecureRetrofitClient
import com.example.lstridee.data.local.SecureTokenManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private fun isLoggedIn(context: Context): Boolean {
    return Firebase.auth.currentUser != null &&
            SecureTokenManager(context).hasAccessToken()
}

class MainActivity : ComponentActivity() {

    private var pendingChatRoomId by mutableStateOf<String?>(null)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        SecureRetrofitClient.init(this)
        super.onCreate(savedInstanceState)

        askNotificationPermission()
        pendingChatRoomId = intent.getStringExtra("roomId")

        setContent {
            AppNavigation(
                pendingChatRoomId = pendingChatRoomId,
                onClearPendingRoom = { pendingChatRoomId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val roomId = intent.getStringExtra("roomId")
        if (!roomId.isNullOrEmpty()) {
            pendingChatRoomId = roomId
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
fun AppNavigation(
    pendingChatRoomId: String? = null,
    onClearPendingRoom: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()

    AppRouter.navController = navController

    val currentEntry by navController.currentBackStackEntryAsState()
    val destination = currentEntry?.destination

    LaunchedEffect(Unit) {
        if (isLoggedIn(context)) {
            if (!pendingChatRoomId.isNullOrEmpty()) {
                AppRouter.navigateTo(
                    route = AppRoute.Chat(chatId = pendingChatRoomId),
                    popUpTo = AppRoute.Loading
                )
                onClearPendingRoom()
            } else {
                AppRouter.navigateTo(
                    route = AppRoute.PostMain,
                    popUpTo = AppRoute.Loading
                )
            }
        } else {
            AppRouter.navigateTo(
                route = AppRoute.Login,
                popUpTo = AppRoute.Loading
            )
        }
    }

    LaunchedEffect(pendingChatRoomId) {
        val isNotLoading = destination?.hasRoute<AppRoute.Loading>() == false
        if (!pendingChatRoomId.isNullOrEmpty() && isLoggedIn(context) && isNotLoading) {
            AppRouter.navigateTo(AppRoute.Chat(chatId = pendingChatRoomId))
            onClearPendingRoom()
        }
    }

    AppRouter.AppNavHost(navController = navController)
}
