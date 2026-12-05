package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scriptId: Long? = null,
    val title: String,
    val filePath: String,
    val durationSeconds: Long = 0,
    val resolution: String = "1080p",
    val fileSizeBytes: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)
