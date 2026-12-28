package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.ConfirmDialog
import com.example.ui.screens.FolderPromptDialog
import com.example.ui.screens.FormulaLibraryScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SaveFormulaDialog
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.UnitsScreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.ui.theme.SmanXPTheme
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: CalculatorViewModel = viewModel()
            val ui by vm.state.collectAsStateWithLifecycle()

            SmanXPTheme(themeId = ui.settings.themeId) {
                val view = LocalView.current
                val isLight = ui.settings.themeId.isLight
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as? Activity)?.window ?: return@SideEffect
                        WindowCompat.getInsetsController(window, view).apply {
                            isAppearanceLightStatusBars = isLight
                            isAppearanceLightNavigationBars = isLight
                        }
                    }
                }
                SmanXPAppShell(ui = ui, vm = vm)
            }
        }
    }
}

private data class NavTabDef(val tab: AppTab, val label: String, val icon: ImageVector)

private val PHONE_TABS = listOf(
    NavTabDef(AppTab.CALC, "Calc", Icons.Outlined.Calculate),
    NavTabDef(AppTab.LIBRARY, "Formulas", Icons.Outlined.FolderOpen),
    NavTabDef(AppTab.TOOLS, "Tools", Icons.Outlined.GridView),
    NavTabDef(AppTab.UNITS, "Units", Icons.Outlined.SwapHoriz),
    NavTabDef(AppTab.HISTORY, "History", Icons.Outlined.History)
)

private val TABLET_TABS = listOf(
    NavTabDef(AppTab.CALC, "Calculator", Icons.Outlined.Calculate),
    NavTabDef(AppTab.TOOLS, "Tools", Icons.Outlined.GridView),
    NavTabDef(AppTab.UNITS, "Units", Icons.Outlined.SwapHoriz),
    NavTabDef(AppTab.HISTORY, "History", Icons.Outlined.History)
)

@Composable
private fun SmanXPAppShell(ui: MainUiState, vm: CalculatorViewModel) {
    val c = LocalSmanXPColors.current

    // Auto-dismiss toast messages
    LaunchedEffect(ui.toastMsg) {
        if (ui.toastMsg != null) {
            delay(2200)
            vm.clearToast()
        }
    }

    // Back button returns to Calculator or exits active calc sub-modes
    BackHandler(enabled = ui.tab != AppTab.CALC || ui.calcSession != null || ui.solvePicker != null || ui.tableOpen) {
        when {
            ui.calcSession != null || ui.solvePicker != null || ui.tableOpen -> vm.exitSubModes()
            ui.tab != AppTab.CALC -> vm.setTab(AppTab.CALC)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = c.bg,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                AppTopHeader(
                    ui = ui,
                    vm = vm,
                    isExpanded = isExpanded
                )
            },
            bottomBar = {
                if (!isExpanded) {
                    AppBottomNavBar(ui = ui, vm = vm)
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    when (ui.tab) {
                        AppTab.CALC, AppTab.LIBRARY -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                CalculatorScreen(
                                    ui = ui,
                                    vm = vm,
                                    modifier = Modifier
                                        .widthIn(min = 380.dp, max = 460.dp)
                                        .fillMaxHeight()
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(c.border)
                                )
                                FormulaLibraryScreen(
                                    ui = ui,
                                    vm = vm,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                        AppTab.TOOLS -> ToolsHubScreen(ui = ui, vm = vm)
                        AppTab.UNITS -> UnitsScreen(ui = ui, vm = vm)
                        AppTab.HISTORY -> HistoryScreen(ui = ui, vm = vm)
                    }
                } else {
                    when (ui.tab) {
                        AppTab.CALC -> CalculatorScreen(ui = ui, vm = vm)
                        AppTab.LIBRARY -> FormulaLibraryScreen(ui = ui, vm = vm)
                        AppTab.TOOLS -> ToolsHubScreen(ui = ui, vm = vm)
                        AppTab.UNITS -> UnitsScreen(ui = ui, vm = vm)
                        AppTab.HISTORY -> HistoryScreen(ui = ui, vm = vm)
                    }
                }

                // Toast overlay
                AnimatedVisibility(
                    visible = ui.toastMsg != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp, start = 20.dp, end = 20.dp)
                ) {
                    ui.toastMsg?.let { msg ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceElevated)
                                .border(1.dp, c.borderStrong, RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("toast_banner")
                        ) {
                            Text(
                                text = msg,
                                color = c.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Dialogs
    SettingsDialog(ui = ui, vm = vm)
    SaveFormulaDialog(ui = ui, vm = vm)
    FolderPromptDialog(ui = ui, vm = vm)
    ConfirmDialog(ui = ui, vm = vm)
}

@Composable
private fun AppTopHeader(
    ui: MainUiState,
    vm: CalculatorViewModel,
    isExpanded: Boolean
) {
    val c = LocalSmanXPColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surface)
            .statusBarsPadding()
            .height(52.dp)
            .border(width = 1.dp, color = c.border)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Brand Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "FR",
                    color = c.onPrimary,
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SmanXP",
                    color = c.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "PRO",
                    color = c.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Tablet Inline Nav Tabs
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TABLET_TABS.forEach { def ->
                    val active = if (def.tab == AppTab.CALC) {
                        ui.tab == AppTab.CALC || ui.tab == AppTab.LIBRARY
                    } else {
                        ui.tab == def.tab
                    }
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) c.primarySoft else Color.Transparent)
                            .clickable { vm.setTab(def.tab) }
                            .padding(horizontal = 12.dp)
                            .testTag("top_nav_${def.tab.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            def.icon,
                            contentDescription = null,
                            tint = if (active) c.primary else c.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            def.label,
                            color = if (active) c.primary else c.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Quick Actions (DEG/RAD, Theme toggle, Settings)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.borderStrong, RoundedCornerShape(9.dp))
                    .clickable(onClick = vm::toggleDegreeMode)
                    .padding(horizontal = 10.dp)
                    .testTag("angle_mode_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (ui.settings.degreeMode) "DEG" else "RAD",
                    color = c.primary,
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(9.dp))
                    .clickable(onClick = vm::toggleDarkLight)
                    .testTag("theme_quick_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (ui.settings.themeId.isLight) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    contentDescription = "Toggle light or dark theme",
                    tint = c.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.border, RoundedCornerShape(9.dp))
                    .clickable { vm.setSettingsOpen(true) }
                    .testTag("settings_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Settings",
                    tint = c.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AppBottomNavBar(ui: MainUiState, vm: CalculatorViewModel) {
    val c = LocalSmanXPColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surface)
            .border(width = 1.dp, color = c.border)
            .navigationBarsPadding()
            .height(60.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PHONE_TABS.forEach { def ->
            val active = ui.tab == def.tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) c.primarySoft else Color.Transparent)
                    .clickable { vm.setTab(def.tab) }
                    .testTag("bottom_nav_${def.tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = def.icon,
                    contentDescription = def.label,
                    tint = if (active) c.primary else c.textMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = def.label,
                    color = if (active) c.primary else c.textMuted,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
