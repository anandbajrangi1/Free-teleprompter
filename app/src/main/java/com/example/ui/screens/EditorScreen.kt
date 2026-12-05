package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ScriptEntity
import com.example.data.repository.ScriptRepository
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    script: ScriptEntity?,
    onSave: (String, String, String) -> Unit,
    onStartPrompter: () -> Unit,
    onStartStudio: () -> Unit,
    onOpenAiAssistant: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var title by remember(script) { mutableStateOf(script?.title ?: "New Script") }
    var content by remember(script) { mutableStateOf(script?.content ?: "") }
    var category by remember(script) { mutableStateOf(script?.category ?: "General") }

    // Undo / Redo history
    val history = remember { mutableStateListOf<String>() }
    var historyIndex by remember { mutableIntStateOf(-1) }

    fun pushHistory(newContent: String) {
        if (historyIndex >= 0 && historyIndex < history.size && history[historyIndex] == newContent) return
        while (history.size > historyIndex + 1) {
            history.removeAt(history.size - 1)
        }
        history.add(newContent)
        historyIndex = history.size - 1
    }

    // Initialize history
    LaunchedEffect(script) {
        if (history.isEmpty()) {
            history.add(content)
            historyIndex = 0
        }
    }

    // Search and Replace State
    var showSearchReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val fileContent = inputStream?.bufferedReader()?.use { reader -> reader.readText() }
                if (!fileContent.isNullOrBlank()) {
                    val newContent = if (content.isBlank()) fileContent else "$content\n\n$fileContent"
                    content = newContent
                    pushHistory(newContent)
                }
            } catch (_: Exception) {}
        }
    }

    val wordCount = remember(content) { ScriptRepository.calculateWordCount(content) }
    val charCount = remember(content) { content.length }
    val estimatedDurationSeconds = remember(wordCount) { (wordCount * 60) / 130 }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (script == null || script.id == 0L) "New Script" else "Edit Script",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryDark
                        )
                        Text(
                            text = "$wordCount words • ~$estimatedDurationSeconds sec speaking time",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondaryDark
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimaryDark)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (historyIndex > 0) {
                                historyIndex--
                                content = history[historyIndex]
                            }
                        },
                        enabled = historyIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (historyIndex > 0) TextPrimaryDark else TextTertiaryDark
                        )
                    }

                    IconButton(
                        onClick = {
                            if (historyIndex < history.size - 1) {
                                historyIndex++
                                content = history[historyIndex]
                            }
                        },
                        enabled = historyIndex < history.size - 1
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (historyIndex < history.size - 1) TextPrimaryDark else TextTertiaryDark
                        )
                    }

                    Button(
                        onClick = {
                            onSave(title, content, category)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("editor_save_button")
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        },
        bottomBar = {
            Surface(
                color = SurfaceDark,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSave(title, content, category)
                            onStartPrompter()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("editor_prompter_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Teleprompter", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            onSave(title, content, category)
                            onStartStudio()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("editor_record_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrompterPrimary)
                    ) {
                        Icon(imageVector = Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Record Video", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Title and Category Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Script Title") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_title_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceDark,
                        unfocusedContainerColor = SurfaceDark,
                        focusedBorderColor = PrompterPrimary,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = TextPrimaryDark,
                        unfocusedTextColor = TextPrimaryDark
                    )
                )

                // Category Selector
                var categoryExpanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        onClick = { categoryExpanded = true },
                        modifier = Modifier.height(56.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(category, maxLines = 1, fontSize = 12.sp, color = PrompterSecondary)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = PrompterSecondary)
                    }

                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        listOf("General", "YouTube", "Pitch", "Speech", "Tutorial", "Reels").forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Toolbar Chips (Pauses, Headers, AI Assistant, Search & Replace)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // AI Assistant Chip
                ElevatedAssistChip(
                    onClick = { onOpenAiAssistant(content) },
                    label = { Text("Gemini AI", fontWeight = FontWeight.Bold, color = PrompterSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = PrompterSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("editor_ai_chip")
                )

                // Insert Pause 1s
                AssistChip(
                    onClick = {
                        val newText = if (content.isEmpty()) "[PAUSE 1s]" else "$content\n\n[PAUSE 1s]\n\n"
                        content = newText
                        pushHistory(newText)
                    },
                    label = { Text("+ [PAUSE 1s]", fontSize = 11.sp) }
                )

                // Insert Pause 2s
                AssistChip(
                    onClick = {
                        val newText = if (content.isEmpty()) "[PAUSE 2s]" else "$content\n\n[PAUSE 2s]\n\n"
                        content = newText
                        pushHistory(newText)
                    },
                    label = { Text("+ [PAUSE 2s]", fontSize = 11.sp) }
                )

                // Insert Section Heading
                AssistChip(
                    onClick = {
                        val newText = if (content.isEmpty()) "## Key Topic\n" else "$content\n\n## Key Topic\n"
                        content = newText
                        pushHistory(newText)
                    },
                    label = { Text("+ ## Section", fontSize = 11.sp) }
                )

                // Search & Replace Toggle
                AssistChip(
                    onClick = { showSearchReplace = !showSearchReplace },
                    label = { Text(if (showSearchReplace) "Hide Search" else "Find & Replace", fontSize = 11.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.FindReplace, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                )

                // Paste from clipboard
                AssistChip(
                    onClick = {
                        val text = clipboardManager.getText()?.text
                        if (!text.isNullOrBlank()) {
                            val newText = if (content.isBlank()) text else "$content\n\n$text"
                            content = newText
                            pushHistory(newText)
                        }
                    },
                    label = { Text("Paste Clipboard", fontSize = 11.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                )

                // Import TXT File
                AssistChip(
                    onClick = { filePickerLauncher.launch("text/*") },
                    label = { Text("Import .TXT File", fontSize = 11.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                )
            }

            // Search & Replace Drawer
            if (showSearchReplace) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = SurfaceDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = findQuery,
                                onValueChange = { findQuery = it },
                                placeholder = { Text("Find word...") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp)
                            )
                            OutlinedTextField(
                                value = replaceQuery,
                                onValueChange = { replaceQuery = it },
                                placeholder = { Text("Replace with...") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    if (findQuery.isNotBlank()) {
                                        val replaced = content.replace(findQuery, replaceQuery)
                                        content = replaced
                                        pushHistory(replaced)
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrompterSecondary)
                            ) {
                                Text("Replace All", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Script Content Area
            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    pushHistory(it)
                },
                placeholder = {
                    Text(
                        "Write or paste your script here...\n\n" +
                                "Tips for teleprompter success:\n" +
                                "• Use [PAUSE 1s] or [PAUSE 2s] where you need to breathe or pause\n" +
                                "• Add ## headings to divide your speech into digestible sections\n" +
                                "• Speak to one person directly through the camera lens",
                        color = TextTertiaryDark
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 380.dp)
                    .testTag("editor_content_input"),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark,
                    focusedBorderColor = PrompterPrimary,
                    unfocusedBorderColor = BorderDark,
                    focusedTextColor = TextPrimaryDark,
                    unfocusedTextColor = TextPrimaryDark
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Live Word & Duration Analytics Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "$wordCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimaryDark)
                        Text(text = "Words", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "$charCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimaryDark)
                        Text(text = "Characters", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "${estimatedDurationSeconds}s", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrompterSecondary)
                        Text(text = "Duration @ 130 WPM", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
