package com.example.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File

class AppStorage(private val context: Context) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val stateFile: File
        get() = File(context.filesDir, "fr_smanxp_pro_v4.json")

    fun loadState(): PersistedState {
        return try {
            if (!stateFile.exists()) return defaultState()
            val raw = stateFile.readText(Charsets.UTF_8)
            val parsed = gson.fromJson(raw, PersistedState::class.java) ?: return defaultState()
            PersistedState(
                folders = parsed.folders.ifEmpty { DefaultData.defaultLibrary() },
                values = parsed.values ?: emptyMap(),
                history = parsed.history ?: emptyList(),
                unitFolders = parsed.unitFolders.ifEmpty { DefaultData.defaultUnitFolders() },
                settings = sanitizeSettings(parsed.settings)
            )
        } catch (_: Exception) {
            defaultState()
        }
    }

    fun saveState(state: PersistedState) {
        try {
            val trimmed = state.copy(history = state.history.take(80))
            val tmp = File(context.filesDir, "fr_smanxp_pro_v4.tmp")
            tmp.writeText(gson.toJson(trimmed), Charsets.UTF_8)
            tmp.renameTo(stateFile)
        } catch (_: Exception) {
            // Ignore write failures gracefully
        }
    }

    fun exportBackupJson(folders: List<FormulaFolder>, values: Map<String, Double>): String {
        val payload = BackupPayload(
            app = "FR-SmanXP PRO",
            version = 4,
            exportedAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
                .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                .format(java.util.Date()),
            folders = folders,
            variables = values
        )
        return gson.toJson(payload)
    }

    fun parseBackupJson(json: String): BackupPayload? {
        return try {
            val parsed = gson.fromJson(json, BackupPayload::class.java)
            if (parsed != null && !parsed.folders.isNullOrEmpty()) parsed else null
        } catch (_: Exception) {
            null
        }
    }

    private fun sanitizeSettings(s: AppSettings?): AppSettings {
        if (s == null) return AppSettings()
        val gVal = s.gravity.value
        val validG = if (gVal.isFinite() && gVal > 0.0) gVal else DefaultData.STANDARD_GRAVITY
        val gMode = if (s.gravity.mode == "custom") "custom" else "original"
        return s.copy(
            theme = ThemeId.fromId(s.theme).id,
            decimalPlaces = s.decimalPlaces.coerceIn(0, 12),
            gravity = GravityPreference(mode = gMode, value = validG)
        )
    }

    private fun defaultState() = PersistedState(
        folders = DefaultData.defaultLibrary(),
        values = emptyMap(),
        history = emptyList(),
        unitFolders = DefaultData.defaultUnitFolders(),
        settings = AppSettings()
    )
}
