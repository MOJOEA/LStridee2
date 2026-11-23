package com.example.lstridee.ui.screens.auth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.lstridee.AppRoute
import com.example.lstridee.AppRouter
import com.example.lstridee.data.api.SecureRetrofitClient
import com.example.lstridee.data.local.SecureTokenManager
import com.example.lstridee.data.model.NetworkLoginRequest
import com.example.lstridee.data.model.NetworkLoginResponse
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

// ฟังก์ชัน: ขอสิทธิ์แจ้งเตือน
private fun requestNotificationPermission(
    context: Context,
    launcher: ActivityResultLauncher<String>,
    onComplete: () -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) onComplete()
        else launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else onComplete()
}

// ฟังก์ชัน: เข้าสู่ระบบผ่าน API และ Firebase
private fun performLogin(
    username: String,
    password: String,
    tokenManager: SecureTokenManager,
    onLoading: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
    onSuccess: () -> Unit
) {
    onLoading(true)
    onMessage("กำลังดึง FCM Token...")

    FirebaseMessaging.getInstance().token
        .addOnSuccessListener { fcmToken ->
            val requestBody = NetworkLoginRequest(username.trim(), password, fcmToken)
            SecureRetrofitClient.authPublicApi.login(requestBody)
                .enqueue(object : Callback<NetworkLoginResponse> {
                    override fun onResponse(
                        call: Call<NetworkLoginResponse>,
                        response: Response<NetworkLoginResponse>
                    ) {
                        val data = response.body()?.data

                        if (!response.isSuccessful || response.body()?.success != true || data == null) {
                            onLoading(false)
                            onMessage("Login ล้มเหลว (ข้อมูลไม่ถูกต้อง)")
                            return
                        }

                        val user = data.user
                        val customToken = data.customtoken

                        if (user == null || customToken.isNullOrEmpty()) {
                            onLoading(false)
                            onMessage("ข้อมูล Login ไม่ครบถ้วน")
                            return
                        }

                        data.accessToken?.let(tokenManager::saveAccessToken)
                        tokenManager.saveUser(user)

                        Firebase.auth.signInWithCustomToken(customToken)
                            .addOnCompleteListener { task ->
                                onLoading(false)

                                if (task.isSuccessful) onSuccess()
                                else {
                                    tokenManager.clearToken()
                                    onMessage("Firebase Auth ล้มเหลว")
                                }
                            }
                    }

                    override fun onFailure(call: Call<NetworkLoginResponse>, t: Throwable) {
                        onLoading(false)
                        onMessage("เชื่อมต่อ Server หลังบ้านไม่ได้")
                    }
                })
        }
        .addOnFailureListener {
            onLoading(false)
            onMessage("ไม่สามารถดึง FCM Token ได้")
            Log.e("FCM", "Get Token failed", it)
        }
}

// ฟังก์ชัน: แสดงหน้าเข้าสู่ระบบ
@Composable
fun LoginScreen() {
    val context = LocalContext.current
    val tokenManager = remember { SecureTokenManager(context) }
    var username by remember { mutableStateOf("test@example.com") }
    var password by remember { mutableStateOf("12345678") }
    var msg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        AppRouter.navigateTo(route = AppRoute.Home, popUpTo = AppRoute.Login)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (msg.isNotEmpty()) {
            Text(msg)
            Spacer(modifier = Modifier.height(8.dp))
        }

        TextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Username") }
        )

        Spacer(modifier = Modifier.height(8.dp))

        TextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            enabled = !isLoading,
            onClick = {
                performLogin(
                    username = username,
                    password = password,
                    tokenManager = tokenManager,
                    onLoading = { isLoading = it },
                    onMessage = { msg = it },
                    onSuccess = {
                        requestNotificationPermission(context, permissionLauncher) {
                            AppRouter.navigateTo(route = AppRoute.Home, popUpTo = AppRoute.Login)
                        }
                    }
                )
            }
        ) {
            Text(if (isLoading) "กำลังเข้าสู่ระบบ..." else "ยิง API Login")
        }
    }
}
