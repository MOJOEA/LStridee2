package com.example.lstridee.ui.screens.club

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.lstridee.AppRouter
import com.example.lstridee.ui.components.bottomBar.AppBottomBar
import com.example.lstridee.ui.components.topBar.AppTopBar

@Composable
fun ClubMainScreen() {
    // ดึง currentDestination ปัจจุบันเพื่อส่งให้ TopBar และ BottomBar
    val navBackStackEntry = AppRouter.navController?.currentBackStackEntryAsState()?.value
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        topBar = {
            AppTopBar(currentDestination = currentDestination)
        },
        bottomBar = {
            AppBottomBar(currentDestination = currentDestination)
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Club Main Screen",
                fontSize = 24.sp
            )
        }
    }
}
