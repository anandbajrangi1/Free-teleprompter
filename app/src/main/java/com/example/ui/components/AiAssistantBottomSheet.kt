package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ScriptAction
import com.example.ai.ScriptTone
import com.example.ai.ScriptType
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantBottomSheet(
    initialPrompt: String = "",
    isLoading: Boolean,
    resultText: String?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onGenerate: (ScriptAction, String, ScriptType, ScriptTone, Int) -> Unit,
    onApply: () -> Unit
) {
    var promptInput by remember { mutableStateOf(initialPrompt) }
    var selectedAction by remember { mutableStateOf(ScriptAction.GENERATE_NEW) }
    var selectedType by remember { mutableStateOf(ScriptType.YOUTUBE) }
    var selectedTone by remember { mutableStateOf(ScriptTone.CONVERSATIONAL) }
    var durationMinutes by remember { mutableIntStateOf(2) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BorderDark) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = PrompterSecondary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Gemini AI Script Assistant",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )
                    Text(
                        text = "Craft high-impact scripts tailored for speech",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Selection
            Text(
                text = "What would you like to do?",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondaryDark
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedAction == ScriptAction.GENERATE_NEW,
                    onClick = { selectedAction = ScriptAction.GENERATE_NEW },
                    label = { Text("New Script", fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrompterPrimary,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = selectedAction == ScriptAction.REWRITE_CONVERSATIONAL,
                    onClick = { selectedAction = ScriptAction.REWRITE_CONVERSATIONAL },
                    label = { Text("Rewrite Spoken", fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrompterPrimary,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = selectedAction == ScriptAction.ADD_PAUSES,
                    onClick = { selectedAction = ScriptAction.ADD_PAUSES },
                    label = { Text("Add Pauses", fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrompterPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Topic / Text Input
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                label = {
                    Text(
                        if (selectedAction == ScriptAction.GENERATE_NEW) "Topic, theme, or key ideas..."
                        else "Paste or type text to enhance..."
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp)
                    .testTag("ai_prompt_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrompterPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = TextPrimaryDark,
                    unfocusedTextColor = TextPrimaryDark
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Script Type and Tone Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Format", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    var expandedType by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { expandedType = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(selectedType.displayName, maxLines = 1, fontSize = 12.sp, color = TextPrimaryDark)
                    }
                    DropdownMenu(
                        expanded = expandedType,
                        onDismissRequest = { expandedType = false }
                    ) {
                        ScriptType.values().forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.displayName) },
                                onClick = {
                                    selectedType = type
                                    expandedType = false
                                }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("Tone", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    var expandedTone by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { expandedTone = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(selectedTone.displayName, maxLines = 1, fontSize = 12.sp, color = TextPrimaryDark)
                    }
                    DropdownMenu(
                        expanded = expandedTone,
                        onDismissRequest = { expandedTone = false }
                    ) {
                        ScriptTone.values().forEach { tone ->
                            DropdownMenuItem(
                                text = { Text(tone.displayName) },
                                onClick = {
                                    selectedTone = tone
                                    expandedTone = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Duration Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Speaking Duration Target",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondaryDark
                )
                Text(
                    text = "$durationMinutes min (~${durationMinutes * 130} words)",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrompterSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = durationMinutes.toFloat(),
                onValueChange = { durationMinutes = it.toInt() },
                valueRange = 1f..6f,
                steps = 4,
                colors = SliderDefaults.colors(
                    thumbColor = PrompterPrimary,
                    activeTrackColor = PrompterPrimary
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Generate Button
            Button(
                onClick = {
                    onGenerate(selectedAction, promptInput, selectedType, selectedTone, durationMinutes)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_generate_button"),
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("AI is writing your script...")
                } else {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate with Gemini AI", fontWeight = FontWeight.Bold)
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    color = PrompterError,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Results Section
            if (!resultText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = BorderDark)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Generated Script Preview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrompterAccent
                    )
                    Text(
                        text = "${resultText.split(Regex("\\s+")).size} words",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryDark
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = SurfaceVariantDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = resultText,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimaryDark,
                        lineHeight = 22.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        onApply()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_apply_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrompterSuccess)
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Insert into Script Editor", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
