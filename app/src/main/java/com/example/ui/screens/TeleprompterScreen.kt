package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.PrompterConfig
import com.example.data.model.ScriptEntity
import com.example.ui.theme.*
import com.example.voice.VoiceTrackerManager
import com.example.voice.VoiceTrackingState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleprompterScreen(
    script: ScriptEntity?,
    config: PrompterConfig,
    voiceState: VoiceTrackingState,
    voiceTracker: VoiceTrackerManager,
    onUpdateWpm: (Int) -> Unit,
    onUpdateFontSize: (Int) -> Unit,
    onToggleMirror: (Boolean) -> Unit,
    onToggleGuideLine: (Boolean) -> Unit,
    onToggleVoiceTracking: (Boolean) -> Unit,
    onUpdateTextColor: (Int) -> Unit,
    onUpdateBgColor: (Int) -> Unit,
    onUpdateTextAlign: (TextAlign) -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        voiceTracker.stopListening()
        onBack()
    }

    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    var isPlaying by remember { mutableStateOf(false) }
    var countdownValue by remember { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showPacingDialog by remember { mutableStateOf(false) }
    var targetMinutesInput by remember { mutableStateOf("2") }
    var isScriptFinished by remember { mutableStateOf(false) }

    val rawContent = script?.content ?: "No script selected"
    val wordCount = remember(rawContent) {
        rawContent.split(Regex("\\s+")).filter { it.isNotBlank() }.size
    }

    // Microphone Permission Launcher for Voice Tracking
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onToggleVoiceTracking(true)
            voiceTracker.startListening()
        } else {
            onToggleVoiceTracking(false)
        }
    }

    // Ensure voice tracker is informed of script
    LaunchedEffect(script) {
        script?.let { voiceTracker.setScript(it.content) }
    }

    // Clean up voice tracker on dispose
    DisposableEffect(Unit) {
        onDispose {
            voiceTracker.stopListening()
        }
    }

    // Countdown handling before playing
    fun startWithCountdown() {
        if (config.countdownSeconds > 0) {
            countdownValue = config.countdownSeconds
            isPlaying = false
        } else {
            isPlaying = true
        }
    }

    LaunchedEffect(countdownValue) {
        if (countdownValue > 0) {
            delay(1000)
            countdownValue -= 1
            if (countdownValue == 0) {
                isPlaying = true
            }
        }
    }

    // Auto-Scroll Loop
    LaunchedEffect(isPlaying, config.wpm, config.fontSizeSp, config.isVoiceTrackingActive) {
        if (isPlaying && !config.isVoiceTrackingActive) {
            val pixelsPerSecond = (config.wpm.toFloat() / 60f) * (config.fontSizeSp.toFloat() * 1.6f)
            val stepDelayMs = 16L
            val stepPixels = (pixelsPerSecond * (stepDelayMs / 1000f)).coerceAtLeast(0.5f)

            var accumulatedDelta = 0f
            while (isActive && isPlaying) {
                delay(stepDelayMs)
                accumulatedDelta += stepPixels
                if (accumulatedDelta >= 1f) {
                    val intScroll = accumulatedDelta.toInt()
                    accumulatedDelta -= intScroll
                    val newPos = scrollState.value + intScroll
                    if (newPos >= scrollState.maxValue && scrollState.maxValue > 0) {
                        scrollState.scrollTo(scrollState.maxValue)
                        isPlaying = false
                        isScriptFinished = true
                        showControls = true
                        break
                    } else {
                        scrollState.scrollTo(newPos)
                    }
                }
            }
        }
    }

    // Voice tracking scroll sync
    LaunchedEffect(voiceState.matchedWordIndex, config.isVoiceTrackingActive) {
        if (config.isVoiceTrackingActive && voiceState.totalWords > 0) {
            val fraction = voiceState.matchedWordIndex.toFloat() / voiceState.totalWords.toFloat()
            val targetScroll = (scrollState.maxValue * fraction).toInt()
            if (targetScroll in 0..scrollState.maxValue) {
                scrollState.animateScrollTo(targetScroll)
            }
        }
    }

    // Auto-hide controls during playback after 3 seconds of inactivity
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            delay(3000)
            showControls = false
        } else {
            showControls = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(config.backgroundColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // Tap anywhere toggles play/pause and controls
                if (countdownValue > 0) {
                    countdownValue = 0
                    isPlaying = false
                } else {
                    isPlaying = !isPlaying
                    showControls = true
                }
            }
    ) {
        // Main Scrolling Text View (Mirrored horizontally if config.isMirrored is true)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .scale(scaleX = if (config.isMirrored) -1f else 1f, scaleY = 1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp)
                .testTag("teleprompter_text_container"),
            horizontalAlignment = when (config.textAlign) {
                TextAlign.Start -> Alignment.Start
                TextAlign.End -> Alignment.End
                else -> Alignment.CenterHorizontally
            }
        ) {
            // Generous Top Padding so first lines start right under camera reading zone
            Spacer(modifier = Modifier.height(260.dp))

            // Script Title
            Text(
                text = script?.title ?: "Prompter Pro",
                color = config.textColor.copy(alpha = 0.5f),
                fontSize = (config.fontSizeSp * 0.75f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = config.textAlign,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Script Body formatted for prompter reading
            FormattedPrompterText(
                rawText = rawContent,
                fontSizeSp = config.fontSizeSp,
                textColor = config.textColor,
                textAlign = config.textAlign,
                lineSpacingMultiplier = config.lineSpacingMultiplier
            )

            // Generous Bottom Padding so final lines can scroll to top
            Spacer(modifier = Modifier.height(450.dp))
        }

        // Center Eye-Contact Guide Line (Spotlight reading area)
        if (config.showGuideLine) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.TopCenter)
                    .padding(top = 180.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                PrompterPrimary.copy(alpha = 0.0f),
                                PrompterPrimary.copy(alpha = 0.18f),
                                PrompterPrimary.copy(alpha = 0.0f)
                            )
                        )
                    )
            ) {
                // Subtle horizontal boundary tick
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.Center),
                    thickness = 1.5.dp,
                    color = PrompterPrimary.copy(alpha = 0.4f)
                )
            }
        }

        // Countdown Overlay
        if (countdownValue > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$countdownValue",
                        fontSize = 120.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PrompterPrimary
                    )
                    Text(
                        text = "Look directly at the camera lens...",
                        fontSize = 18.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Script Finished Celebration Overlay
        if (isScriptFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = PrompterSuccess,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Great Delivery!",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You delivered $wordCount words smoothly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondaryDark
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = {
                                    isScriptFinished = false
                                    coroutineScope.launch { scrollState.scrollTo(0) }
                                    startWithCountdown()
                                }
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restart")
                            }
                            Button(
                                onClick = onBack,
                                colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
                            ) {
                                Text("Done")
                            }
                        }
                    }
                }
            }
        }

        // Floating Top & Bottom Controls (Visible on tap or when paused)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            voiceTracker.stopListening()
                            onBack()
                        }) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }

                        // Voice Tracking Status Pill
                        Surface(
                            color = if (config.isVoiceTrackingActive) PrompterSuccess.copy(alpha = 0.2f) else SurfaceVariantDark,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.clickable {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED

                                if (!hasPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    val newState = !config.isVoiceTrackingActive
                                    onToggleVoiceTracking(newState)
                                    if (newState) {
                                        voiceTracker.startListening()
                                    } else {
                                        voiceTracker.stopListening()
                                    }
                                }
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (config.isVoiceTrackingActive) Icons.Default.Mic else Icons.Default.MicOff,
                                    contentDescription = "Voice Tracking",
                                    tint = if (config.isVoiceTrackingActive) PrompterSuccess else TextSecondaryDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (config.isVoiceTrackingActive) "VOICE TRACKING ON" else "VOICE OFF",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (config.isVoiceTrackingActive) PrompterSuccess else TextSecondaryDark
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Mirror Toggle
                            IconButton(onClick = { onToggleMirror(!config.isMirrored) }) {
                                Icon(
                                    imageVector = Icons.Default.Flip,
                                    contentDescription = "Mirror",
                                    tint = if (config.isMirrored) PrompterAccent else Color.White
                                )
                            }

                            // Prompter Settings Dialog
                            IconButton(onClick = { showSettingsSheet = true }) {
                                Icon(imageVector = Icons.Default.Tune, contentDescription = "Settings", tint = Color.White)
                            }
                        }
                    }
                }

                // Bottom Floating Control Deck
                Surface(
                    color = Color.Black.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        // Speed Slider & Fine Controls (Words Per Minute)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Speed, contentDescription = null, tint = PrompterSecondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Scroll Speed: ${config.wpm} WPM",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { onUpdateWpm((config.wpm - 5).coerceAtLeast(60)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Remove, contentDescription = "Slower", tint = Color.White)
                                }
                                IconButton(
                                    onClick = { onUpdateWpm((config.wpm + 5).coerceAtMost(300)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = "Faster", tint = Color.White)
                                }
                            }
                        }

                        Slider(
                            value = config.wpm.toFloat(),
                            onValueChange = { onUpdateWpm(it.toInt()) },
                            valueRange = 60f..300f,
                            colors = SliderDefaults.colors(
                                thumbColor = PrompterPrimary,
                                activeTrackColor = PrompterPrimary,
                                inactiveTrackColor = BorderDark
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Play / Pause / Rewind Primary Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Restart button
                            IconButton(
                                onClick = {
                                    coroutineScope.launch { scrollState.scrollTo(0) }
                                    voiceTracker.seekToWord(0)
                                    isScriptFinished = false
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Replay,
                                    contentDescription = "Restart",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            // Main Play/Pause Button
                            Surface(
                                shape = CircleShape,
                                color = PrompterPrimary,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (isPlaying) {
                                            isPlaying = false
                                        } else {
                                            startWithCountdown()
                                        }
                                    }
                                    .testTag("teleprompter_play_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            // Font size quick toggle
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateFontSize((config.fontSizeSp - 2).coerceAtLeast(18)) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Text("A-", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Text("${config.fontSizeSp}", color = PrompterSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                IconButton(
                                    onClick = { onUpdateFontSize((config.fontSizeSp + 2).coerceAtMost(56)) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Text("A+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Teleprompter Settings Bottom Sheet
        if (showSettingsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showSettingsSheet = false },
                containerColor = SurfaceDark,
                dragHandle = { BottomSheetDefaults.DragHandle(color = BorderDark) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        text = "Teleprompter Display Controls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryDark
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Text Alignment Options
                    Text("Text Alignment", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onUpdateTextAlign(TextAlign.Start) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (config.textAlign == TextAlign.Start) PrompterPrimary else Color.Transparent
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, contentDescription = null, tint = Color.White)
                        }
                        OutlinedButton(
                            onClick = { onUpdateTextAlign(TextAlign.Center) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (config.textAlign == TextAlign.Center) PrompterPrimary else Color.Transparent
                            )
                        ) {
                            Icon(Icons.Default.FormatAlignCenter, contentDescription = null, tint = Color.White)
                        }
                        OutlinedButton(
                            onClick = { onUpdateTextAlign(TextAlign.End) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (config.textAlign == TextAlign.End) PrompterPrimary else Color.Transparent
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.FormatAlignRight, contentDescription = null, tint = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Text Color Options
                    Text("Text Color", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ColorChip(color = PrompterColorWhite, label = "White", isSelected = config.textColorIndex == 0) {
                            onUpdateTextColor(0)
                        }
                        ColorChip(color = PrompterColorYellow, label = "Yellow", isSelected = config.textColorIndex == 1) {
                            onUpdateTextColor(1)
                        }
                        ColorChip(color = PrompterColorGreen, label = "Green", isSelected = config.textColorIndex == 2) {
                            onUpdateTextColor(2)
                        }
                        ColorChip(color = PrompterColorCyan, label = "Cyan", isSelected = config.textColorIndex == 3) {
                            onUpdateTextColor(3)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Reading Guide Line Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Eye-Contact Guide Spotlight", style = MaterialTheme.typography.bodyMedium, color = TextPrimaryDark)
                            Text("Center banner to lock your eyes onto lens height", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                        }
                        Switch(
                            checked = config.showGuideLine,
                            onCheckedChange = onToggleGuideLine,
                            colors = SwitchDefaults.colors(checkedThumbColor = PrompterPrimary)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Auto-Pacing Calculator Button
                    OutlinedButton(
                        onClick = { showPacingDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = PrompterSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Calculate WPM from Target Speech Time", color = Color.White)
                    }
                }
            }
        }

        // Pacing Calculator Modal Dialog
        if (showPacingDialog) {
            AlertDialog(
                onDismissRequest = { showPacingDialog = false },
                containerColor = SurfaceDark,
                title = { Text("Auto-Pacing Calculator", color = TextPrimaryDark, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "This script has $wordCount words. Enter your target speaking duration in minutes:",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark
                        )
                        OutlinedTextField(
                            value = targetMinutesInput,
                            onValueChange = { targetMinutesInput = it },
                            label = { Text("Target Minutes (e.g. 2.0)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val mins = targetMinutesInput.toFloatOrNull() ?: 2.0f
                        val calculatedWpm = ((wordCount / mins).toInt()).coerceIn(60, 300)
                        Text(
                            text = "Calculated Pace: $calculatedWpm WPM",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PrompterAccent
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val mins = targetMinutesInput.toFloatOrNull() ?: 2.0f
                            val calculatedWpm = ((wordCount / mins).toInt()).coerceIn(60, 300)
                            onUpdateWpm(calculatedWpm)
                            showPacingDialog = false
                            showSettingsSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
                    ) {
                        Text("Apply Speed")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPacingDialog = false }) {
                        Text("Cancel", color = TextSecondaryDark)
                    }
                }
            )
        }
    }
}

@Composable
private fun ColorChip(
    color: Color,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) PrompterPrimary.copy(alpha = 0.25f) else SurfaceVariantDark,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, color = Color.White, fontSize = 12.sp)
        }
    }
}

@Composable
fun FormattedPrompterText(
    rawText: String,
    fontSizeSp: Int,
    textColor: Color,
    textAlign: TextAlign,
    lineSpacingMultiplier: Float
) {
    val paragraphs = rawText.split("\n\n")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy((fontSizeSp * 0.7f).dp)
    ) {
        paragraphs.forEach { paragraph ->
            val trimmed = paragraph.trim()
            if (trimmed.startsWith("##")) {
                // Section Header
                val headerText = trimmed.replace(Regex("^##+\\s*"), "")
                Text(
                    text = headerText,
                    color = PrompterAccent,
                    fontSize = (fontSizeSp * 1.15f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (trimmed.contains("[PAUSE")) {
                // Paragraph with pause marker
                val parts = parsePauseSegments(trimmed)
                Column(modifier = Modifier.fillMaxWidth()) {
                    parts.forEach { part ->
                        if (part.startsWith("[PAUSE")) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = PrompterWarning.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "⏱ $part",
                                        color = PrompterWarning,
                                        fontSize = (fontSizeSp * 0.65f).sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        } else if (part.isNotBlank()) {
                            Text(
                                text = part,
                                color = textColor,
                                fontSize = fontSizeSp.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = (fontSizeSp * lineSpacingMultiplier).sp,
                                textAlign = textAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else {
                // Standard Text Paragraph
                Text(
                    text = trimmed,
                    color = textColor,
                    fontSize = fontSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = (fontSizeSp * lineSpacingMultiplier).sp,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun parsePauseSegments(text: String): List<String> {
    val result = mutableListOf<String>()
    val pauseRegex = Regex("\\[PAUSE[^\\]]*\\]")
    var lastIdx = 0
    pauseRegex.findAll(text).forEach { match ->
        if (match.range.first > lastIdx) {
            val segment = text.substring(lastIdx, match.range.first).trim()
            if (segment.isNotEmpty()) {
                result.add(segment)
            }
        }
        result.add(match.value)
        lastIdx = match.range.last + 1
    }
    if (lastIdx < text.length) {
        val remaining = text.substring(lastIdx).trim()
        if (remaining.isNotEmpty()) {
            result.add(remaining)
        }
    }
    return result
}
