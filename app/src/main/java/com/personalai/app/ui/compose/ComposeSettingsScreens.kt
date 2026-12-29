package com.personalai.app

import com.personalai.app.data.preferences.AppPreferences
import com.personalai.app.agent.tools.TavilySearchClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun SettingsPage(
    onSave: (String, String, String, Boolean, Boolean) -> Unit,
    onProviders: () -> Unit, onMemory: () -> Unit, lightTheme: Boolean,
    termuxStatus: String, termuxTesting: Boolean,
    onTestTermux: () -> Unit, onInstallTermux: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { AppPreferences(context) }
    var assistantName by remember { mutableStateOf(prefs.getString("ai_name", "Personal AI")) }
    var preferredName by remember { mutableStateOf(prefs.getString("preferred_name", "")) }
    var personality by remember { mutableStateOf(prefs.getString("personality", "Helpful, honest, warm, and conversational.")) }
    var detailed by remember { mutableStateOf(prefs.getBoolean("detailed_responses", false)) }
    var light by remember { mutableStateOf(lightTheme) }
    val secretStore = remember(context) { SecretStore(context) }
    val scope = rememberCoroutineScope()
    var tavilyApiKey by remember { mutableStateOf("") }
    var tavilyConfigured by remember {
        mutableStateOf(runCatching { secretStore.get(SecretStore.TAVILY_API_KEY).isNotBlank() }.getOrDefault(false))
    }
    var showTavilyKey by remember { mutableStateOf(false) }
    var testingTavily by remember { mutableStateOf(false) }
    var tavilyStatus by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("Personalize your assistant", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        Text("Choose how your AI looks and responds.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 18.dp))
        FormSection("Assistant")
        OutlinedTextField(assistantName, { assistantName = it }, label = { Text("Assistant name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(preferredName, { preferredName = it }, label = { Text("Your preferred name (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(personality, { personality = it }, label = { Text("Personality and instructions") }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6)
        SettingSwitch("Detailed responses", "Prefer more complete explanations.", detailed) { detailed = it }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        FormSection("Web search")
        Text(
            "Add your own Tavily API key to let Nimble search the web. The key is encrypted with Android Keystore and stays on this device.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
        )
        OutlinedTextField(
            value = tavilyApiKey,
            onValueChange = { tavilyApiKey = it; tavilyStatus = "" },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Tavily API key") },
            placeholder = { Text(if (tavilyConfigured) "Saved key · enter a new key to replace" else "tvly-…") },
            singleLine = true,
            visualTransformation = if (showTavilyKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            trailingIcon = {
                IconButton(onClick = { showTavilyKey = !showTavilyKey }) {
                    Icon(
                        if (showTavilyKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showTavilyKey) "Hide API key" else "Show API key"
                    )
                }
            }
        )
        if (tavilyConfigured) {
            Text("A Tavily key is saved securely on this device.", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            OutlinedButton(
                onClick = {
                    val candidate = tavilyApiKey.trim()
                    scope.launch {
                        testingTavily = true
                        tavilyStatus = "Testing Tavily connection…"
                        try {
                            withContext(Dispatchers.IO) {
                                TavilySearchClient().search(
                                    apiKey = candidate,
                                    query = "Tavily API connection test",
                                    maxResults = 1,
                                    includeAnswer = false
                                )
                            }
                            tavilyStatus = "Connection successful. Save the key to enable web search."
                        } catch (error: Exception) {
                            tavilyStatus = "Connection failed: " + (error.message ?: "Unable to reach Tavily").take(220)
                        } finally {
                            testingTavily = false
                        }
                    }
                },
                enabled = tavilyApiKey.isNotBlank() && !testingTavily
            ) { Text(if (testingTavily) "Testing…" else "Test key") }
            Button(
                onClick = {
                    val candidate = tavilyApiKey.trim()
                    if (candidate.isNotBlank()) {
                        secretStore.put(SecretStore.TAVILY_API_KEY, candidate)
                        tavilyApiKey = ""
                        tavilyConfigured = true
                        tavilyStatus = "Tavily key saved securely."
                    }
                },
                enabled = tavilyApiKey.isNotBlank() && !testingTavily
            ) { Text("Save key") }
        }
        if (tavilyStatus.isNotBlank()) {
            Text(tavilyStatus, color = if (tavilyStatus.startsWith("Connection failed")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        if (tavilyConfigured) {
            TextButton(
                onClick = {
                    secretStore.remove(SecretStore.TAVILY_API_KEY)
                    tavilyApiKey = ""
                    tavilyConfigured = false
                    tavilyStatus = "Saved Tavily key removed."
                },
                modifier = Modifier.padding(top = 2.dp)
            ) { Text("Remove saved Tavily key", color = MaterialTheme.colorScheme.error) }
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        FormSection("Termux development environment")
        Text(
            "Optional integration for a fuller Linux command environment. Termux is installed separately; Nimble never installs packages or runs commands without your approval.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onInstallTermux) { Text("Install Termux") }
            Button(onClick = onTestTermux, enabled = !termuxTesting) {
                Text(if (termuxTesting) "Testing…" else "Test connection")
            }
        }
        if (termuxStatus.isNotBlank()) {
            Text(
                termuxStatus,
                color = if (termuxStatus.startsWith("Connection failed") || termuxStatus.startsWith("Termux is not"))
                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Text(
            "Setup: install and open Termux, then run: mkdir -p ~/.termux && echo 'allow-external-apps=true' >> ~/.termux/termux.properties. Grant Nimble the 'Run commands in Termux environment' permission in Android Settings. To add developer tools in Termux, run: pkg update && pkg install python nodejs git.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            "This first integration step only verifies the Termux connection and installed tools. Nimble's current agent terminal remains on its restricted Android runner until shared-workspace synchronization is implemented.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        FormSection("Appearance")
        SettingSwitch("Light theme", "Use a brighter interface.", light) { light = it }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        FormSection("App")
        SettingsLink("Model providers", "Manage API connections and models", Icons.Default.Tune, onProviders)
        SettingsLink("Personal memory", "View and manage saved memories", Icons.Default.Memory, onMemory)
        Spacer(Modifier.height(22.dp))
        Button(onClick = { onSave(assistantName.ifBlank { "Personal AI" }, preferredName, personality, detailed, light) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Save settings")
        }
        Spacer(Modifier.height(22.dp))
    }
}

