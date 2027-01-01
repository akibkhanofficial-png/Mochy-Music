package com.mochyy.mochymusic.ui.screens.together

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.together.auth.TogetherGoogleSignIn
import com.mochyy.mochymusic.together.room.TogetherControlMode
import com.mochyy.mochymusic.together.room.TogetherRoom
import com.mochyy.mochymusic.together.room.TogetherRoomRepository
import kotlinx.coroutines.launch

@Composable
fun TogetherScreen(navController: NavController) {
    val activity = LocalContext.current as? Activity
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(TogetherGoogleSignIn.currentUser()) }
    var room by remember { mutableStateOf<TogetherRoom?>(null) }
    var roomCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    fun launchRoomAction(action: suspend () -> TogetherRoom) {
        if (busy) return
        busy = true
        error = null
        info = null
        scope.launch {
            try {
                room = action()
                roomCode = room?.code.orEmpty()
                info = "Connected to room."
            } catch (t: Throwable) {
                error = t.message ?: "Room operation failed. Please try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Listen Together", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Listen privately with one other person. Both phones play their own music stream; the room shares playback state.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (user == null) {
                    Text("Not signed in", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (TogetherGoogleSignIn.isAvailable()) "Sign in with Google to create or join a private room."
                        else "Listen Together sign-in requires Google Play Services and is unavailable in this FOSS build.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text(user?.displayName ?: "Google account", style = MaterialTheme.typography.titleMedium)
                    user?.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text("Firebase account connected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (busy) {
            CircularProgressIndicator()
        } else if (user == null) {
            if (TogetherGoogleSignIn.isAvailable()) {
                Button(
                    enabled = activity != null,
                    onClick = {
                        if (activity == null) {
                            error = "Google sign-in needs an Activity context."
                        } else {
                            busy = true
                            error = null
                            scope.launch {
                                try {
                                    user = TogetherGoogleSignIn.signIn(activity)
                                } catch (t: Throwable) {
                                    error = t.message ?: "Google sign-in failed. Please try again."
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Continue with Google") }
            }
        } else if (room == null) {
            Button(
                onClick = { launchRoomAction { TogetherRoomRepository.createRoom() } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Create private room") }

            Text("Or join using a six-digit room code", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = roomCode,
                onValueChange = { value -> roomCode = value.filter(Char::isDigit).take(6) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Room code") },
                singleLine = true,
            )
            OutlinedButton(
                onClick = { launchRoomAction { TogetherRoomRepository.joinRoom(roomCode) } },
                enabled = roomCode.length == 6,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Join room") }
            OutlinedButton(
                onClick = {
                    if (activity != null) {
                        busy = true
                        scope.launch {
                            try {
                                TogetherGoogleSignIn.signOut(activity)
                                user = null
                                roomCode = ""
                            } catch (t: Throwable) {
                                error = t.message ?: "Sign out failed."
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Sign out") }
        } else {
            val activeRoom = room!!
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Your private room", style = MaterialTheme.typography.titleMedium)
                    Text(activeRoom.code, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                    Text(
                        if (activeRoom.guestUid == null) "Waiting for the other person to join"
                        else "Both members have joined",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("Members: ${activeRoom.memberCount}/2", style = MaterialTheme.typography.bodySmall)
                    Text("Control mode: ${activeRoom.controlMode.name.replace('_', ' ')}", style = MaterialTheme.typography.bodyMedium)
                    if (activeRoom.hostUid == user?.uid) {
                        OutlinedButton(
                            onClick = {
                                val next = if (activeRoom.controlMode == TogetherControlMode.HOST_ONLY) TogetherControlMode.SHARED else TogetherControlMode.HOST_ONLY
                                busy = true
                                error = null
                                scope.launch {
                                    try {
                                        TogetherRoomRepository.setControlMode(activeRoom.code, next)
                                        room = TogetherRoomRepository.readRoom(activeRoom.code)
                                    } catch (t: Throwable) {
                                        error = t.message ?: "Could not change control mode."
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (activeRoom.controlMode == TogetherControlMode.HOST_ONLY) "Switch to Shared Control" else "Switch to Host-only DJ")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            launchRoomAction {
                                TogetherRoomRepository.readRoom(activeRoom.code)
                                    ?: throw IllegalStateException("This room no longer exists.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Refresh room") }
                    Text(
                        "Room setup is connected. Live playback sync, chat, invites and automatic cleanup are still being built.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    room = null
                    roomCode = ""
                    info = "You left this screen. Room cleanup is not enabled yet."
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Close room view") }
        }

        info?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(8.dp))
    }
}
