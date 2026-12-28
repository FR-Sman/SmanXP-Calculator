package com.example.data

enum class AppTab(val label: String) {
    CALC("Calc"),
    LIBRARY("Formulas"),
    TOOLS("Tools"),
    UNITS("Units"),
    HISTORY("History")
}

enum class ToolId(val label: String) {
    GRAPH("2D Graph"),
    EQUATION("Equations"),
    CALCULUS("Calculus"),
    MATRIX("Matrix / Vec"),
    COMPLEX("Complex"),
    CONSTANTS("Constants")
}

enum class ThemeId(val id: String, val label: String, val isLight: Boolean) {
    OBSIDIAN("obsidian", "Obsidian", false),
    MIDNIGHT("midnight", "Midnight", false),
    OLED("oled", "OLED Black", false),
    EMERALD("emerald", "Emerald Lab", false),
    DAYLIGHT("daylight", "Daylight", true),
    PAPER("paper", "Paper", true);

    companion object {
        fun fromId(id: String?): ThemeId = entries.find { it.id == id } ?: OBSIDIAN
    }
}

data class ThemeMeta(
    val id: ThemeId,
    val label: String,
    val mode: String,
    val swatchHex: Long,
    val accentHex: Long
)

data class VariableMeta(
    val unit: String? = null,
    val def: Double? = null
)

data class FormulaItem(
    val id: String,
    val name: String,
    val expr: String,
    val fav: Boolean = false,
    val meta: Map<String, VariableMeta> = emptyMap()
)

data class FormulaFolder(
    val id: String,
    val name: String,
    val open: Boolean = false,
    val formulas: List<FormulaItem> = emptyList(),
    val children: List<FormulaFolder> = emptyList()
)

data class HistoryEntry(
    val id: String,
    val expr: String,
    val result: String,
    val ts: Long
)

data class UnitItem(
    val id: String,
    val from: String,
    val to: String,
    val expr: String,
    val fav: Boolean = false
)

data class UnitFolder(
    val id: String,
    val name: String,
    val open: Boolean = false,
    val items: List<UnitItem> = emptyList()
)

data class CalcStep(
    val label: String,
    val expr: String,
    val raw: String? = null,
    val isFinal: Boolean = false,
    val isWarn: Boolean = false
)

data class GravityPreference(
    val mode: String = "original", // "original" | "custom"
    val value: Double = 9.80665
)

data class AppSettings(
    val theme: String = "obsidian",
    val degreeMode: Boolean = true,
    val soundOn: Boolean = true,
    val fixedDecimals: Boolean = false,
    val decimalPlaces: Int = 4,
    val stepsEnabled: Boolean = false,
    val keypadOnly: Boolean = true,
    val gravity: GravityPreference = GravityPreference()
) {
    val themeId: ThemeId get() = ThemeId.fromId(theme)
    val effectiveGravity: Double
        get() = if (gravity.mode == "custom" && gravity.value.isFinite() && gravity.value > 0.0) {
            gravity.value
        } else 9.80665
}

data class CalcSession(
    val mode: String, // "calc" | "solve"
    val expr: String,
    val displayExpr: String? = null,
    val isEquation: Boolean = false,
    val vars: List<String> = emptyList(),
    val targetVar: String? = null,
    val index: Int = 0,
    val pristine: Boolean = false
)

data class ConstantItem(
    val id: String,
    val symbol: String,
    val label: String,
    val insert: String,
    val displayValue: String,
    val unit: String,
    val category: String // "Physics" | "Math" | "Chemistry"
)

data class PersistedState(
    val folders: List<FormulaFolder> = emptyList(),
    val values: Map<String, Double> = emptyMap(),
    val history: List<HistoryEntry> = emptyList(),
    val unitFolders: List<UnitFolder> = emptyList(),
    val settings: AppSettings = AppSettings()
)

data class BackupPayload(
    val app: String = "FR-SmanXP PRO",
    val version: Int = 4,
    val exportedAt: String = "",
    val folders: List<FormulaFolder> = emptyList(),
    val variables: Map<String, Double> = emptyMap()
)

enum class FeedbackKind { TAP, EQ, DEL }
