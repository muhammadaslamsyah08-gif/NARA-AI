package com.example.data.preferences

import android.content.Context
import com.example.model.AiPersona

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("nara_ai_prefs", Context.MODE_PRIVATE)

    fun getThemeMode(): ThemeMode = ThemeMode.fromId(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.id))

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.id).apply()
    }

    fun getDefaultPersona(): AiPersona = AiPersona.fromId(
        prefs.getString(KEY_DEFAULT_PERSONA, AiPersona.GEMINI.id) ?: AiPersona.GEMINI.id
    )

    fun setDefaultPersona(persona: AiPersona) {
        prefs.edit().putString(KEY_DEFAULT_PERSONA, persona.id).apply()
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DEFAULT_PERSONA = "default_persona"
    }
}
