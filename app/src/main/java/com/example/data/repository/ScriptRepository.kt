package com.example.data.repository

import com.example.data.dao.RecordingDao
import com.example.data.dao.ScriptDao
import com.example.data.model.RecordingEntity
import com.example.data.model.ScriptEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

class ScriptRepository(
    private val scriptDao: ScriptDao,
    private val recordingDao: RecordingDao
) {
    val allScripts: Flow<List<ScriptEntity>> = scriptDao.getAllScripts()
    val favoriteScripts: Flow<List<ScriptEntity>> = scriptDao.getFavoriteScripts()
    val allRecordings: Flow<List<RecordingEntity>> = recordingDao.getAllRecordings()

    fun getScriptsByCategory(category: String): Flow<List<ScriptEntity>> =
        scriptDao.getScriptsByCategory(category)

    fun searchScripts(query: String): Flow<List<ScriptEntity>> =
        scriptDao.searchScripts(query)

    suspend fun getScriptById(id: Long): ScriptEntity? =
        scriptDao.getScriptById(id)

    suspend fun saveScript(script: ScriptEntity): Long {
        val wordCount = calculateWordCount(script.content)
        val wpm = if (script.customWpm > 0) script.customWpm else 130
        val duration = (wordCount * 60) / wpm
        val updated = script.copy(
            wordCount = wordCount,
            estimatedDurationSeconds = duration,
            updatedAt = System.currentTimeMillis()
        )
        return if (updated.id == 0L) {
            scriptDao.insertScript(updated)
        } else {
            scriptDao.updateScript(updated)
            updated.id
        }
    }

    suspend fun duplicateScript(script: ScriptEntity): Long {
        val copy = script.copy(
            id = 0,
            title = "${script.title} (Copy)",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        return scriptDao.insertScript(copy)
    }

    suspend fun deleteScript(id: Long) = scriptDao.deleteScriptById(id)

    suspend fun toggleFavorite(id: Long, isFavorite: Boolean) =
        scriptDao.toggleFavorite(id, isFavorite)

    suspend fun updateScrollPosition(id: Long, position: Int) =
        scriptDao.updateScrollPosition(id, position)

    // Recordings
    suspend fun saveRecording(recording: RecordingEntity): Long =
        recordingDao.insertRecording(recording)

    suspend fun deleteRecording(recording: RecordingEntity) {
        try {
            val file = File(recording.filePath)
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {}
        recordingDao.deleteRecording(recording)
    }

    suspend fun renameRecording(id: Long, newTitle: String) =
        recordingDao.renameRecording(id, newTitle)

    companion object {
        fun calculateWordCount(text: String): Int {
            if (text.isBlank()) return 0
            val cleaned = text.replace(Regex("\\[PAUSE[^\\]]*\\]"), "")
                .replace(Regex("##+"), "")
            return cleaned.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
        }
    }
}
