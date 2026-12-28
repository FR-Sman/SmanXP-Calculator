package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DefaultData
import com.example.data.FeedbackKind
import com.example.math.MathFormat
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState

@Composable
fun SettingsDialog(ui: MainUiState, vm: CalculatorViewModel) {
    if (!ui.settingsOpen) return
    val c = LocalSmanXPColors.current
    val varEntries = ui.values.entries.toList()

    Dialog(
        onDismissRequest = { vm.setSettingsOpen(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .border(1.dp, c.borderStrong, RoundedCornerShape(24.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Appearance & Settings", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Stored locally for offline use", color = c.textMuted, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable { vm.setSettingsOpen(false) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = c.textSecondary, modifier = Modifier.size(20.dp))
                }
            }

            // 6 Theme Palette Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme Palette", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                val rows = DefaultData.THEMES.chunked(2)
                rows.forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { t ->
                            val active = ui.settings.themeId == t.id
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) c.primarySoft else c.surfaceCard)
                                    .border(1.dp, if (active) c.primary else c.border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        vm.triggerFeedback(FeedbackKind.TAP)
                                        vm.updateSettings { it.copy(theme = t.id.id) }
                                    }
                                    .padding(10.dp)
                                    .testTag("theme_${t.id.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(Color(t.swatchHex), Color(t.accentHex))
                                            )
                                        )
                                        .border(1.dp, c.borderStrong, CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.label, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(t.mode.replaceFirstChar { it.uppercase() }, color = c.textMuted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Preferences
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preferences", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                // Fixed decimals (FIX)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Fixed Decimal Places (FIX)", color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Round live & final results uniformly", color = c.textMuted, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (ui.settings.fixedDecimals) c.primary else c.surface)
                                .border(1.dp, if (ui.settings.fixedDecimals) c.primary else c.border, RoundedCornerShape(8.dp))
                                .clickable {
                                    vm.triggerFeedback(FeedbackKind.TAP)
                                    vm.updateSettings { it.copy(fixedDecimals = !it.fixedDecimals) }
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (ui.settings.fixedDecimals) "ON" else "OFF",
                                color = if (ui.settings.fixedDecimals) c.onPrimary else c.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (ui.settings.fixedDecimals) {
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.surface)
                                    .border(1.dp, c.border, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(26.dp).clickable {
                                        vm.updateSettings { it.copy(decimalPlaces = (it.decimalPlaces - 1).coerceAtLeast(0)) }
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease decimals", tint = c.textSecondary, modifier = Modifier.size(14.dp))
                                }
                                Text("${ui.settings.decimalPlaces}", color = c.text, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
                                Box(
                                    modifier = Modifier.size(26.dp).clickable {
                                        vm.updateSettings { it.copy(decimalPlaces = (it.decimalPlaces + 1).coerceAtMost(12)) }
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase decimals", tint = c.textSecondary, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                // Sound & Steps toggles
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .clickable {
                                vm.triggerFeedback(FeedbackKind.TAP)
                                vm.updateSettings { it.copy(soundOn = !it.soundOn) }
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (ui.settings.soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                                contentDescription = null,
                                tint = if (ui.settings.soundOn) c.primary else c.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Sound", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(if (ui.settings.soundOn) "ON" else "OFF", color = if (ui.settings.soundOn) c.success else c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .clickable {
                                vm.triggerFeedback(FeedbackKind.TAP)
                                vm.updateSettings { it.copy(stepsEnabled = !it.stepsEnabled) }
                            }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Steps", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (ui.settings.stepsEnabled) "ON" else "OFF", color = if (ui.settings.stepsEnabled) c.success else c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Keypad-Only toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surfaceCard)
                        .border(1.dp, c.border, RoundedCornerShape(12.dp))
                        .clickable { vm.toggleKeypadOnly() }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Keypad-Only Mode", color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Keep phone keyboard hidden when moving cursor", color = c.textMuted, fontSize = 11.sp)
                        }
                    }
                    Text(if (ui.settings.keypadOnly) "ON" else "OFF", color = if (ui.settings.keypadOnly) c.success else c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Stored Variables
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Stored Variables (${varEntries.size})", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (varEntries.isNotEmpty()) {
                        Text(
                            "Clear All",
                            color = c.danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { vm.clearStoredVars() }.padding(4.dp)
                        )
                    }
                }
                if (varEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text("No saved variable values yet.", color = c.textMuted, fontSize = 12.sp)
                    }
                } else {
                    varEntries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.surfaceCard)
                                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(MathFormat.formatVar(k), color = c.primary, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(MathFormat.fmtNum(v, 6), color = c.text, fontFamily = JetBrainsMono, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Box(
                                        modifier = Modifier.size(24.dp).clickable { vm.deleteStoredVar(k) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete $k", tint = c.textMuted, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
