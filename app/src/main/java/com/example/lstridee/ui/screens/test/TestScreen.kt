package com.example.lstridee.ui.screens.test

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.lstridee.AppRoute
import com.example.lstridee.AppRouter
import com.example.lstridee.data.api.SecureRetrofitClient
import com.example.lstridee.data.local.SecureTokenManager
import com.example.lstridee.data.model.NetworkLogoutRequest
import com.example.lstridee.data.model.NetworkUserData
import com.example.lstridee.ui.components.bottomBar.AppBottomBar
import com.example.lstridee.ui.components.topBar.BackTopBar
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import android.util.Log

// ฟังก์ชัน: ออกจากระบบ
private suspend fun performLogout(tokenManager: SecureTokenManager) {
    try {
        val fcmToken = FirebaseMessaging.getInstance().token.await()
        val requestBody = NetworkLogoutRequest(fcmtoken = fcmToken)

        val response = SecureRetrofitClient.logoutPrivateApi.logout(requestBody)
        if (response.isSuccessful) {
            Log.d("Logout", "Logout on server success")
        } else {
            Log.e("Logout", "Logout failed with code: ${response.code()}")
        }
    } catch (e: Exception) {
        Log.e("Logout", "Logout error: ${e.message}")
        e.printStackTrace()
    } finally {
        // เคลียร์ข้อมูลในเครื่องและเด้งกลับหน้า Login เสมอ แม้ API จะยิงไม่ผ่าน
        Firebase.auth.signOut()
        tokenManager.clearToken()
        AppRouter.navigateTo(route = AppRoute.Login, popUpTo = AppRoute.Home)
    }
}


// ฟังก์ชัน: แสดงหน้าทดสอบระบบ
@Composable
fun TestScreen() {
    val context = LocalContext.current
    val tokenManager = remember { SecureTokenManager(context) }
    val coroutineScope = rememberCoroutineScope() // เพิ่มตัวจัดการ Coroutine
    var userUid by remember { mutableStateOf("กำลังโหลด...") }
    var userRole by remember { mutableStateOf("กำลังโหลด...") }
    var prefsUser by remember { mutableStateOf<NetworkUserData?>(null) }
    var showPrefs by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }

    // ดึง currentDestination ปัจจุบันส่งให้ AppBottomBar
    val navBackStackEntry = AppRouter.navController?.currentBackStackEntryAsState()?.value
    val currentDestination = navBackStackEntry?.destination

    LaunchedEffect(Unit) {
        Firebase.auth.currentUser?.let { currentUser ->
            userUid = currentUser.uid
            currentUser.getIdToken(false)
                .addOnSuccessListener { result ->
                    userRole = result.claims["role"] as? String ?: "ไม่มีโรล"
                }
                .addOnFailureListener {
                    userRole = "โหลดโรลล้มเหลว"
                }
        }
    }

    Scaffold(
        topBar = {
            BackTopBar()
        },
        bottomBar = {
            AppBottomBar(currentDestination = currentDestination)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("หน้าทดสอบระบบ", style = MaterialTheme.typography.titleMedium)

            Spacer(modifier = Modifier.height(16.dp))

            Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Firebase Auth")
                    Text("UID: $userUid")
                    Text("Role: $userRole")
                }
            }

            if (showPrefs) {
                Spacer(modifier = Modifier.height(12.dp))

                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("EncryptedSharedPreferences", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))

                        prefsUser?.let {
                            Text("ID: ${it.id}")
                            Text("Name: ${it.name}")
                            Text("Email: ${it.email}")
                            Text("Profile Image: ${it.profileImage ?: "ไม่มีข้อมูล"}")
                            Text("Role: ${it.role}")
                            Text("Access Token: ${tokenManager.getAccessToken() ?: "ไม่มีข้อมูล"}")
                        } ?: Text("ไม่พบข้อมูลผู้ใช้ใน Prefs")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { AppRouter.navigateTo(AppRoute.Chat()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                )
            ) {
                Text("1. เปิดหน้าห้องแชท")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    prefsUser = tokenManager.getUser()
                    showPrefs = !showPrefs
                }
            ) {
                Text(if (showPrefs) "2. ซ่อนข้อมูล Prefs" else "2. แสดงข้อมูล Prefs")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                enabled = !isLoggingOut,
                onClick = {
                    isLoggingOut = true
                    coroutineScope.launch {
                        performLogout(tokenManager)
                        isLoggingOut = false
                    }
                }
            ) {
                Text(if (isLoggingOut) "กำลังออกจากระบบ..." else "3. ออกจากระบบ")
            }
        }
    }
}
