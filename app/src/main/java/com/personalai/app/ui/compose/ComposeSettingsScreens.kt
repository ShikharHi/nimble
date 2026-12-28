package com.personalai.app

import com.personalai.app.data.preferences.AppPreferences
import com.personalai.app.agent.tools.TavilySearchClient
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
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { AppPreferences(context) }
    var assistantName by remember { mutableStateOf(prefs.getString("ai_name", "Personal AI")) }
    var preferredName by remember { mutableStateOf(prefs.getString("preferred_name", "")) }
    var personality by remember { mutableStateOf(prefs.getString("personality", "Helpful, honest, warm, and conversational.")) }
    var detailed by remember { mutableStateOf(prefs.getBoolean("detailed_responses", false)) }
    var light by remember { mutableStateOf(lightTheme) }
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

