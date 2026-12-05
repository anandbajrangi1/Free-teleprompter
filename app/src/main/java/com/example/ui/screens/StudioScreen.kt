package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.PrompterConfig
import com.example.data.model.ScriptEntity
import com.example.ui.theme.*
import com.example.voice.VoiceTrackerManager
import com.example.voice.VoiceTrackingState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.TimeUnit

@SuppressLint("MissingPermission")
@Composable
fun StudioScreen(
    script: ScriptEntity?,
    config: PrompterConfig,
    voiceState: VoiceTrackingState,
    voiceTracker: VoiceTrackerManager,
    onSaveRecording: (title: String, filePath: String, duration: Long, resolution: String, fileSize: Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasCameraPermission = perms[Manifest.permission.CAMERA] ?: false
        hasAudioPermission = perms[Manifest.permission.RECORD_AUDIO] ?: false
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    // Camera Selector State (Default front camera for teleprompter)
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_FRONT) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    // Recording and Prompter states
    var isRecording by remember { mutableStateOf(false) }
    var isRecordingPaused by remember { mutableStateOf(false) }
    var recordingDurationSeconds by remember { mutableLongStateOf(0L) }
    var lastRecordedFilePath by remember { mutableStateOf<String?>(null) }
    var showSavedDialog by remember { mutableStateOf(false) }

    // Prompter playback state
    var isPrompterScrolling by remember { mutableStateOf(false) }
    var overlayHeightFraction by remember { mutableFloatStateOf(config.overlayHeightFraction) }
    var overlayOpacity by remember { mutableFloatStateOf(config.overlayOpacity) }
    var speedWpm by remember { mutableIntStateOf(config.wpm) }
    var prompterFontSize by remember { mutableIntStateOf(config.fontSizeSp) }

    val rawContent = script?.content ?: "Start talking..."

    BackHandler {
        try {
            activeRecording?.stop()
        } catch (_: Exception) {}
        voiceTracker.stopListening()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeRecording?.stop()
            } catch (_: Exception) {}
            voiceTracker.stopListening()
        }
    }

    // Recording duration timer loop
    LaunchedEffect(isRecording, isRecordingPaused) {
        if (isRecording && !isRecordingPaused) {
            while (isActive && isRecording && !isRecordingPaused) {
                delay(1000)
                recordingDurationSeconds++
            }
        }
    }

    // Teleprompter Auto-scroll loop
    LaunchedEffect(isPrompterScrolling, speedWpm, prompterFontSize) {
        if (isPrompterScrolling) {
            val pixelsPerSecond = (speedWpm.toFloat() / 60f) * (prompterFontSize.toFloat() * 1.5f)
            val stepDelayMs = 16L
            val stepPixels = (pixelsPerSecond * (stepDelayMs / 1000f)).coerceAtLeast(0.5f)

            var accumulated = 0f
            while (isActive && isPrompterScrolling) {
                delay(stepDelayMs)
                accumulated += stepPixels
                if (accumulated >= 1f) {
                    val intScroll = accumulated.toInt()
                    accumulated -= intScroll
                    val next = scrollState.value + intScroll
                    if (next >= scrollState.maxValue && scrollState.maxValue > 0) {
                        scrollState.scrollTo(scrollState.maxValue)
                        isPrompterScrolling = false
                        break
                    } else {
                        scrollState.scrollTo(next)
                    }
                }
            }
        }
    }

    // Helper functions for start/stop recording
    fun startVideoRecording() {
        val capture = videoCapture ?: return
        val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val file = File(moviesDir, "TAKE_${System.currentTimeMillis()}.mp4")
        val outputOptions = FileOutputOptions.Builder(file).build()

        val pendingRecording = capture.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission) {
            try {
                pendingRecording.withAudioEnabled()
            } catch (_: Exception) {}
        }

        recordingDurationSeconds = 0
        activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    isRecording = true
                    isRecordingPaused = false
                    isPrompterScrolling = true
                }
                is VideoRecordEvent.Pause -> {
                    isRecordingPaused = true
                }
                is VideoRecordEvent.Resume -> {
                    isRecordingPaused = false
                }
                is VideoRecordEvent.Finalize -> {
                    isRecording = false
                    isRecordingPaused = false
                    isPrompterScrolling = false
                    if (!event.hasError()) {
                        lastRecordedFilePath = file.absolutePath
                        val fileSize = if (file.exists()) file.length() else 0L
                        onSaveRecording(
                            script?.title ?: "Take ${System.currentTimeMillis() % 10000}",
                            file.absolutePath,
                            recordingDurationSeconds,
                            "1080p HD",
                            fileSize
                        )
                        showSavedDialog = true
                    }
                }
            }
        }
    }

    fun stopVideoRecording() {
        try {
            activeRecording?.stop()
        } catch (_: Exception) {}
        activeRecording = null
        isRecording = false
        isPrompterScrolling = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Camera Preview Layer (Full Screen)
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }

                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()

                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val recorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                            .build()

                        val newVideoCapture = VideoCapture.withOutput(recorder)
                        videoCapture = newVideoCapture

                        val cameraSelector = CameraSelector.Builder()
                            .requireLensFacing(lensFacing)
                            .build()

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                newVideoCapture
                            )
                        } catch (_: Exception) {}
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                },
                modifier = Modifier.fillMaxSize(),
                update = { previewView ->
                    // Rebind camera if lensFacing changed
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val recorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                            .build()
                        val newVideoCapture = VideoCapture.withOutput(recorder)
                        videoCapture = newVideoCapture
                        val cameraSelector = CameraSelector.Builder()
                            .requireLensFacing(lensFacing)
                            .build()

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                newVideoCapture
                            )
                        } catch (_: Exception) {}
                    }, ContextCompat.getMainExecutor(context))
                }
            )
        } else {
            // Permission request placeholder
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BackgroundDark),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VideocamOff,
                        contentDescription = null,
                        tint = PrompterSecondary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Camera Permission Required",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Prompter Pro records video with teleprompter overlay right next to the camera lens.",
                        textAlign = TextAlign.Center,
                        color = TextSecondaryDark
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
                    ) {
                        Text("Grant Permission")
                    }
                }
            }
        }

        // Teleprompter Overlay (Positioned at TOP to ensure natural eye contact with camera lens!)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val totalHeight = maxHeight
            val overlayHeight = totalHeight * overlayHeightFraction

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(overlayHeight)
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = overlayOpacity))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isPrompterScrolling = !isPrompterScrolling
                    }
            ) {
                // Scrolling Content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(20.dp))
                    FormattedPrompterText(
                        rawText = rawContent,
                        fontSizeSp = prompterFontSize,
                        textColor = Color.White,
                        textAlign = TextAlign.Center,
                        lineSpacingMultiplier = 1.35f
                    )
                    Spacer(modifier = Modifier.height(180.dp))
                }

                // Eye contact guide line in overlay
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                    thickness = 1.5.dp,
                    color = PrompterPrimary.copy(alpha = 0.5f)
                )

                // Drag handle to adjust overlay height
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .align(Alignment.BottomCenter)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                val deltaFraction = dragAmount / totalHeight.toPx()
                                overlayHeightFraction = (overlayHeightFraction + deltaFraction).coerceIn(0.25f, 0.70f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.6f))
                    )
                }
            }
        }

        // Top Studio Header Bar (Camera flip, resolution badge, close button)
        Surface(
            color = Color.Black.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Exit Studio", tint = Color.White)
                }

                // Recording Timer Badge
                if (isRecording) {
                    Surface(
                        color = PrompterError.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val minutes = recordingDurationSeconds / 60
                            val seconds = recordingDurationSeconds % 60
                            Text(
                                text = String.format("REC %02d:%02d", minutes, seconds),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "1080p HD",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Switch front/back camera
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                CameraSelector.LENS_FACING_BACK
                            } else {
                                CameraSelector.LENS_FACING_FRONT
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.FlipCameraAndroid, contentDescription = "Switch Camera", tint = Color.White)
                    }
                }
            }
        }

        // Bottom Studio Control Deck
        Surface(
            color = Color.Black.copy(alpha = 0.85f),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Prompter speed & scroll sync controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Prompter Speed: $speedWpm WPM",
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { speedWpm = (speedWpm - 5).coerceAtLeast(60) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Slower", tint = Color.White)
                        }
                        IconButton(
                            onClick = { speedWpm = (speedWpm + 5).coerceAtMost(300) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Faster", tint = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Studio Actions Bar (Restart, Record/Stop, Prompter Toggle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Rewind / Restart Script
                    IconButton(
                        onClick = {
                            coroutineScope.launch { scrollState.scrollTo(0) }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    // Main Recording Button (Big red record button with pulse animation)
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) PrompterError.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.2f))
                            .clickable {
                                if (isRecording) {
                                    stopVideoRecording()
                                } else {
                                    startVideoRecording()
                                }
                            }
                            .testTag("studio_record_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = if (isRecording) RoundedCornerShape(8.dp) else CircleShape,
                            color = PrompterError,
                            modifier = Modifier.size(if (isRecording) 32.dp else 56.dp)
                        ) {}
                    }

                    // Prompter Play / Pause toggle
                    IconButton(
                        onClick = {
                            isPrompterScrolling = !isPrompterScrolling
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isPrompterScrolling) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                            contentDescription = "Toggle Prompter",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        }

        // Post-Recording Success Modal
        if (showSavedDialog) {
            AlertDialog(
                onDismissRequest = { showSavedDialog = false },
                containerColor = SurfaceDark,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PrompterSuccess)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Video Take Saved!", color = TextPrimaryDark, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Text(
                        "Your recording was successfully captured and saved to your recording library. Duration: ${recordingDurationSeconds}s.",
                        color = TextSecondaryDark
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { showSavedDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
                    ) {
                        Text("Continue")
                    }
                }
            )
        }
    }
}
