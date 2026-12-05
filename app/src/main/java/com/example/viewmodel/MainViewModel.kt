package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiScriptAssistant
import com.example.ai.ScriptAction
import com.example.ai.ScriptTone
import com.example.ai.ScriptType
import com.example.data.AppDatabase
import com.example.data.PrompterConfig
import com.example.data.PrompterPreferences
import com.example.data.model.RecordingEntity
import com.example.data.model.ScriptEntity
import com.example.data.repository.ScriptRepository
import com.example.voice.VoiceTrackerManager
import com.example.voice.VoiceTrackingState
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = ScriptRepository(database.scriptDao(), database.recordingDao())
    val preferences = PrompterPreferences(application)
    val voiceTracker = VoiceTrackerManager(application)
    private val aiAssistant = GeminiScriptAssistant()

    // Preferences state
    val config: StateFlow<PrompterConfig> = preferences.config

    // Scripts flow
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    val allScripts: StateFlow<List<ScriptEntity>> = combine(
        repository.allScripts,
        _searchQuery,
        _selectedCategory
    ) { scripts, query, category ->
        scripts.filter { script ->
            val matchesQuery = query.isBlank() ||
                    script.title.contains(query, ignoreCase = true) ||
                    script.content.contains(query, ignoreCase = true)
            val matchesCategory = category == "All" || script.category.equals(category, ignoreCase = true)
            matchesQuery && matchesCategory
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteScripts: StateFlow<List<ScriptEntity>> = repository.favoriteScripts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecordings: StateFlow<List<RecordingEntity>> = repository.allRecordings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Script being edited or read
    private val _currentScript = MutableStateFlow<ScriptEntity?>(null)
    val currentScript: StateFlow<ScriptEntity?> = _currentScript.asStateFlow()

    // AI Generation State
    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _aiResult = MutableStateFlow<String?>(null)
    val aiResult: StateFlow<String?> = _aiResult.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    // Voice tracking state
    val voiceState: StateFlow<VoiceTrackingState> = voiceTracker.state

    init {
        // Preload first script if exists
        viewModelScope.launch {
            repository.allScripts.firstOrNull()?.firstOrNull()?.let {
                if (_currentScript.value == null) {
                    _currentScript.value = it
                    voiceTracker.setScript(it.content)
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun selectScript(script: ScriptEntity) {
        _currentScript.value = script
        voiceTracker.setScript(script.content)
    }

    fun createNewScript(title: String = "Untitled Script", content: String = "", category: String = "General"): ScriptEntity {
        val newScript = ScriptEntity(
            title = title,
            content = content,
            category = category,
            customWpm = config.value.wpm,
            customFontSize = config.value.fontSizeSp
        )
        _currentScript.value = newScript
        voiceTracker.setScript(content)
        return newScript
    }

    fun saveCurrentScript(title: String, content: String, category: String = "General", onSaved: (Long) -> Unit = {}) {
        val current = _currentScript.value ?: ScriptEntity(title = title, content = content)
        val toSave = current.copy(
            title = title.ifBlank { "Untitled Script" },
            content = content,
            category = category,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val id = repository.saveScript(toSave)
            val updated = repository.getScriptById(id) ?: toSave.copy(id = id)
            _currentScript.value = updated
            voiceTracker.setScript(content)
            onSaved(id)
        }
    }

    fun duplicateScript(script: ScriptEntity) {
        viewModelScope.launch {
            repository.duplicateScript(script)
        }
    }

    fun deleteScript(id: Long) {
        viewModelScope.launch {
            repository.deleteScript(id)
            if (_currentScript.value?.id == id) {
                _currentScript.value = null
            }
        }
    }

    fun toggleFavorite(script: ScriptEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(script.id, !script.isFavorite)
            if (_currentScript.value?.id == script.id) {
                _currentScript.value = _currentScript.value?.copy(isFavorite = !script.isFavorite)
            }
        }
    }

    fun generateAiScript(
        action: ScriptAction,
        input: String,
        type: ScriptType = ScriptType.YOUTUBE,
        tone: ScriptTone = ScriptTone.CONVERSATIONAL,
        durationMin: Int = 2
    ) {
        viewModelScope.launch {
            _isAiLoading.value = true
            _aiError.value = null
            val result = aiAssistant.execute(action, input, type, tone, durationMin)
            _isAiLoading.value = false
            result.onSuccess {
                _aiResult.value = it
            }.onFailure {
                _aiError.value = it.message ?: "Failed to generate script"
            }
        }
    }

    fun clearAiResult() {
        _aiResult.value = null
        _aiError.value = null
    }

    fun applyAiResultToScript() {
        val result = _aiResult.value ?: return
        val current = _currentScript.value
        if (current != null) {
            val newContent = if (current.content.isBlank()) result else "${current.content}\n\n$result"
            saveCurrentScript(current.title, newContent, current.category)
        } else {
            createNewScript("AI Generated Script", result)
        }
        _aiResult.value = null
    }

    fun saveRecording(title: String, filePath: String, durationSeconds: Long, resolution: String, fileSizeBytes: Long) {
        viewModelScope.launch {
            val recording = RecordingEntity(
                scriptId = _currentScript.value?.id,
                title = title.ifBlank { "Take ${System.currentTimeMillis() % 10000}" },
                filePath = filePath,
                durationSeconds = durationSeconds,
                resolution = resolution,
                fileSizeBytes = fileSizeBytes
            )
            repository.saveRecording(recording)
        }
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            repository.deleteRecording(recording)
        }
    }

    fun renameRecording(id: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameRecording(id, newTitle)
        }
    }
}
