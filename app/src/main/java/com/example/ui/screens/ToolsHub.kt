package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.SquareFoot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolId
import com.example.math.MathFormat
import com.example.ui.screens.tools.CalculusToolScreen
import com.example.ui.screens.tools.ComplexToolScreen
import com.example.ui.screens.tools.ConstantsToolScreen
import com.example.ui.screens.tools.EquationToolScreen
import com.example.ui.screens.tools.GraphToolScreen
import com.example.ui.screens.tools.MatrixVectorToolScreen
import com.example.ui.theme.LocalSmanXPColors
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState

private data class ToolTabDef(val id: ToolId, val icon: ImageVector)

private val TOOL_TABS = listOf(
    ToolTabDef(ToolId.GRAPH, Icons.Outlined.ShowChart),
    ToolTabDef(ToolId.EQUATION, Icons.Outlined.Functions),
    ToolTabDef(ToolId.CALCULUS, Icons.Outlined.SquareFoot),
    ToolTabDef(ToolId.MATRIX, Icons.Outlined.GridOn),
    ToolTabDef(ToolId.COMPLEX, Icons.Outlined.AutoAwesome),
    ToolTabDef(ToolId.CONSTANTS, Icons.Outlined.Science)
)

@Composable
fun ToolsHubScreen(
    ui: MainUiState,
    vm: CalculatorViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        // Horizontal Tool Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .border(width = 1.dp, color = c.border)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TOOL_TABS.forEach { t ->
                val active = ui.activeTool == t.id
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) c.primarySoft else c.surfaceCard)
                        .border(
                            width = 1.dp,
                            color = if (active) c.primary.copy(alpha = 0.45f) else c.border,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { vm.setActiveTool(t.id) }
                        .padding(horizontal = 12.dp)
                        .testTag("tool_tab_${t.id.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = t.icon,
                        contentDescription = null,
                        tint = if (active) c.primary else c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = t.id.label,
                        color = if (active) c.primary else c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Scrollable Tool Workspace
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            when (ui.activeTool) {
                ToolId.GRAPH -> GraphToolScreen(
                    initialExpr = ui.graphSeedExpr,
                    values = ui.values,
                    answer = ui.answer,
                    settings = ui.settings,
                    onUseActiveFormula = {
                        val trimmed = ui.expr.trim()
                        if (trimmed.isEmpty()) {
                            vm.showToast("No active expression in Calc")
                            ""
                        } else trimmed
                    },
                    onFeedback = vm::triggerFeedback
                )
                ToolId.EQUATION -> EquationToolScreen(
                    onSendToHistory = { resultText, label ->
                        vm.pushHistory(label, resultText)
                        vm.showToast("Saved equation result to History")
                    },
                    onFeedback = vm::triggerFeedback
                )
                ToolId.CALCULUS -> CalculusToolScreen(
                    initialExpr = ui.expr,
                    values = ui.values,
                    answer = ui.answer,
                    settings = ui.settings,
                    onSendToHistory = { value, label ->
                        val fmt = MathFormat.fmtNum(value, 8)
                        vm.pushHistory(label, fmt)
                        vm.showToast("Saved $fmt to History")
                    },
                    onFeedback = vm::triggerFeedback
                )
                ToolId.MATRIX -> MatrixVectorToolScreen(
                    degreeMode = ui.settings.degreeMode,
                    onToast = vm::showToast,
                    onFeedback = vm::triggerFeedback
                )
                ToolId.COMPLEX -> ComplexToolScreen(
                    degreeMode = ui.settings.degreeMode,
                    onSendToHistory = { text, label ->
                        vm.pushHistory(label, text)
                        vm.showToast("Saved $text to History")
                    },
                    onFeedback = vm::triggerFeedback
                )
                ToolId.CONSTANTS -> ConstantsToolScreen(
                    gravity = ui.settings.gravity,
                    onChangeGravity = { pref ->
                        vm.updateSettings { it.copy(gravity = pref) }
                    },
                    onInsertConstant = vm::insertConstantFromTool,
                    onToast = vm::showToast,
                    onFeedback = vm::triggerFeedback
                )
            }
        }
    }
}
