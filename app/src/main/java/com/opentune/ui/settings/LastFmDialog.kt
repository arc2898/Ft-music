package com.opentune.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import com.opentune.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.opentune.data.lastfm.LastFm
import com.opentune.ui.components.FloatingDialog
import com.opentune.ui.components.SheetButton
import kotlinx.coroutines.launch

private val LASTFM_CREDENTIAL = Regex("[a-fA-F0-9]{32}")

/**
 * Connects Last.fm with the listener's own application credentials. The password
 * is exchanged once for a session key and is not kept.
 */
@Composable
fun LastFmDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var apiKey by remember { mutableStateOf(LastFm.apiKey) }
    var apiSecret by remember { mutableStateOf(LastFm.secret) }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val credentialsValid = LASTFM_CREDENTIAL.matches(apiKey.trim()) && LASTFM_CREDENTIAL.matches(apiSecret.trim())

    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect Last.fm") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Use your own Last.fm API application. The key and shared secret stay in this app's private storage; they are not built into FT-music. Your Last.fm password is sent only to Last.fm and is not saved.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = { uriHandler.openUri("https://www.last.fm/api/account/create") }) {
                    Text("Create a Last.fm API application")
                }
                OutlinedTextField(
                    apiKey, { apiKey = it },
                    label = { Text("API key") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    apiSecret, { apiSecret = it },
                    label = { Text("Shared secret") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if ((apiKey.isNotBlank() || apiSecret.isNotBlank()) && !credentialsValid) {
                    Text(
                        "Both application credentials must be 32 hexadecimal characters.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    user, { user = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    password, { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            SheetButton(
                text = "Sign in",
                loading = busy,
                enabled = !busy && credentialsValid && user.isNotBlank() && password.isNotEmpty(),
                onClick = {
                    busy = true
                    error = null
                    runCatching { LastFm.setApiCredentials(apiKey, apiSecret) }
                        .onFailure { error = it.message ?: "Couldn't save Last.fm credentials" }
                    if (error == null) {
                        scope.launch {
                            LastFm.signIn(user.trim(), password)
                                .onSuccess { onDismiss() }
                                .onFailure { error = it.message ?: "Couldn't sign in" }
                            password = ""
                            busy = false
                        }
                    } else {
                        password = ""
                        busy = false
                    }
                },
            )
        },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}
