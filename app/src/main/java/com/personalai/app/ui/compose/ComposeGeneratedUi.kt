package com.personalai.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Renders a versioned, validated UI description using native Compose components.
 * No model-authored code, HTML, or JavaScript is executed here.
 */
@Composable
internal fun InlineUiRenderer(
    specJson: String,
    onPrompt: (String) -> Unit,
    onOpenArtifact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = remember(specJson) { runCatching { JSONObject(specJson) }.getOrNull() }
    val components = spec?.optJSONArray("components") ?: return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            spec.optString("title").takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            for (index in 0 until components.length()) {
                val component = components.optJSONObject(index) ?: continue
                when (component.optString("type")) {
                    "text" -> {
                        val style = component.optString("style", "body")
                        Text(
                            component.optString("text"),
                            fontSize = when (style) {
                                "title" -> 19.sp
                                "caption" -> 12.sp
                                else -> 14.sp
                            },
                            fontWeight = if (style == "title") FontWeight.SemiBold else FontWeight.Normal,
                            color = if (style == "caption") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    "stat" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(component.optString("label"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(component.optString("value"), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                            component.optString("caption").takeIf { it.isNotBlank() }?.let {
                                Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    "bullets" -> {
                        val items = component.optJSONArray("items") ?: continue
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            for (bulletIndex in 0 until items.length()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
                                    Text(items.optString(bulletIndex), fontSize = 14.sp)
                                }
                            }
                        }
                    }
                    "button" -> {
                        val label = component.optString("label")
                        val action = component.optString("action")
                        Button(
                            onClick = {
                                when (action) {
                                    "send_prompt" -> onPrompt(component.optString("prompt"))
                                    "open_artifact" -> onOpenArtifact(component.optString("path"))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(label)
                        }
                    }
                    "divider" -> HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                }
            }
        }
    }
}
