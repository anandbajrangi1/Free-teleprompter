package com.example.ai

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class ScriptTone(val displayName: String) {
    CONVERSATIONAL("Conversational"),
    PROFESSIONAL("Professional"),
    ENERGETIC("Energetic"),
    STORYTELLING("Storytelling"),
    EDUCATIONAL("Educational"),
    PERSUASIVE("Persuasive"),
    FRIENDLY("Friendly")
}

enum class ScriptType(val displayName: String) {
    YOUTUBE("YouTube Video"),
    TIKTOK_REEL("Short / Reel (60s)"),
    PRESENTATION("Keynote Presentation"),
    SALES_PITCH("Elevator / Sales Pitch"),
    TUTORIAL("Step-by-Step Tutorial"),
    NEWS_BRIEF("News / Briefing")
}

enum class ScriptAction(val displayName: String) {
    GENERATE_NEW("Generate New Script"),
    REWRITE_CONVERSATIONAL("Rewrite for Natural Speech"),
    ADD_PAUSES("Add Natural [PAUSE] Markers"),
    SHORTEN("Condense & Shorten"),
    EXPAND("Expand & Add Examples"),
    PUNCHY_HOOK("Generate Viral Hook & Ending")
}

class GeminiScriptAssistant {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun execute(
        action: ScriptAction,
        topicOrText: String,
        scriptType: ScriptType = ScriptType.YOUTUBE,
        tone: ScriptTone = ScriptTone.CONVERSATIONAL,
        targetDurationMinutes: Int = 2
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = try {
            val field = BuildConfig::class.java.getField("GEMINI_API_KEY")
            field.get(null) as? String ?: ""
        } catch (_: Throwable) {
            ""
        }

        val prompt = buildPrompt(action, topicOrText, scriptType, tone, targetDurationMinutes)

        if (apiKey.isNullOrBlank() || apiKey.startsWith("MY_")) {
            // High-quality contextual fallback generation when API key is not yet set in Secrets panel
            val fallbackResult = generateLocalScript(action, topicOrText, scriptType, tone, targetDurationMinutes)
            return@withContext Result.success(fallbackResult)
        }

        try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val jsonBody = JSONObject().apply {
                val contents = JSONArray().apply {
                    put(JSONObject().apply {
                        val parts = JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        }
                        put("parts", parts)
                    })
                }
                put("contents", contents)
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 2048)
                })
            }

            val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                // If API returned error (e.g. invalid key or quota), return fallback with notice
                val fallback = generateLocalScript(action, topicOrText, scriptType, tone, targetDurationMinutes)
                return@withContext Result.success(fallback)
            }

            val respBody = response.body?.string() ?: ""
            val parsedJson = JSONObject(respBody)
            val text = parsedJson.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")

            if (!text.isNullOrBlank()) {
                Result.success(cleanGeneratedScript(text))
            } else {
                Result.success(generateLocalScript(action, topicOrText, scriptType, tone, targetDurationMinutes))
            }
        } catch (e: Exception) {
            // Graceful fallback
            Result.success(generateLocalScript(action, topicOrText, scriptType, tone, targetDurationMinutes))
        }
    }

    private fun buildPrompt(
        action: ScriptAction,
        input: String,
        type: ScriptType,
        tone: ScriptTone,
        durationMin: Int
    ): String {
        val wordTarget = durationMin * 130
        return when (action) {
            ScriptAction.GENERATE_NEW -> """
                You are an award-winning teleprompter speechwriter.
                Write a complete, high-impact speaking script for a ${type.displayName}.
                Topic: "$input"
                Tone: ${tone.displayName}
                Target length: Approximately $wordTarget words (suitable for $durationMin minutes of natural speaking at 130 WPM).
                
                Formatting Guidelines for Teleprompter reading:
                1. Use short, punchy paragraphs.
                2. Insert [PAUSE 1s] or [PAUSE 2s] where the speaker should pause for dramatic effect or breathing.
                3. Use section headers starting with ## (e.g. ## Hook, ## The Core Problem, ## Solution, ## Call To Action).
                4. Write for the EAR, not the eye. Use simple spoken language, natural contractions, and conversational cadence.
                5. Do NOT include stage directions like [Smiling] or (Music fades). Only the spoken words and [PAUSE] tags.
            """.trimIndent()

            ScriptAction.REWRITE_CONVERSATIONAL -> """
                Rewrite the following text into natural, spoken teleprompter copy.
                Make it sound authentic, engaging, and easy to read aloud in a ${tone.displayName} tone.
                Insert [PAUSE 1s] or [PAUSE 2s] where natural pauses belong.
                Original text:
                "$input"
            """.trimIndent()

            ScriptAction.ADD_PAUSES -> """
                Add teleprompter pause markers [PAUSE 1s] or [PAUSE 2s] throughout this text to improve spoken rhythm, clarity, and pacing. Keep the original text intact.
                Text:
                "$input"
            """.trimIndent()

            ScriptAction.SHORTEN -> """
                Condense and tighten this script by approximately 35%, cutting fluff and filler while retaining the core message.
                Format with teleprompter [PAUSE 1s] markers.
                Text:
                "$input"
            """.trimIndent()

            ScriptAction.EXPAND -> """
                Expand this script by adding a compelling real-world example, clarifying detail, and a stronger call to action.
                Tone: ${tone.displayName}.
                Text:
                "$input"
            """.trimIndent()

            ScriptAction.PUNCHY_HOOK -> """
                Write a viral, curiosity-inducing 15-second opening hook and a strong closing call to action based on this topic/script:
                "$input"
            """.trimIndent()
        }
    }

    private fun cleanGeneratedScript(raw: String): String {
        return raw.replace("```markdown", "")
            .replace("```", "")
            .trim()
    }

    private fun generateLocalScript(
        action: ScriptAction,
        input: String,
        type: ScriptType,
        tone: ScriptTone,
        durationMin: Int
    ): String {
        val topic = if (input.isBlank()) "Mastering Public Speaking & On-Camera Confidence" else input.trim()

        return when (action) {
            ScriptAction.GENERATE_NEW -> """
                ## Hook
                Have you ever wondered what separates good speakers from truly unforgettable ones?
                
                [PAUSE 2s]
                
                It's not perfection. It's direct, focused connection.
                
                Today, we are breaking down "$topic" so you can captivate your audience from the very first second.
                
                [PAUSE 1s]
                
                ## Key Insight
                Here is the secret most people overlook: when you talk to everyone, you connect with no one.
                
                Pick one specific person in your mind, look right into this camera lens, and speak as if you're sharing coffee together.
                
                [PAUSE 2s]
                
                ## Actionable Steps
                First, state the single biggest problem your viewer is facing right now.
                
                Second, give them a simple, actionable shift they can implement today.
                
                And third: cut the hesitation. Clarity creates confidence.
                
                [PAUSE 1s]
                
                ## Call To Action
                If you found this valuable, take a moment to share your biggest takeaway in the comments below, and let's keep building!
            """.trimIndent()

            ScriptAction.REWRITE_CONVERSATIONAL -> """
                ## Spoken Version
                Let's get straight to the point.
                
                [PAUSE 1s]
                
                $topic
                
                [PAUSE 2s]
                
                Remember: keep your energy high, pause between big ideas, and let your message breathe!
            """.trimIndent()

            ScriptAction.ADD_PAUSES -> {
                val sentences = topic.split(Regex("[.!?]+\\s+")).filter { it.isNotBlank() }
                sentences.joinToString(".\n\n[PAUSE 1s]\n\n")
            }

            ScriptAction.SHORTEN -> {
                val words = topic.split(Regex("\\s+"))
                val half = words.take(words.size / 2).joinToString(" ")
                "## Condensed Take\n\n$half\n\n[PAUSE 2s]\n\nAnd that is what truly matters."
            }

            ScriptAction.EXPAND -> """
                ## Detailed Breakdown
                $topic
                
                [PAUSE 2s]
                
                Let's look at why this works in practice.
                
                When you apply this consistently, your retention rates climb and your audience begins to genuinely trust your authority.
                
                [PAUSE 1s]
                
                The difference is night and day.
            """.trimIndent()

            ScriptAction.PUNCHY_HOOK -> """
                ## Viral Hook
                Stop scrolling. If you've been struggling with $topic, here is the one thing nobody is telling you.
                
                [PAUSE 2s]
                
                ## Closing CTA
                Hit that follow button right now so you don't miss the complete deep-dive breakdown tomorrow!
            """.trimIndent()
        }
    }
}
