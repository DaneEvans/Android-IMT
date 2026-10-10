package goneepic.imt.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import goneepic.imt.meshtastic.MeshtasticCommunicator
import goneepic.imt.ui.conversations.ConversationsScreen
import goneepic.imt.ui.noticeboard.NoticeBoardScreen
import goneepic.imt.ui.radio.RadioScreen
import goneepic.imt.ui.statusboard.StatusBoardScreen

sealed class Screen(val route: String, val label: String) {
    object NoticeBoard : Screen("notice_board", "Notice Board")
    object StatusBoard : Screen("status_board", "Status Board")
    object Conversations : Screen("conversations", "Conversations")
    object Radio : Screen("radio", "Radio")
}

@Composable
fun AppNavigation(meshtasticCommunicator: MeshtasticCommunicator) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    val screens = listOf(Screen.NoticeBoard, Screen.StatusBoard, Screen.Conversations, Screen.Radio)

    LaunchedEffect(meshtasticCommunicator) {
        meshtasticCommunicator.receivedPacketEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    screens.forEach { screen ->
                        NavigationBarItem(
                            icon = {
                                when (screen) {
                                    is Screen.NoticeBoard -> Icon(Icons.Filled.Notifications, contentDescription = screen.label)
                                    is Screen.StatusBoard -> Icon(Icons.Filled.People, contentDescription = screen.label)
                                    is Screen.Conversations -> Icon(Icons.Filled.Chat, contentDescription = screen.label)
                                    is Screen.Radio -> Icon(Icons.Filled.Bluetooth, contentDescription = screen.label)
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
                composable(Screen.Conversations.route) { ConversationsScreen() }
                composable(Screen.Radio.route) { RadioScreen() }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp)
        )
    }
}


