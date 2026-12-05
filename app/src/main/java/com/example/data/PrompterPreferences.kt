package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.example.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PrompterConfig(
    val wpm: Int = 130,
    val fontSizeSp: Int = 30,
    val countdownSeconds: Int = 3,
    val isMirrored: Boolean = false,
    val showGuideLine: Boolean = true,
    val textAlign: TextAlign = TextAlign.Center,
    val textColorIndex: Int = 0,
    val bgColorIndex: Int = 0,
    val lineSpacingMultiplier: Float = 1.35f,
    val overlayHeightFraction: Float = 0.42f,
    val overlayOpacity: Float = 0.85f,
    val isVoiceTrackingActive: Boolean = false,
    val isProUser: Boolean = false
) {
    val textColor: Color
        get() = when (textColorIndex) {
            1 -> PrompterColorYellow
            2 -> PrompterColorGreen
            3 -> PrompterColorCyan
            else -> PrompterColorWhite
        }

    val backgroundColor: Color
        get() = when (bgColorIndex) {
            1 -> PrompterBgDark
            2 -> PrompterBgNavy
            3 -> PrompterBgCharcoal
            else -> PrompterBgAmoled
        }
}

class PrompterPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("prompter_prefs", Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<PrompterConfig> = _config.asStateFlow()

    private fun loadConfig(): PrompterConfig {
        return PrompterConfig(
            wpm = prefs.getInt("wpm", 130),
            fontSizeSp = prefs.getInt("font_size", 30),
            countdownSeconds = prefs.getInt("countdown", 3),
            isMirrored = prefs.getBoolean("mirrored", false),
            showGuideLine = prefs.getBoolean("guide_line", true),
            textAlign = when (prefs.getString("text_align", "CENTER")) {
                "LEFT" -> TextAlign.Start
                "RIGHT" -> TextAlign.End
                else -> TextAlign.Center
            },
            textColorIndex = prefs.getInt("text_color_idx", 0),
            bgColorIndex = prefs.getInt("bg_color_idx", 0),
            lineSpacingMultiplier = prefs.getFloat("line_spacing", 1.35f),
            overlayHeightFraction = prefs.getFloat("overlay_height", 0.42f),
            overlayOpacity = prefs.getFloat("overlay_opacity", 0.85f),
            isVoiceTrackingActive = prefs.getBoolean("voice_tracking", false),
            isProUser = prefs.getBoolean("is_pro", false)
        )
    }

    fun updateWpm(wpm: Int) {
        val clamped = wpm.coerceIn(60, 300)
        prefs.edit().putInt("wpm", clamped).apply()
        _config.value = _config.value.copy(wpm = clamped)
    }

    fun updateFontSize(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(18, 56)
        prefs.edit().putInt("font_size", clamped).apply()
        _config.value = _config.value.copy(fontSizeSp = clamped)
    }

    fun updateCountdown(seconds: Int) {
        prefs.edit().putInt("countdown", seconds).apply()
        _config.value = _config.value.copy(countdownSeconds = seconds)
    }

    fun toggleMirror(isMirrored: Boolean) {
        prefs.edit().putBoolean("mirrored", isMirrored).apply()
        _config.value = _config.value.copy(isMirrored = isMirrored)
    }

    fun toggleGuideLine(show: Boolean) {
        prefs.edit().putBoolean("guide_line", show).apply()
        _config.value = _config.value.copy(showGuideLine = show)
    }

    fun updateTextAlign(align: TextAlign) {
        val name = when (align) {
            TextAlign.Start -> "LEFT"
            TextAlign.End -> "RIGHT"
            else -> "CENTER"
        }
        prefs.edit().putString("text_align", name).apply()
        _config.value = _config.value.copy(textAlign = align)
    }

    fun updateTextColorIndex(index: Int) {
        prefs.edit().putInt("text_color_idx", index).apply()
        _config.value = _config.value.copy(textColorIndex = index)
    }

    fun updateBgColorIndex(index: Int) {
        prefs.edit().putInt("bg_color_idx", index).apply()
        _config.value = _config.value.copy(bgColorIndex = index)
    }

    fun updateOverlayHeight(fraction: Float) {
        val clamped = fraction.coerceIn(0.25f, 0.75f)
        prefs.edit().putFloat("overlay_height", clamped).apply()
        _config.value = _config.value.copy(overlayHeightFraction = clamped)
    }

    fun updateOverlayOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.2f, 1.0f)
        prefs.edit().putFloat("overlay_opacity", clamped).apply()
        _config.value = _config.value.copy(overlayOpacity = clamped)
    }

    fun toggleVoiceTracking(active: Boolean) {
        prefs.edit().putBoolean("voice_tracking", active).apply()
        _config.value = _config.value.copy(isVoiceTrackingActive = active)
    }

    fun toggleProStatus(isPro: Boolean) {
        prefs.edit().putBoolean("is_pro", isPro).apply()
        _config.value = _config.value.copy(isProUser = isPro)
    }
}
