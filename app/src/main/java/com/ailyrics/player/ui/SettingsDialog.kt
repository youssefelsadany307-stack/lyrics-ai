package com.ailyrics.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ailyrics.player.model.AiProvider

@Composable
fun SettingsDialog(
    initialProvider: AiProvider,
    getApiKey: (AiProvider) -> String,
    getModel: (AiProvider) -> String,
    initialLanguageHint: String,
    onDismiss: () -> Unit,
    onSave: (AiProvider, String, String, String) -> Unit,
    onClearCache: () -> Unit,
) {
    var provider by remember { mutableStateOf(initialProvider) }
    var apiKey by remember(provider) { mutableStateOf(getApiKey(provider)) }
    var model by remember(provider) { mutableStateOf(getModel(provider)) }
    var languageHint by remember { mutableStateOf(initialLanguageHint) }
    var showKey by remember { mutableStateOf(false) }
    var cacheCleared by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات الذكاء الاصطناعي") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "اختر مزوّد الذكاء الاصطناعي:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiProvider.entries.forEach { item ->
                        FilterChip(
                            selected = provider == item,
                            onClick = { provider = item },
                            label = { Text(item.displayName) },
                        )
                    }
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    placeholder = { Text("أدخل مفتاح ${provider.displayName}") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "إظهار/إخفاء المفتاح",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("الموديل (Model)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = languageHint,
                    onValueChange = { languageHint = it },
                    label = { Text("تلميح اللغة (اختياري)") },
                    placeholder = { Text("مثال: ar أو en (اتركه فارغاً للتعرف التلقائي)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onClearCache()
                            cacheCleared = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (cacheCleared) "تم مسح الكاش ✓" else "مسح الكلمات المحفوظة")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(provider, apiKey, model, languageHint)
                    onDismiss()
                }
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
