package com.example.lstridee.ui.components.topBar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.example.lstridee.AppRoute
import com.example.lstridee.AppRouter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(currentDestination: NavDestination?) {
    TopAppBar(
        title = { },
        // กำหนดสีพื้นหลังให้ใช้โทนเดียวกับ NavigationBar ด้านล่าง
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        actions = {
            // ปุ่มที่ 1: ไปหน้า TestScreen (Route: AppRoute.Home)
            val isTestSelected = currentDestination?.hasRoute<AppRoute.Home>() == true
            TextButton(
                onClick = {
                    if (!isTestSelected) {
                        AppRouter.navigateTo(AppRoute.Home)
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = "TestScreen",
                    tint = if (isTestSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "TestScreen",
                    fontWeight = if (isTestSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isTestSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ปุ่มที่ 2: ไปหน้า ChatScreen (Route: AppRoute.Chat)
            val isChatSelected = currentDestination?.hasRoute<AppRoute.Chat>() == true
            TextButton(
                onClick = {
                    if (!isChatSelected) {
                        // เรียก AppRoute.Chat() ได้เลย ระบบจะใช้ค่า Default chatId ที่ตั้งไว้ให้อัตโนมัติ
                        AppRouter.navigateTo(AppRoute.Chat())
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Chat,
                    contentDescription = "ChatScreen",
                    tint = if (isChatSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "ChatScreen",
                    fontWeight = if (isChatSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isChatSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
