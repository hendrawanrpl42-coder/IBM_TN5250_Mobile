package com.example.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ConnectionProfile
import com.example.ui.profiles.ProfilesScreen
import com.example.ui.spool.SpoolFilesScreen
import com.example.ui.sql.SqlConsoleScreen
import com.example.ui.status.SystemStatusScreen
import com.example.ui.terminal.TerminalScreen

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Profiles : Screen("profiles", "Hosts", Icons.Default.Computer)
    data object Status : Screen("status", "Status", Icons.Default.Storage)
    data object Spool : Screen("spool", "Spool", Icons.Default.Description)
    data object Sql : Screen("sql", "SQL", Icons.Default.TableChart)
}

@Composable
fun MainScreen() {
    val navController = rememberNavController()
    var selectedProfileForTerminal by remember { mutableStateOf<ConnectionProfile?>(null) }

    val items = listOf(
        Screen.Profiles,
        Screen.Status,
        Screen.Spool,
        Screen.Sql
    )

    if (selectedProfileForTerminal != null) {
        TerminalScreen(
            profile = selectedProfileForTerminal!!,
            onBack = { selectedProfileForTerminal = null }
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                items.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = currentRoute == screen.route,
                        onClick = {
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        modifier = Modifier.testTag("nav_item_${screen.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Profiles.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Screen.Profiles.route) {
                ProfilesScreen(
                    onConnectProfile = { profile ->
                        selectedProfileForTerminal = profile
                    }
                )
            }
            composable(Screen.Status.route) {
                SystemStatusScreen()
            }
            composable(Screen.Spool.route) {
                SpoolFilesScreen()
            }
            composable(Screen.Sql.route) {
                SqlConsoleScreen()
            }
        }
    }
}
