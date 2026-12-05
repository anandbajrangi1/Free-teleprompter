package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ScriptAction
import com.example.ai.ScriptTone
import com.example.ai.ScriptType
import com.example.data.model.ScriptEntity
import com.example.ui.components.AiAssistantBottomSheet
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.MainViewModel

sealed class AppScreen {
    object Home : AppScreen()
    object Scripts : AppScreen()
    object Record : AppScreen()
    object Videos : AppScreen()
    object Settings : AppScreen()
    object Editor : AppScreen()
    object Teleprompter : AppScreen()
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                PrompterProApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun PrompterProApp(viewModel: MainViewModel) {
    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
    var previousScreen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }

    val allScripts by viewModel.allScripts.collectAsStateWithLifecycle()
    val allRecordings by viewModel.allRecordings.collectAsStateWithLifecycle()
    val currentScript by viewModel.currentScript.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()

    val isAiLoading by viewModel.isAiLoading.collectAsStateWithLifecycle()
    val aiResult by viewModel.aiResult.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()

    var showAiBottomSheet by remember { mutableStateOf(false) }
    var aiInitialPrompt by remember { mutableStateOf("") }

    fun navigateTo(screen: AppScreen) {
        if (screen != currentScreen) {
            previousScreen = currentScreen
            currentScreen = screen
        }
    }

    val isFullScreen = currentScreen is AppScreen.Teleprompter ||
            currentScreen is AppScreen.Record ||
            currentScreen is AppScreen.Editor

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
        contentWindowInsets = WindowInsets.systemBars,
        bottomBar = {
            if (!isFullScreen) {
                NavigationBar(
                    containerColor = SurfaceDark,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Home,
                        onClick = { navigateTo(AppScreen.Home) },
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = "Home") },
                        label = { Text("Home", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_home"),
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrompterPrimary,
                            selectedTextColor = PrompterPrimary,
                            unselectedIconColor = TextSecondaryDark,
                            unselectedTextColor = TextSecondaryDark,
                            indicatorColor = PrompterPrimary.copy(alpha = 0.15f)
                        )
                    )

                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Scripts,
                        onClick = { navigateTo(AppScreen.Scripts) },
                        icon = { Icon(Icons.Default.Description, contentDescription = "Scripts") },
                        label = { Text("Scripts", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_scripts"),
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrompterPrimary,
                            selectedTextColor = PrompterPrimary,
                            unselectedIconColor = TextSecondaryDark,
                            unselectedTextColor = TextSecondaryDark,
                            indicatorColor = PrompterPrimary.copy(alpha = 0.15f)
                        )
                    )

                    // Prominent Studio Center Button
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Record,
                        onClick = {
                            val active = currentScript ?: allScripts.firstOrNull()
                            if (active != null) {
                                viewModel.selectScript(active)
                            }
                            navigateTo(AppScreen.Record)
                        },
                        icon = {
                            Surface(
                                shape = CircleShape,
                                color = PrompterPrimary,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Videocam,
                                        contentDescription = "Studio",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        },
                        label = { Text("Record", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrompterSecondary) },
                        modifier = Modifier.testTag("nav_record"),
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent
                        )
                    )

                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Videos,
                        onClick = { navigateTo(AppScreen.Videos) },
                        icon = { Icon(Icons.Default.VideoLibrary, contentDescription = "Takes") },
                        label = { Text("Videos", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_videos"),
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrompterPrimary,
                            selectedTextColor = PrompterPrimary,
                            unselectedIconColor = TextSecondaryDark,
                            unselectedTextColor = TextSecondaryDark,
                            indicatorColor = PrompterPrimary.copy(alpha = 0.15f)
                        )
                    )

                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Settings,
                        onClick = { navigateTo(AppScreen.Settings) },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_settings"),
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrompterPrimary,
                            selectedTextColor = PrompterPrimary,
                            unselectedIconColor = TextSecondaryDark,
                            unselectedTextColor = TextSecondaryDark,
                            indicatorColor = PrompterPrimary.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                is AppScreen.Home -> {
                    HomeScreen(
                        scripts = allScripts,
                        recordings = allRecordings,
                        onSelectScript = { script ->
                            viewModel.selectScript(script)
                            navigateTo(AppScreen.Editor)
                        },
                        onStartPrompter = { script ->
                            viewModel.selectScript(script)
                            navigateTo(AppScreen.Teleprompter)
                        },
                        onStartStudio = { script ->
                            viewModel.selectScript(script)
                            navigateTo(AppScreen.Record)
                        },
                        onNewScript = {
                            viewModel.createNewScript()
                            navigateTo(AppScreen.Editor)
                        },
                        onOpenAiAssistant = {
                            aiInitialPrompt = ""
                            showAiBottomSheet = true
                        },
                        onToggleFavorite = { script ->
                            viewModel.toggleFavorite(script)
                        },
                        onPlayRecording = {
                            navigateTo(AppScreen.Videos)
                        }
                    )
                }

                is AppScreen.Scripts -> {
                    ScriptsScreen(
                        scripts = allScripts,
                        searchQuery = searchQuery,
                        selectedCategory = selectedCategory,
                        onSearchChange = { viewModel.setSearchQuery(it) },
                        onCategorySelect = { viewModel.selectCategory(it) },
                        onSelectScript = { script ->
                            viewModel.selectScript(script)
                            navigateTo(AppScreen.Editor)
                        },
                        onStartPrompter = { script ->
                            viewModel.selectScript(script)
                            navigateTo(AppScreen.Teleprompter)
                        },
                        onStartStudio = { script ->
                            viewModel.selectScript(script)
                            navigateTo(AppScreen.Record)
                        },
                        onToggleFavorite = { script ->
                            viewModel.toggleFavorite(script)
                        },
                        onDuplicateScript = { script ->
                            viewModel.duplicateScript(script)
                        },
                        onDeleteScript = { id ->
                            viewModel.deleteScript(id)
                        },
                        onNewScript = {
                            viewModel.createNewScript()
                            navigateTo(AppScreen.Editor)
                        }
                    )
                }

                is AppScreen.Editor -> {
                    EditorScreen(
                        script = currentScript,
                        onSave = { title, content, category ->
                            viewModel.saveCurrentScript(title, content, category)
                        },
                        onStartPrompter = {
                            navigateTo(AppScreen.Teleprompter)
                        },
                        onStartStudio = {
                            navigateTo(AppScreen.Record)
                        },
                        onOpenAiAssistant = { existingContent ->
                            aiInitialPrompt = existingContent
                            showAiBottomSheet = true
                        },
                        onBack = {
                            navigateTo(previousScreen)
                        }
                    )
                }

                is AppScreen.Teleprompter -> {
                    TeleprompterScreen(
                        script = currentScript ?: allScripts.firstOrNull(),
                        config = config,
                        voiceState = voiceState,
                        voiceTracker = viewModel.voiceTracker,
                        onUpdateWpm = { viewModel.preferences.updateWpm(it) },
                        onUpdateFontSize = { viewModel.preferences.updateFontSize(it) },
                        onToggleMirror = { viewModel.preferences.toggleMirror(it) },
                        onToggleGuideLine = { viewModel.preferences.toggleGuideLine(it) },
                        onToggleVoiceTracking = { viewModel.preferences.toggleVoiceTracking(it) },
                        onUpdateTextColor = { viewModel.preferences.updateTextColorIndex(it) },
                        onUpdateBgColor = { viewModel.preferences.updateBgColorIndex(it) },
                        onUpdateTextAlign = { viewModel.preferences.updateTextAlign(it) },
                        onBack = {
                            navigateTo(previousScreen)
                        }
                    )
                }

                is AppScreen.Record -> {
                    StudioScreen(
                        script = currentScript ?: allScripts.firstOrNull(),
                        config = config,
                        voiceState = voiceState,
                        voiceTracker = viewModel.voiceTracker,
                        onSaveRecording = { title, filePath, duration, res, size ->
                            viewModel.saveRecording(title, filePath, duration, res, size)
                        },
                        onBack = {
                            navigateTo(AppScreen.Home)
                        }
                    )
                }

                is AppScreen.Videos -> {
                    RecordingsScreen(
                        recordings = allRecordings,
                        onDeleteRecording = { viewModel.deleteRecording(it) },
                        onRenameRecording = { id, title -> viewModel.renameRecording(id, title) },
                        onStartStudio = {
                            val active = currentScript ?: allScripts.firstOrNull()
                            if (active != null) viewModel.selectScript(active)
                            navigateTo(AppScreen.Record)
                        }
                    )
                }

                is AppScreen.Settings -> {
                    SettingsScreen(
                        config = config,
                        onUpdateWpm = { viewModel.preferences.updateWpm(it) },
                        onUpdateFontSize = { viewModel.preferences.updateFontSize(it) },
                        onUpdateCountdown = { viewModel.preferences.updateCountdown(it) },
                        onToggleMirror = { viewModel.preferences.toggleMirror(it) },
                        onToggleGuideLine = { viewModel.preferences.toggleGuideLine(it) },
                        onToggleVoiceTracking = { viewModel.preferences.toggleVoiceTracking(it) },
                        onTogglePro = { viewModel.preferences.toggleProStatus(it) }
                    )
                }
            }
        }

        // Gemini AI Script Assistant Modal
        if (showAiBottomSheet) {
            AiAssistantBottomSheet(
                initialPrompt = aiInitialPrompt,
                isLoading = isAiLoading,
                resultText = aiResult,
                errorMessage = aiError,
                onDismiss = {
                    showAiBottomSheet = false
                    viewModel.clearAiResult()
                },
                onGenerate = { action, input, type, tone, duration ->
                    viewModel.generateAiScript(action, input, type, tone, duration)
                },
                onApply = {
                    viewModel.applyAiResultToScript()
                    showAiBottomSheet = false
                }
            )
        }
    }
}
