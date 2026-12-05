package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PrompterConfig
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    config: PrompterConfig,
    onUpdateWpm: (Int) -> Unit,
    onUpdateFontSize: (Int) -> Unit,
    onUpdateCountdown: (Int) -> Unit,
    onToggleMirror: (Boolean) -> Unit,
    onToggleGuideLine: (Boolean) -> Unit,
    onToggleVoiceTracking: (Boolean) -> Unit,
    onTogglePro: (Boolean) -> Unit
) {
    var showProDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark
        )
        Text(
            text = "Personalize teleprompter scrolling, studio, and AI behavior",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryDark
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Pro Status Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showProDialog = true }
                .testTag("settings_pro_card"),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = PrompterSecondary.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = PrompterSecondary,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = if (config.isProUser) "Prompter Pro Unlocked" else "Prompter Pro Features",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = if (config.isProUser) "All pro studio features active" else "Voice-tracking, AI scripts, 1080p HD",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                    }
                }

                Surface(
                    color = if (config.isProUser) PrompterSuccess.copy(alpha = 0.2f) else PrompterPrimary,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = if (config.isProUser) "ACTIVE" else "VIEW",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Default Teleprompter Reading Settings
        Text(
            text = "Teleprompter Defaults",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark
        )

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Default WPM
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Default Speed", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                    Text("${config.wpm} WPM", color = PrompterSecondary, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = config.wpm.toFloat(),
                    onValueChange = { onUpdateWpm(it.toInt()) },
                    valueRange = 60f..300f,
                    colors = SliderDefaults.colors(
                        thumbColor = PrompterPrimary,
                        activeTrackColor = PrompterPrimary
                    )
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderDark)

                // Default Font Size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Default Font Size", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                    Text("${config.fontSizeSp} sp", color = PrompterSecondary, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = config.fontSizeSp.toFloat(),
                    onValueChange = { onUpdateFontSize(it.toInt()) },
                    valueRange = 18f..56f,
                    colors = SliderDefaults.colors(
                        thumbColor = PrompterPrimary,
                        activeTrackColor = PrompterPrimary
                    )
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderDark)

                // Countdown Timer Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Start Countdown", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 3, 5, 10).forEach { sec ->
                            FilterChip(
                                selected = config.countdownSeconds == sec,
                                onClick = { onUpdateCountdown(sec) },
                                label = { Text(if (sec == 0) "Off" else "${sec}s", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrompterPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderDark)

                // Mirror Mode Default
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Beam-Splitter Mirror Mode", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                        Text("Flips text horizontally for glass teleprompters", style = MaterialTheme.typography.bodySmall, color = TextSecondaryDark)
                    }
                    Switch(
                        checked = config.isMirrored,
                        onCheckedChange = onToggleMirror,
                        colors = SwitchDefaults.colors(checkedThumbColor = PrompterPrimary)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderDark)

                // Eye Contact Guide Spotlight
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Eye-Line Reading Guide", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                        Text("Highlight center line for natural camera eye contact", style = MaterialTheme.typography.bodySmall, color = TextSecondaryDark)
                    }
                    Switch(
                        checked = config.showGuideLine,
                        onCheckedChange = onToggleGuideLine,
                        colors = SwitchDefaults.colors(checkedThumbColor = PrompterPrimary)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Device & AI Capabilities
        Text(
            text = "AI & Voice Engine",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryDark
        )

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Voice Recognition Auto-Advance", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                        Text("Uses on-device speech recognizer to scroll with voice", style = MaterialTheme.typography.bodySmall, color = TextSecondaryDark)
                    }
                    Switch(
                        checked = config.isVoiceTrackingActive,
                        onCheckedChange = onToggleVoiceTracking,
                        colors = SwitchDefaults.colors(checkedThumbColor = PrompterPrimary)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderDark)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Gemini AI Scriptwriter", color = TextPrimaryDark, fontWeight = FontWeight.SemiBold)
                        Text("Server-side Gemini 2.5 Flash with smart speech templates", style = MaterialTheme.typography.bodySmall, color = TextSecondaryDark)
                    }
                    Surface(
                        color = PrompterSuccess.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("ONLINE", color = PrompterSuccess, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        // Pro Features Modal
        if (showProDialog) {
            AlertDialog(
                onDismissRequest = { showProDialog = false },
                containerColor = SurfaceDark,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PrompterSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Prompter Pro Features", color = TextPrimaryDark, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProFeatureItem("Voice-Activated Auto-Scrolling (Speech recognition)")
                        ProFeatureItem("Studio 1080p HD Video Recording with zero lag")
                        ProFeatureItem("Unlimited Gemini AI script generations & rewrites")
                        ProFeatureItem("Beam-Splitter Glass Hardware Mirror Mode")
                        ProFeatureItem("Custom WPM and Reading Margins per script")
                        ProFeatureItem("Unlimited Script and Video Take Storage")
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onTogglePro(!config.isProUser)
                            showProDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
                    ) {
                        Text(if (config.isProUser) "Switch to Free Tier" else "Enable Pro Tier")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showProDialog = false }) {
                        Text("Close", color = TextSecondaryDark)
                    }
                }
            )
        }
    }
}

@Composable
private fun ProFeatureItem(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Check, contentDescription = null, tint = PrompterSuccess, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, color = TextSecondaryDark, fontSize = 13.sp)
    }
}
