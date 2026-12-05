package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.RecordingDao
import com.example.data.dao.ScriptDao
import com.example.data.model.RecordingEntity
import com.example.data.model.ScriptEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [ScriptEntity::class, RecordingEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
    abstract fun recordingDao(): RecordingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "prompter_database"
                )
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateInitialData(database.scriptDao())
                    }
                }
            }

            private suspend fun populateInitialData(scriptDao: ScriptDao) {
                val sample1 = ScriptEntity(
                    title = "Welcome to Prompter Pro (Quick Start)",
                    category = "Tutorial",
                    content = """
                        Welcome to Prompter Pro, your studio-grade teleprompter!
                        
                        [PAUSE 2s]
                        
                        Notice how easy it is to speak directly into the camera while reading your lines naturally.
                        
                        With eye-line placement right under the lens, your audience will feel you are speaking straight to them.
                        
                        [PAUSE 1s]
                        
                        ## Voice Tracking Mode
                        You can enable Voice Tracking in the top bar. The prompter will listen to your words and advance only when you speak!
                        
                        If you pause or cough, it pauses. When you resume, it continues smoothly.
                        
                        [PAUSE 2s]
                        
                        ## Easy Controls
                        Tap anywhere on the screen to pause or resume playback.
                        
                        Use the speed slider to adjust words-per-minute, or switch to mirror mode if you are using physical beam-splitter glass.
                        
                        Now hit Record, look at the lens, and let's create something brilliant!
                    """.trimIndent(),
                    wordCount = 135,
                    estimatedDurationSeconds = 62,
                    isFavorite = true,
                    customWpm = 130,
                    customFontSize = 28
                )

                val sample2 = ScriptEntity(
                    title = "High-Impact YouTube Video Hook",
                    category = "YouTube",
                    content = """
                        What if I told you that 90% of creators fail not because of their lighting or camera, but because of poor eye contact?
                        
                        [PAUSE 2s]
                        
                        In this video, I'm revealing the exact 3-step storytelling framework top speakers use to retain 80% more viewers.
                        
                        Step one: The Instant Hook. Never say 'Hey guys welcome back.' Jump directly into the payoff.
                        
                        [PAUSE 1s]
                        
                        Step two: The Open Loop. Give them a question they can't sleep without answering.
                        
                        And step three: Fast Delivery with zero filler words.
                        
                        Make sure to subscribe, and let's dive into step number one right now!
                    """.trimIndent(),
                    wordCount = 100,
                    estimatedDurationSeconds = 46,
                    isFavorite = true,
                    customWpm = 135,
                    customFontSize = 30
                )

                val sample3 = ScriptEntity(
                    title = "30-Second Executive Pitch",
                    category = "Pitch",
                    content = """
                        Every week, sales leaders spend twelve hours preparing slides and rehearsing client presentations.
                        
                        [PAUSE 1s]
                        
                        Our AI-powered platform automates script drafting, timing, and rehearsal delivery in under 5 minutes.
                        
                        In our beta trials, closing rates increased by 34%, and preparation time dropped by half.
                        
                        [PAUSE 2s]
                        
                        We are raising our seed round to scale engineering and enterprise sales. Let's schedule a 15-minute demo this Thursday.
                    """.trimIndent(),
                    wordCount = 68,
                    estimatedDurationSeconds = 31,
                    isFavorite = false,
                    customWpm = 130,
                    customFontSize = 28
                )

                scriptDao.insertScript(sample1)
                scriptDao.insertScript(sample2)
                scriptDao.insertScript(sample3)
            }
        }
    }
}
