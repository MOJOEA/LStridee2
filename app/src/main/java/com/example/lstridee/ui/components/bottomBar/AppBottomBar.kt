package com.example.lstridee.ui.components.bottomBar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import com.example.lstridee.AppRoute
import com.example.lstridee.AppRouter

private data class BottomNavItem(
    val label: String,
    val route: AppRoute,
    val icon: ImageVector
)

@Composable
fun AppBottomBar(currentDestination: NavDestination?) {
    // กำหนดรายการเมนูตามลำดับที่ต้องการโดยใช้ AppRoute
    val navItems = listOf(
        BottomNavItem("Post", AppRoute.PostMain, Icons.Filled.Article),
        BottomNavItem("Club", AppRoute.ClubMain, Icons.Filled.Groups),
        BottomNavItem("Record", AppRoute.RecordMain, Icons.Filled.DirectionsRun),
        BottomNavItem("Temp", AppRoute.TempMain, Icons.Filled.Widgets),
        BottomNavItem("Profile", AppRoute.UserMain, Icons.Filled.Person)
    )

    NavigationBar {
        navItems.forEach { item ->
            // เช็กว่าหน้าจอปัจจุบันตรงกับ Route ของปุ่มนี้หรือไม่
            val isSelected = currentDestination?.hierarchy?.any {
                it.hasRoute(item.route::class)
            } == true

            NavigationBarItem(
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        maxLines = 1
                    )
                },
                selected = isSelected,
                onClick = {
                    if (!isSelected) {
                        AppRouter.navigateTo(item.route)
                    }
                }
            )
        }
    }
}
