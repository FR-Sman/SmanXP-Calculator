package com.example.viewmodel

import android.app.Application
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import com.example.data.*
import com.example.math.*
import com.example.util.FeedbackHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs

sealed class LiveEvalState {
    data object Empty : LiveEvalState()
    data object Equation : LiveEvalState()
    data object Incomplete : LiveEvalState()
    data class Undefined(val message: String) : LiveEvalState()
    data class MissingVars(val missing: List<String>, val vars: List<String>) : LiveEvalState()
    data class RealOk(val value: Double, val vars: List<String>, val isTrailingOp: Boolean) : LiveEvalState()
    data class ComplexOk(val complex: Complex, val vars: List<String>, val isTrailingOp: Boolean) : LiveEvalState()
}

data class SolvePickerState(
    val vars: List<String>,
    val rawExpr: String,
    val solverExpr: String,
    val isEq: Boolean
)

data class OverrideDisplay(
    val text: String,
    val status: String,
    val exprLabel: String? = null
)

data class TableRowItem(val x: Double, val y: String)

data class ConfirmDialogState(
    val title: String,
    val description: String,
    val confirmLabel: String = "Confirm",
    val secondaryLabel: String? = null,
    val danger: Boolean = false,
    val onConfirm: () -> Unit,
    val onSecondary: (() -> Unit)? = null
)

data class FolderPromptState(
    val title: String,
    val label: String,
    val initialValue: String = "",
    val placeholder: String = "",
    val defaultParentId: String = "",
    val showParentSelect: Boolean = false,
    val confirmLabel: String = "Save",
    val onSubmit: (name: String, parentId: String) -> Unit
)

data class MainUiState(
    val folders: List<FormulaFolder> = emptyList(),
    val values: Map<String, Double> = emptyMap(),
    val history: List<HistoryEntry> = emptyList(),
    val unitFolders: List<UnitFolder> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val tab: AppTab = AppTab.CALC,
    val activeTool: ToolId = ToolId.GRAPH,
    val exprField: TextFieldValue = TextFieldValue(""),
    val graphSeedExpr: String = "",
    val activeFormulaId: String? = null,
    val activeFolderId: String = "f_custom",
    val answer: Double = 0.0,
    val shiftMode: Boolean = false,
    val alphaMode: Boolean = false,
    val sdMode: Int = 0, // 0=DEC, 1=EXACT/POLAR, 2=SCI
    val justCommitted: Boolean = false,
    val committedNumeric: Double? = null,
    val committedComplex: Complex? = null,
    val overrideDisplay: OverrideDisplay? = null,
    val calcSession: CalcSession? = null,
    val promptField: TextFieldValue = TextFieldValue(""),
    val solvePicker: SolvePickerState? = null,
    val tableOpen: Boolean = false,
    val tableVar: String = "x",
    val tableStart: String = "0",
    val tableEnd: String = "10",
    val tableStep: String = "2",
    val tableRows: List<TableRowItem> = emptyList(),
    val stepsList: List<CalcStep> = emptyList(),
    val stepIdx: Int = 0,
    val settingsOpen: Boolean = false,
    val saveModalOpen: Boolean = false,
    val folderPrompt: FolderPromptState? = null,
    val confirmDialog: ConfirmDialogState? = null,
    val toastMsg: String? = null
) {
    val expr: String get() = exprField.text
    val evalCtx: EvalContext
        get() = EvalContext(
            values = values,
            answer = answer,
            degreeMode = settings.degreeMode,
            gravity = settings.effectiveGravity
        )
    val liveEval: LiveEvalState
        get() = evaluateSafe(expr, evalCtx)

    val activeResultText: String
        get() {
            overrideDisplay?.let { return it.text }
            return when (val ev = liveEval) {
                is LiveEvalState.RealOk ->
                    MathFormat.formatResult(ev.value, sdMode, settings.fixedDecimals, settings.decimalPlaces)
                is LiveEvalState.ComplexOk ->
                    if (sdMode == 1) ev.complex.formatPolar(settings.degreeMode)
                    else ev.complex.formatRect(7)
                is LiveEvalState.Undefined -> "Undefined"
                is LiveEvalState.Equation -> "Equation"
                is LiveEvalState.MissingVars ->
                    "Set ${ev.missing.take(3).joinToString(", ") { MathFormat.formatVar(it) }}"
                LiveEvalState.Empty -> "0"
                LiveEvalState.Incomplete -> committedNumeric?.let {
                    MathFormat.formatResult(it, sdMode, settings.fixedDecimals, settings.decimalPlaces)
                } ?: "—"
            }
        }

    val activeStatusText: String
        get() {
            overrideDisplay?.let { return it.status }
            calcSession?.let { sess ->
                val isTarget = sess.mode == "solve" && !sess.isEquation && sess.index == sess.vars.size
                if (isTarget) return "Enter target value to solve for ${MathFormat.formatVar(sess.targetVar ?: "x")}"
                val rawV = sess.vars.getOrNull(sess.index).orEmpty()
                val ref = activeFormulaId?.let { FolderTree.findFormulaRef(folders, it)?.second }
                val unitStr = ref?.meta?.get(rawV)?.unit?.let { " ($it)" } ?: ""
                return "Enter ${MathFormat.formatVar(rawV)}$unitStr and press ="
            }
            if (solvePicker != null) return "Choose the variable to solve for"
            if (tableOpen) return "${tableRows.size} rows generated"
            return when (val ev = liveEval) {
                is LiveEvalState.RealOk -> when {
                    ev.isTrailingOp -> "Live preview (continue typing)"
                    ev.vars.isNotEmpty() -> ev.vars.joinToString(" · ") { v ->
                        "${MathFormat.formatVar(v)} = ${MathFormat.fmtNum(values[v] ?: settings.effectiveGravity, 6)}"
                    }
                    justCommitted -> "Saved to history · Ans updated"
                    else -> "Live answer"
                }
                is LiveEvalState.ComplexOk -> "Complex · ${ev.complex.formatPolar(settings.degreeMode)}"
                is LiveEvalState.Undefined -> ev.message
                is LiveEvalState.Equation -> "Tap SOLVE or = to find roots"
                is LiveEvalState.MissingVars -> "Tap CALC or = to enter values"
                is LiveEvalState.Incomplete -> "Finish expression…"
                LiveEvalState.Empty -> "Type or tap keys — answers update live"
            }
        }
}

private val SMART_DEL_TOKENS = listOf(
    "asin(", "acos(", "atan(", "sqrt(", "sin(", "cos(", "tan(",
    "log(", "ln(", "exp(", "abs(", "10^(", "^(-1)", "Ans", "^2", "^3"
)

private val CHAIN_OPERATORS = setOf("+", "-", "*", "/", "^", "^2", "^3", "^(-1)")

private fun evaluateSafe(expr: String, ctx: EvalContext): LiveEvalState {
    val trimmed = expr.trim()
    if (trimmed.isEmpty()) return LiveEvalState.Empty
    if (MathFormat.splitEquation(trimmed) != null) return LiveEvalState.Equation
    val candidate = trimmed.trimEnd('+', '-', '*', '/', '^').trim()
    val isTrailingOp = candidate != trimmed
    if (candidate.isEmpty()) return LiveEvalState.Empty
    return try {
        val vars = MathEngine.getVariables(candidate)
        val missing = vars.filter { it != "g" && !ctx.values.containsKey(it) }
        if (missing.isNotEmpty()) return LiveEvalState.MissingVars(missing, vars)
        val c = MathEngine.evaluate(candidate, ctx)
        if (!c.isFinite) return LiveEvalState.Undefined("Division by zero")
        if (c.isReal) LiveEvalState.RealOk(c.re, vars, isTrailingOp)
        else LiveEvalState.ComplexOk(c, vars, isTrailingOp)
    } catch (e: TrigUndefinedError) {
        LiveEvalState.Undefined("Undefined (${e.diag})")
    } catch (_: ArithmeticException) {
        LiveEvalState.Undefined("Division by zero")
    } catch (_: Exception) {
        LiveEvalState.Incomplete
    }
}

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = AppStorage(application)
    val feedback = FeedbackHelper(application)

    private val _state = MutableStateFlow(
        storage.loadState().let { s ->
            MainUiState(
                folders = s.folders,
                values = s.values,
                history = s.history,
                unitFolders = s.unitFolders,
                settings = s.settings
            )
        }
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private fun persist() {
        val s = _state.value
        storage.saveState(
            PersistedState(
                folders = s.folders,
                values = s.values,
                history = s.history,
                unitFolders = s.unitFolders,
                settings = s.settings
            )
        )
    }

    fun triggerFeedback(kind: FeedbackKind = FeedbackKind.TAP) {
        feedback.trigger(kind, _state.value.settings.soundOn)
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMsg = msg) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMsg = null) }
    }

    fun setTab(tab: AppTab) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(tab = tab) }
    }

    fun setActiveTool(tool: ToolId) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(activeTool = tool) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _state.update { it.copy(settings = transform(it.settings)) }
        persist()
    }

    fun toggleDarkLight() {
        triggerFeedback(FeedbackKind.TAP)
        updateSettings {
            it.copy(theme = if (it.themeId.isLight) ThemeId.OBSIDIAN.id else ThemeId.DAYLIGHT.id)
        }
    }

    fun toggleDegreeMode() {
        triggerFeedback(FeedbackKind.TAP)
        val next = !_state.value.settings.degreeMode
        updateSettings { it.copy(degreeMode = next) }
        showToast(if (next) "Degree mode" else "Radian mode")
    }

    fun toggleKeypadOnly() {
        triggerFeedback(FeedbackKind.TAP)
        val next = !_state.value.settings.keypadOnly
        updateSettings { it.copy(keypadOnly = next) }
        showToast(if (next) "Keypad-only mode (soft keyboard hidden)" else "System keyboard enabled")
    }

    fun pushHistory(expr: String, result: String) {
        val entry = HistoryEntry(
            id = DefaultData.makeId("h"),
            expr = expr,
            result = result,
            ts = System.currentTimeMillis()
        )
        _state.update { it.copy(history = listOf(entry) + it.history.take(79)) }
        persist()
    }

    fun onExprChanged(tfv: TextFieldValue) {
        _state.update {
            it.copy(
                exprField = tfv,
                overrideDisplay = null,
                justCommitted = false,
                sdMode = if (!it.justCommitted) 0 else it.sdMode
            )
        }
    }

    fun onPromptChanged(tfv: TextFieldValue) {
        _state.update { s ->
            s.copy(
                promptField = tfv,
                calcSession = s.calcSession?.copy(pristine = false)
            )
        }
    }

    fun insertToken(token: String) {
        val s = _state.value
        val sess = s.calcSession
        if (sess != null) {
            val curVal = if (sess.pristine) "" else s.promptField.text
            val pos = if (sess.pristine) 0 else s.promptField.selection.start.coerceIn(0, curVal.length)
            val end = if (sess.pristine) 0 else s.promptField.selection.end.coerceIn(pos, curVal.length)
            val next = curVal.substring(0, pos) + token + curVal.substring(end)
            val caret = pos + token.length
            _state.update {
                it.copy(
                    promptField = TextFieldValue(next, TextRange(caret)),
                    calcSession = sess.copy(pristine = false)
                )
            }
            return
        }

        if (s.justCommitted) {
            val next = if (token in CHAIN_OPERATORS && s.committedNumeric != null && s.committedNumeric.isFinite()) {
                "Ans$token"
            } else token
            _state.update {
                it.copy(
                    exprField = TextFieldValue(next, TextRange(next.length)),
                    justCommitted = false,
                    overrideDisplay = null,
                    sdMode = 0
                )
            }
            return
        }

        val cur = s.exprField.text
        val start = s.exprField.selection.start.coerceIn(0, cur.length)
        val end = s.exprField.selection.end.coerceIn(start, cur.length)

        // Smart skip over existing ')'
        if (token == ")" && start == end && start < cur.length && cur[start] == ')') {
            _state.update {
                it.copy(
                    exprField = it.exprField.copy(selection = TextRange(start + 1)),
                    overrideDisplay = null
                )
            }
            return
        }

        // Wrap highlighted selection in function call
        if (start != end && token.endsWith("(")) {
            val wrapped = "$token${cur.substring(start, end)})"
            val next = cur.substring(0, start) + wrapped + cur.substring(end)
            _state.update {
                it.copy(
                    exprField = TextFieldValue(next, TextRange(start + wrapped.length)),
                    overrideDisplay = null,
                    sdMode = 0
                )
            }
            return
        }

        val next = cur.substring(0, start) + token + cur.substring(end)
        val caret = start + token.length
        _state.update {
            it.copy(
                exprField = TextFieldValue(next, TextRange(caret)),
                overrideDisplay = null,
                sdMode = 0
            )
        }
    }

    fun handleKeyPress(base: String, shift: String? = null, alpha: String? = null) {
        triggerFeedback(FeedbackKind.TAP)
        val s = _state.value
        val tok = when {
            s.shiftMode && shift != null -> shift
            s.alphaMode && alpha != null -> alpha
            else -> base
        }
        insertToken(tok)
        if (s.shiftMode || s.alphaMode) {
            _state.update { it.copy(shiftMode = false, alphaMode = false) }
        }
    }

    fun toggleShift() {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(shiftMode = !it.shiftMode, alphaMode = false) }
    }

    fun toggleAlpha() {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(alphaMode = !it.alphaMode, shiftMode = false) }
    }

    fun moveCaret(dir: Int) {
        triggerFeedback(FeedbackKind.TAP)
        val s = _state.value
        val field = if (s.calcSession != null) s.promptField else s.exprField
        val text = field.text
        val cur = if (dir < 0) field.selection.start else field.selection.end
        val nextPos = if (dir < 0) {
            if (cur <= 0) 0 else text.offsetByCodePoints(cur.coerceAtMost(text.length), -1)
        } else {
            if (cur >= text.length) text.length else text.offsetByCodePoints(cur.coerceAtLeast(0), 1)
        }
        val updated = field.copy(selection = TextRange(nextPos))
        _state.update {
            if (it.calcSession != null) it.copy(promptField = updated)
            else it.copy(exprField = updated)
        }
    }

    private fun smartBackspace(value: String, pos: Int): Pair<String, Int> {
        if (pos <= 0) return value to 0
        val safePos = pos.coerceAtMost(value.length)
        val before = value.substring(0, safePos)
        val after = value.substring(safePos)
        for (tok in SMART_DEL_TOKENS) {
            if (before.endsWith(tok)) {
                val dropAfter = if (tok.endsWith("(") && after.startsWith(")")) 1 else 0
                val caret = safePos - tok.length
                return (before.substring(0, caret) + after.substring(dropAfter)) to caret
            }
        }
        val prevIdx = before.offsetByCodePoints(before.length, -1)
        return (before.substring(0, prevIdx) + after) to prevIdx
    }

    fun handleBackspace() {
        triggerFeedback(FeedbackKind.DEL)
        val s = _state.value
        if (s.calcSession != null) {
            val cur = s.promptField.text
            val start = s.promptField.selection.start.coerceIn(0, cur.length)
            val end = s.promptField.selection.end.coerceIn(start, cur.length)
            val (next, caret) = if (end > start) {
                (cur.substring(0, start) + cur.substring(end)) to start
            } else {
                smartBackspace(cur, start)
            }
            _state.update {
                it.copy(
                    promptField = TextFieldValue(next, TextRange(caret)),
                    calcSession = s.calcSession.copy(pristine = false)
                )
            }
            return
        }
        val cur = s.exprField.text
        val start = s.exprField.selection.start.coerceIn(0, cur.length)
        val end = s.exprField.selection.end.coerceIn(start, cur.length)
        val (next, caret) = if (end > start) {
            (cur.substring(0, start) + cur.substring(end)) to start
        } else {
            smartBackspace(cur, start)
        }
        _state.update {
            it.copy(
                exprField = TextFieldValue(next, TextRange(caret)),
                overrideDisplay = null,
                justCommitted = false,
                sdMode = 0
            )
        }
    }

    fun exitSubModes() {
        _state.update {
            it.copy(
                calcSession = null,
                solvePicker = null,
                tableOpen = false,
                overrideDisplay = null
            )
        }
    }

    fun handleClear() {
        triggerFeedback(FeedbackKind.DEL)
        val s = _state.value
        if (s.calcSession != null || s.solvePicker != null || s.tableOpen || s.overrideDisplay != null) {
            exitSubModes()
            return
        }
        _state.update {
            it.copy(
                exprField = TextFieldValue(""),
                activeFormulaId = null,
                committedNumeric = null,
                committedComplex = null,
                justCommitted = false,
                sdMode = 0,
                stepsList = emptyList(),
                stepIdx = 0
            )
        }
    }

    fun handleEquals() {
        triggerFeedback(FeedbackKind.EQ)
        if (_state.value.calcSession != null) {
            stepCalcForward()
        } else {
            runFormula(forcePrompt = false)
        }
    }

    fun openCalcStep(session: CalcSession) {
        val s = _state.value
        val isTarget = session.mode == "solve" && !session.isEquation && session.index == session.vars.size
        val rawV = if (isTarget) "" else session.vars.getOrNull(session.index).orEmpty()
        val ref = s.activeFormulaId?.let { FolderTree.findFormulaRef(s.folders, it)?.second }
        val metaDef = if (rawV.isNotEmpty()) ref?.meta?.get(rawV)?.def else null
        val existing: Double? = if (rawV.isNotEmpty()) {
            s.values[rawV] ?: if (rawV == "g") s.settings.effectiveGravity else metaDef
        } else null
        val nextPromptVal = existing?.let { MathFormat.fmtNum(it, 10) } ?: ""
        _state.update {
            it.copy(
                calcSession = session.copy(pristine = existing != null && !isTarget),
                promptField = TextFieldValue(nextPromptVal, TextRange(0, nextPromptVal.length)),
                solvePicker = null,
                tableOpen = false,
                overrideDisplay = null
            )
        }
    }

    fun startSolveMode(targetExpr: String? = null) {
        val s = _state.value
        val raw = (targetExpr ?: s.expr).trim()
        if (raw.isEmpty()) {
            showToast("Enter a formula or equation first")
            return
        }
        val eq = MathFormat.splitEquation(raw)
        val solverExpr = if (eq != null) "(${eq.first}) - (${eq.second})" else raw
        try {
            val vars = MathEngine.getVariables(solverExpr)
            if (vars.isEmpty()) {
                showToast("Add a variable to solve for")
                return
            }
            _state.update {
                it.copy(
                    calcSession = null,
                    tableOpen = false,
                    overrideDisplay = null,
                    solvePicker = SolvePickerState(vars, raw, solverExpr, eq != null)
                )
            }
        } catch (_: Exception) {
            showToast("Check expression syntax")
        }
    }

    fun pickSolveVar(targetVar: String) {
        triggerFeedback(FeedbackKind.TAP)
        val sp = _state.value.solvePicker ?: return
        openCalcStep(
            CalcSession(
                mode = "solve",
                expr = sp.solverExpr,
                displayExpr = sp.rawExpr,
                isEquation = sp.isEq,
                vars = sp.vars.filter { it != targetVar },
                targetVar = targetVar,
                index = 0,
                pristine = false
            )
        )
    }

    fun runFormula(forcePrompt: Boolean, customExpr: String? = null) {
        val s = _state.value
        val raw = (customExpr ?: s.expr).trim()
        if (raw.isEmpty()) {
            showToast("Enter a formula first")
            return
        }
        if (MathFormat.splitEquation(raw) != null) {
            startSolveMode(raw)
            return
        }
        val vars = try {
            MathEngine.getVariables(raw)
        } catch (_: Exception) {
            showToast("Syntax error in expression")
            return
        }
        val missing = vars.filter { it != "g" && !s.values.containsKey(it) }
        if (vars.isNotEmpty() && (forcePrompt || missing.isNotEmpty())) {
            val startIndex = if (forcePrompt) 0 else missing.firstOrNull()?.let { vars.indexOf(it) }?.coerceAtLeast(0) ?: 0
            openCalcStep(CalcSession(mode = "calc", expr = raw, vars = vars, index = startIndex))
            return
        }
        commitEvaluation(raw, s.values)
    }

    private fun commitEvaluation(rawExpr: String, valMap: Map<String, Double>) {
        exitSubModes()
        val s = _state.value
        val ctx = EvalContext(
            values = valMap,
            answer = s.answer,
            degreeMode = s.settings.degreeMode,
            gravity = s.settings.effectiveGravity
        )
        try {
            val c = MathEngine.evaluate(rawExpr, ctx)
            if (!c.isFinite) throw ArithmeticException("Undefined")
            if (!c.isReal) {
                _state.update {
                    it.copy(
                        committedComplex = c,
                        committedNumeric = null,
                        justCommitted = true,
                        stepsList = emptyList()
                    )
                }
                pushHistory(rawExpr, c.formatRect(7))
                return
            }
            val formatted = MathFormat.formatResult(c.re, 0, s.settings.fixedDecimals, s.settings.decimalPlaces)
            val steps = MathSolvers.buildEvalSteps(rawExpr, ctx)
            _state.update {
                it.copy(
                    answer = c.re,
                    committedNumeric = c.re,
                    committedComplex = null,
                    justCommitted = true,
                    stepsList = steps,
                    stepIdx = (steps.size - 1).coerceAtLeast(0)
                )
            }
            pushHistory(rawExpr, formatted)
        } catch (e: TrigUndefinedError) {
            _state.update {
                it.copy(overrideDisplay = OverrideDisplay("Undefined", "Undefined (${e.diag})", rawExpr))
            }
        } catch (_: Exception) {
            _state.update {
                it.copy(overrideDisplay = OverrideDisplay("Undefined", "Undefined", rawExpr))
            }
        }
    }

    fun stepCalcForward() {
        val s = _state.value
        val sess = s.calcSession ?: return
        val raw = s.promptField.text.trim()
        if (raw.isEmpty()) {
            showToast("Enter a value")
            return
        }
        val num = try {
            val c = MathEngine.evaluate(raw, s.evalCtx)
            if (c.isFinite && c.isReal) c.re else Double.NaN
        } catch (_: Exception) {
            Double.NaN
        }
        if (!num.isFinite()) {
            showToast("Enter a valid number")
            return
        }

        val isTargetStep = sess.mode == "solve" && !sess.isEquation && sess.index == sess.vars.size
        if (isTargetStep && sess.targetVar != null) {
            exitSubModes()
            try {
                val roots = MathSolvers.solveAllRoots(sess.expr, sess.targetVar, num, s.evalCtx)
                val primary = roots.first()
                val text = if (roots.size > 1) {
                    "${MathFormat.formatVar(sess.targetVar)} = ${roots.joinToString(", ") { MathFormat.fmtNum(it, 7) }}"
                } else {
                    "${MathFormat.formatVar(sess.targetVar)} = ${MathFormat.fmtNum(primary, 8)}"
                }
                _state.update {
                    it.copy(
                        values = it.values + (sess.targetVar to primary),
                        answer = primary,
                        committedNumeric = primary,
                        justCommitted = true,
                        overrideDisplay = OverrideDisplay(
                            text = text,
                            status = if (roots.size > 1) "${roots.size} roots found" else "Solved for ${MathFormat.formatVar(sess.targetVar)} (target ${MathFormat.fmtNum(num, 6)})",
                            exprLabel = sess.displayExpr ?: sess.expr
                        )
                    )
                }
                persist()
                pushHistory("SOLVE ${MathFormat.formatVar(sess.targetVar)}: ${sess.displayExpr ?: sess.expr} = ${MathFormat.fmtNum(num, 6)}", text)
            } catch (e: Exception) {
                _state.update {
                    it.copy(overrideDisplay = OverrideDisplay("No root", e.message ?: "Did not converge"))
                }
            }
            return
        }

        val curVar = sess.vars[sess.index]
        val nextValues = s.values + (curVar to num)
        _state.update { it.copy(values = nextValues) }
        persist()

        val total = if (sess.mode == "solve" && !sess.isEquation) sess.vars.size + 1 else sess.vars.size
        if (sess.index + 1 < total) {
            openCalcStep(sess.copy(index = sess.index + 1))
        } else if (sess.mode == "solve" && sess.isEquation && sess.targetVar != null) {
            exitSubModes()
            try {
                val roots = MathSolvers.solveAllRoots(sess.expr, sess.targetVar, 0.0, s.evalCtx.copy(values = nextValues))
                val primary = roots.first()
                val text = if (roots.size > 1) {
                    "${MathFormat.formatVar(sess.targetVar)} = ${roots.joinToString(", ") { MathFormat.fmtNum(it, 7) }}"
                } else {
                    "${MathFormat.formatVar(sess.targetVar)} = ${MathFormat.fmtNum(primary, 8)}"
                }
                _state.update {
                    it.copy(
                        values = nextValues + (sess.targetVar to primary),
                        answer = primary,
                        committedNumeric = primary,
                        justCommitted = true,
                        overrideDisplay = OverrideDisplay(
                            text = text,
                            status = if (roots.size > 1) "${roots.size} roots found" else "Solved for ${MathFormat.formatVar(sess.targetVar)}",
                            exprLabel = sess.displayExpr ?: sess.expr
                        )
                    )
                }
                persist()
                pushHistory("SOLVE ${MathFormat.formatVar(sess.targetVar)}: ${sess.displayExpr ?: sess.expr}", text)
            } catch (e: Exception) {
                _state.update {
                    it.copy(overrideDisplay = OverrideDisplay("No root", e.message ?: "Did not converge"))
                }
            }
        } else {
            commitEvaluation(sess.expr, nextValues)
        }
    }

    fun toggleSD() {
        triggerFeedback(FeedbackKind.TAP)
        val s = _state.value
        val ev = s.liveEval
        if (ev is LiveEvalState.ComplexOk || (s.committedComplex != null && ev !is LiveEvalState.RealOk)) {
            _state.update { it.copy(sdMode = if (it.sdMode == 0) 1 else 0) }
            return
        }
        val target = (ev as? LiveEvalState.RealOk)?.value ?: s.committedNumeric
        if (target == null || !target.isFinite()) {
            showToast("Calculate a number first")
            return
        }
        val sym = MathFormat.toExactSymbolic(target)
        val frac = MathFormat.toFraction(target)
        val nextMode = when (s.sdMode) {
            0 -> if (sym != null || frac != target.toString()) 1 else 2
            1 -> 2
            else -> 0
        }
        _state.update { it.copy(sdMode = nextMode) }
    }

    fun updateTableConfig(v: String? = null, start: String? = null, end: String? = null, step: String? = null) {
        _state.update {
            it.copy(
                tableVar = v ?: it.tableVar,
                tableStart = start ?: it.tableStart,
                tableEnd = end ?: it.tableEnd,
                tableStep = step ?: it.tableStep
            )
        }
    }

    fun openTable() {
        triggerFeedback(FeedbackKind.TAP)
        val raw = _state.value.expr.trim()
        if (raw.isEmpty()) {
            showToast("Enter a formula for Table")
            return
        }
        try {
            val vars = MathEngine.getVariables(raw)
            if (vars.isNotEmpty()) {
                _state.update { it.copy(tableVar = MathFormat.formatVar(vars.first())) }
            }
        } catch (_: Exception) { }
        generateTable()
    }

    fun generateTable() {
        val s = _state.value
        val raw = s.expr.trim()
        if (raw.isEmpty()) {
            showToast("Enter a formula first")
            return
        }
        val vName = s.tableVar.trim().replace("θ", "theta").replace("α", "alpha").ifEmpty { "x" }
        val start = s.tableStart.toDoubleOrNull()
        val end = s.tableEnd.toDoubleOrNull()
        val step = s.tableStep.toDoubleOrNull()
        if (start == null || end == null || step == null || !start.isFinite() || !end.isFinite() || !step.isFinite() || step <= 0.0 || end < start) {
            showToast("Enter a valid range and positive step")
            return
        }
        val rows = mutableListOf<TableRowItem>()
        var x = start
        var count = 0
        while (x <= end + 1e-12 && count < 60) {
            val xr = if (abs(x) < 1e-12) 0.0 else x
            val yStr = try {
                val c = MathEngine.evaluate(raw, s.evalCtx, mapOf(vName to xr))
                if (c.isFinite && c.isReal) MathFormat.fmtNum(c.re, 7) else "Undefined"
            } catch (_: Exception) {
                "Undefined"
            }
            rows.add(TableRowItem(xr, yStr))
            x += step
            count++
        }
        _state.update {
            it.copy(tableRows = rows, tableOpen = true, calcSession = null, solvePicker = null)
        }
    }

    fun stepPrev() {
        _state.update { it.copy(stepIdx = (it.stepIdx - 1).coerceAtLeast(0)) }
    }

    fun stepNext() {
        _state.update { it.copy(stepIdx = (it.stepIdx + 1).coerceAtMost((it.stepsList.size - 1).coerceAtLeast(0))) }
    }

    fun openGraphWithExpr(targetExpr: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(graphSeedExpr = targetExpr, activeTool = ToolId.GRAPH, tab = AppTab.TOOLS) }
    }

    fun insertConstantFromTool(token: String, label: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(tab = AppTab.CALC) }
        insertToken(token)
        showToast("Inserted $label")
    }

    fun selectHistoryEntry(entry: HistoryEntry) {
        triggerFeedback(FeedbackKind.TAP)
        val cleaned = entry.expr.replace(Regex("^SOLVE [^:]+:\\s*"), "").trim()
        _state.update {
            it.copy(
                exprField = TextFieldValue(cleaned, TextRange(cleaned.length)),
                tab = AppTab.CALC,
                overrideDisplay = null,
                justCommitted = false
            )
        }
    }

    fun requestClearHistory() {
        triggerFeedback(FeedbackKind.DEL)
        _state.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Clear history?",
                    description = "Removes all saved calculation history entries.",
                    confirmLabel = "Clear",
                    danger = true,
                    onConfirm = {
                        _state.update { s -> s.copy(history = emptyList(), confirmDialog = null) }
                        persist()
                        showToast("History cleared")
                    }
                )
            )
        }
    }

    // Formula Library CRUD
    fun runLibraryFormula(item: FormulaItem, folderId: String, mode: String) {
        _state.update {
            it.copy(
                activeFormulaId = item.id,
                activeFolderId = folderId,
                exprField = TextFieldValue(item.expr, TextRange(item.expr.length)),
                justCommitted = false,
                overrideDisplay = null,
                tab = AppTab.CALC
            )
        }
        if (mode == "solve") startSolveMode(item.expr) else runFormula(forcePrompt = true, customExpr = item.expr)
    }

    fun editLibraryFormula(item: FormulaItem, folderId: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update {
            it.copy(
                activeFormulaId = item.id,
                activeFolderId = folderId,
                exprField = TextFieldValue(item.expr, TextRange(item.expr.length)),
                justCommitted = false,
                overrideDisplay = null,
                tab = AppTab.CALC
            )
        }
        showToast("Loaded ${item.name}")
    }

    fun toggleFolder(folderId: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { s ->
            s.copy(folders = FolderTree.updateFolderRecursive(s.folders, folderId) { it.copy(open = !it.open) })
        }
        persist()
    }

    fun toggleFavFormula(folderId: String, formulaId: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { s ->
            s.copy(
                folders = FolderTree.updateFolderRecursive(s.folders, folderId) { f ->
                    f.copy(formulas = f.formulas.map { if (it.id == formulaId) it.copy(fav = !it.fav) else it })
                }
            )
        }
        persist()
    }

    fun deleteFormula(formulaId: String) {
        triggerFeedback(FeedbackKind.DEL)
        _state.update { s ->
            s.copy(
                folders = FolderTree.removeFormulaImmutable(s.folders, formulaId),
                activeFormulaId = if (s.activeFormulaId == formulaId) null else s.activeFormulaId
            )
        }
        persist()
        showToast("Formula removed")
    }

    fun openSaveModal(isNew: Boolean = false) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update {
            it.copy(
                activeFormulaId = if (isNew) null else it.activeFormulaId,
                saveModalOpen = true
            )
        }
    }

    fun closeSaveModal() {
        _state.update { it.copy(saveModalOpen = false) }
    }

    fun saveFormula(name: String, fExpr: String, folderId: String, meta: Map<String, VariableMeta>) {
        val s = _state.value
        val existing = s.activeFormulaId?.let { FolderTree.findFormulaRef(s.folders, it)?.second }
        val newItem = FormulaItem(
            id = existing?.id ?: DefaultData.makeId("fm"),
            name = name.trim().ifEmpty { "Untitled Formula" },
            expr = fExpr.trim(),
            fav = existing?.fav ?: false,
            meta = meta
        )
        val cleaned = if (existing != null) FolderTree.removeFormulaImmutable(s.folders, existing.id) else s.folders
        val updated = FolderTree.updateFolderRecursive(cleaned, folderId) { f ->
            f.copy(open = true, formulas = listOf(newItem) + f.formulas)
        }
        _state.update {
            it.copy(
                folders = updated,
                activeFormulaId = newItem.id,
                activeFolderId = folderId,
                exprField = TextFieldValue(fExpr.trim(), TextRange(fExpr.trim().length)),
                saveModalOpen = false
            )
        }
        persist()
        showToast("Saved \"${newItem.name}\"")
    }

    fun openAddFolder(parentId: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update {
            it.copy(
                folderPrompt = FolderPromptState(
                    title = "Create Folder",
                    label = "Folder Name",
                    placeholder = "e.g. Thermodynamics",
                    defaultParentId = parentId,
                    showParentSelect = true,
                    confirmLabel = "Create",
                    onSubmit = { name, pId ->
                        val nf = FormulaFolder(id = DefaultData.makeId("f"), name = name, open = true)
                        _state.update { cur ->
                            val nextFolders = if (pId.isEmpty() || FolderTree.findFolderById(cur.folders, pId) == null) {
                                cur.folders + nf
                            } else {
                                FolderTree.updateFolderRecursive(cur.folders, pId) { f ->
                                    f.copy(open = true, children = f.children + nf)
                                }
                            }
                            cur.copy(folders = nextFolders, folderPrompt = null)
                        }
                        persist()
                        showToast("Created \"$name\"")
                    }
                )
            )
        }
    }

    fun openRenameFolder(folder: FormulaFolder) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update {
            it.copy(
                folderPrompt = FolderPromptState(
                    title = "Rename Folder",
                    label = "New Name",
                    initialValue = folder.name,
                    confirmLabel = "Rename",
                    onSubmit = { name, _ ->
                        _state.update { cur ->
                            cur.copy(
                                folders = FolderTree.updateFolderRecursive(cur.folders, folder.id) { it.copy(name = name) },
                                folderPrompt = null
                            )
                        }
                        persist()
                        showToast("Renamed to \"$name\"")
                    }
                )
            )
        }
    }

    fun dismissFolderPrompt() {
        _state.update { it.copy(folderPrompt = null) }
    }

    fun requestDeleteFolder(folder: FormulaFolder) {
        triggerFeedback(FeedbackKind.DEL)
        _state.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Delete \"${folder.name}\"?",
                    description = "This removes the folder and all formulas inside it.",
                    confirmLabel = "Delete",
                    danger = true,
                    onConfirm = {
                        _state.update { s ->
                            s.copy(
                                folders = FolderTree.deleteFolderImmutable(s.folders, folder.id),
                                confirmDialog = null
                            )
                        }
                        persist()
                        showToast("Folder deleted")
                    }
                )
            )
        }
    }

    fun dismissConfirm() {
        _state.update { it.copy(confirmDialog = null) }
    }

    fun exportBackupJson(): String = storage.exportBackupJson(_state.value.folders, _state.value.values)

    fun importBackupJson(json: String) {
        val data = storage.parseBackupJson(json)
        if (data == null) {
            showToast("Invalid JSON backup")
            return
        }
        val total = data.folders.sumOf { FolderTree.countFolderFormulas(it) }
        _state.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Import Formula Backup",
                    description = "Found ${data.folders.size} folders ($total formulas). Merge into your library or replace everything?",
                    confirmLabel = "Replace",
                    secondaryLabel = "Merge",
                    onSecondary = {
                        _state.update { s ->
                            s.copy(
                                folders = s.folders + data.folders,
                                values = s.values + data.variables,
                                confirmDialog = null
                            )
                        }
                        persist()
                        showToast("Merged $total formulas")
                    },
                    onConfirm = {
                        _state.update { s ->
                            s.copy(
                                folders = data.folders,
                                values = data.variables.ifEmpty { s.values },
                                confirmDialog = null
                            )
                        }
                        persist()
                        showToast("Library replaced")
                    }
                )
            )
        }
    }

    // Units CRUD
    fun toggleUnitFolder(folderId: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { s ->
            s.copy(unitFolders = s.unitFolders.map { if (it.id == folderId) it.copy(open = !it.open) else it })
        }
        persist()
    }

    fun toggleUnitFav(folderId: String, itemId: String) {
        triggerFeedback(FeedbackKind.TAP)
        _state.update { s ->
            s.copy(
                unitFolders = s.unitFolders.map { f ->
                    if (f.id == folderId) f.copy(items = f.items.map { if (it.id == itemId) it.copy(fav = !it.fav) else it })
                    else f
                }
            )
        }
        persist()
    }

    fun deleteUnitItem(folderId: String, itemId: String) {
        triggerFeedback(FeedbackKind.DEL)
        _state.update { s ->
            s.copy(
                unitFolders = s.unitFolders.map { f ->
                    if (f.id == folderId) f.copy(items = f.items.filter { it.id != itemId }) else f
                }
            )
        }
        persist()
    }

    fun addCustomUnit(from: String, to: String, expr: String, catId: String): Boolean {
        val ctx = _state.value.evalCtx
        val test = MathEngine.evaluateReal(expr.trim(), ctx, mapOf("x" to 1.0))
        if (!test.isFinite()) {
            showToast("Invalid formula (use x as input)")
            return false
        }
        val item = UnitItem(DefaultData.makeId("uc"), from.trim(), to.trim(), expr.trim(), fav = false)
        _state.update { s ->
            s.copy(
                unitFolders = s.unitFolders.map { f ->
                    if (f.id == catId) f.copy(open = true, items = listOf(item) + f.items) else f
                }
            )
        }
        persist()
        showToast("Saved ${item.from} → ${item.to}")
        return true
    }

    fun requestResetUnits() {
        triggerFeedback(FeedbackKind.TAP)
        _state.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Reset unit conversions?",
                    description = "Restores all default conversion categories and formulas.",
                    confirmLabel = "Reset",
                    danger = true,
                    onConfirm = {
                        _state.update { s ->
                            s.copy(unitFolders = DefaultData.defaultUnitFolders(), confirmDialog = null)
                        }
                        persist()
                        showToast("Defaults restored")
                    }
                )
            )
        }
    }

    // Settings & Variables
    fun setSettingsOpen(open: Boolean) {
        if (open) triggerFeedback(FeedbackKind.TAP)
        _state.update { it.copy(settingsOpen = open) }
    }

    fun deleteStoredVar(key: String) {
        triggerFeedback(FeedbackKind.DEL)
        _state.update { it.copy(values = it.values - key) }
        persist()
    }

    fun clearStoredVars() {
        triggerFeedback(FeedbackKind.DEL)
        _state.update { it.copy(values = emptyMap()) }
        persist()
    }
}
