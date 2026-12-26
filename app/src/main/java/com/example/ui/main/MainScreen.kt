package com.example.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.tn5250.ConnectionState
import com.example.ui.profiles.ProfilesScreen
import com.example.ui.spool.SpoolFilesScreen
import com.example.ui.sql.SqlConsoleScreen
import com.example.ui.status.SystemStatusScreen
import com.example.ui.terminal.TerminalScreen
import com.example.ui.terminal.TerminalSessionEntry
import com.example.ui.terminal.TerminalSessionManager

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Profiles : Screen("profiles", "Hosts", Icons.Default.Computer)
    data object Status : Screen("status", "Status", Icons.Default.Storage)
    data object Spool : Screen("spool", "Spool", Icons.Default.Description)
    data object Sql : Screen("sql", "SQL", Icons.Default.TableChart)
}

@Composable
fun MainScreen(
    sessionManager: TerminalSessionManager = viewModel()
) {
    val navController = rememberNavController()
    val sessions by sessionManager.sessions.collectAsStateWithLifecycle()
    val activeSessionId by sessionManager.activeSessionId.collectAsStateWithLifecycle()

    val activeSession = remember(sessions, activeSessionId) {
        if (activeSessionId == null) null
        else sessions.firstOrNull { it.sessionId == activeSessionId }
    }

    val items = listOf(
        Screen.Profiles,
        Screen.Status,
        Screen.Spool,
        Screen.Sql
    )

    if (activeSession != null) {
        TerminalScreen(
            sessions = sessions,
            activeSession = activeSession,
            onSelectTab = { sessionManager.switchToSession(it) },
            onCloseTab = { sessionManager.closeSession(it) },
            onNewTab = {
                sessionManager.minimizeToMenu()
                navController.navigate(Screen.Profiles.route) {
                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                    launchSingleTop = true
                }
            },
            onMinimize = { sessionManager.minimizeToMenu() }
        )
        return
    }

    Scaffold(
        bottomBar = {
            Column {
                if (sessions.isNotEmpty()) {
                    ActiveSessionsResumeBar(
                        sessions = sessions,
                        onOpenSession = { sessionManager.switchToSession(it) },
                        onCloseSession = { sessionManager.closeSession(it) }
                    )
                }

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
                        sessionManager.openNewSession(profile)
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

@Composable
private fun ActiveSessionsResumeBar(
    sessions: List<TerminalSessionEntry>,
    onOpenSession: (String) -> Unit,
    onCloseSession: (String) -> Unit
) {
    Surface(
        color = Color(0xFF0E1410),
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "SESI AKTIF:",
                color = Color(0xFF00A844),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
            sessions.forEach { entry ->
                val state by entry.client.connectionState.collectAsStateWithLifecycle()
                val dotColor = when (state) {
                    is ConnectionState.Connected -> Color(0xFF00FF66)
                    is ConnectionState.Error -> Color(0xFFFF5555)
                    is ConnectionState.Connecting, is ConnectionState.Negotiating -> Color(0xFFFFD54F)
                    ConnectionState.Disconnected -> Color.Gray
                }
                Surface(
                    color = Color(0xFF153420),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF00FF66).copy(alpha = 0.6f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onOpenSession(entry.sessionId) }
                        .testTag("resume_session_${entry.sessionId}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = entry.tabTitle,
                            color = Color(0xFFF2FFF5),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        IconButton(
                            onClick = { onCloseSession(entry.sessionId) },
                            modifier = Modifier.testTag("resume_close_${entry.sessionId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup ${entry.tabTitle}",
                                tint = Color(0xFF00FF66),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
