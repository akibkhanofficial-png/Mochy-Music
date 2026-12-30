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
import com.google.firebase.auth.FirebaseUser
import com.mochyy.mochymusic.together.auth.TogetherGoogleSignIn
import kotlinx.coroutines.launch

@Composable
fun TogetherScreen(navController: NavController) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(TogetherGoogleSignIn.currentUser()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Listen Together", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Sign in with Google to connect your account. Your Firebase user ID will be used for private room membership.",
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
                    Text("Google sign-in is available in the GMS build.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(user?.displayName ?: "Google account", style = MaterialTheme.typography.titleMedium)
                    user?.email?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text("Firebase UID verified", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (busy) {
            CircularProgressIndicator()
        } else if (user == null) {
            Button(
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
        } else {
            OutlinedButton(
                onClick = {
                    if (activity != null) {
                        busy = true
                        scope.launch {
                            try {
                                TogetherGoogleSignIn.signOut(activity)
                                user = null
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
            Text("Room creation and invitations are the next Together step.", style = MaterialTheme.typography.bodyMedium)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(8.dp))
    }
}
