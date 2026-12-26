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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tn5250.ConnectionState
import com.example.ui.profiles.ProfilesScreen
import com.example.ui.terminal.TerminalScreen
import com.example.ui.terminal.TerminalSessionEntry
import com.example.ui.terminal.TerminalSessionManager

@Composable
fun MainScreen(
    sessionManager: TerminalSessionManager = viewModel()
) {
    val sessions by sessionManager.sessions.collectAsStateWithLifecycle()
    val activeSessionId by sessionManager.activeSessionId.collectAsStateWithLifecycle()

    val activeSession = remember(sessions, activeSessionId) {
        if (activeSessionId == null) null
        else sessions.firstOrNull { it.sessionId == activeSessionId }
    }

    if (activeSession != null) {
        TerminalScreen(
            sessions = sessions,
            activeSession = activeSession,
            onSelectTab = { sessionManager.switchToSession(it) },
            onCloseTab = { sessionManager.closeSession(it) },
            onNewTab = { sessionManager.minimizeToMenu() },
            onMinimize = { sessionManager.minimizeToMenu() }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                ProfilesScreen(
                    onConnectProfile = { profile ->
                        sessionManager.openNewSession(profile)
                    }
                )
            }

            if (sessions.isNotEmpty()) {
                ActiveSessionsResumeBar(
                    sessions = sessions,
                    onOpenSession = { sessionManager.switchToSession(it) },
                    onCloseSession = { sessionManager.closeSession(it) }
                )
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
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
