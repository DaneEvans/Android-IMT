package com.daneevans.imt.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.daneevans.imt.ui.noticeboard.NoticeBoardScreen
import com.daneevans.imt.ui.statusboard.StatusBoardScreen

sealed class Screen(val route: String, val label: String) {
    object NoticeBoard : Screen("notice_board", "Notice Board")
    object StatusBoard : Screen("status_board", "Status Board")
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val screens = listOf(Screen.NoticeBoard, Screen.StatusBoard)

    Scaffold(
        bottomBar = {
            NavigationBar {
                screens.forEach { screen ->
                    NavigationBarItem(
                        icon = {
                            when (screen) {
                                is Screen.NoticeBoard -> Icon(Icons.Filled.Notifications, contentDescription = screen.label)
                                is Screen.StatusBoard -> Icon(Icons.Filled.People, contentDescription = screen.label)
                            }
                        },
                        label = { Text(screen.label) },
                        selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.NoticeBoard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.NoticeBoard.route) { NoticeBoardScreen() }
            composable(Screen.StatusBoard.route) { StatusBoardScreen() }
        }
    }
}
