package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.PrettyMathText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSmanXPColors
import com.example.viewmodel.CalculatorViewModel
import com.example.viewmodel.MainUiState
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    ui: MainUiState,
    vm: CalculatorViewModel,
    modifier: Modifier = Modifier
) {
    val c = LocalSmanXPColors.current
    var search by remember { mutableStateOf("") }
    val q = search.trim().lowercase()
    val filtered = remember(ui.history, q) {
        if (q.isEmpty()) ui.history
        else ui.history.filter { it.expr.lowercase().contains(q) || it.result.lowercase().contains(q) }
    }

    Column(modifier = modifier.fillMaxSize().background(c.bg)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Calculation History", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${ui.history.size} saved locally", color = c.textMuted, fontSize = 12.sp)
                }
                if (ui.history.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.dangerSoft)
                            .clickable { vm.requestClearHistory() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("history_clear_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear history", tint = c.danger, modifier = Modifier.size(16.dp))
                        Text("Clear", color = c.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceCard)
                    .border(1.dp, c.borderStrong, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                BasicTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    textStyle = TextStyle(color = c.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(c.primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (search.isEmpty()) {
                                Text("Search past calculations…", color = c.textMuted, fontSize = 14.sp)
                            }
                            inner()
                        }
                    }
                )
            }
        }
        HorizontalDivider(color = c.border)

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, c.borderStrong, RoundedCornerShape(16.dp))
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (ui.history.isEmpty()) "Press = in the calculator to save results here automatically."
                        else "No matching history entries.",
                        color = c.textMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    val timeFmt = remember(entry.ts) {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(entry.ts))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.surfaceCard)
                            .border(1.dp, c.border, RoundedCornerShape(16.dp))
                            .clickable { vm.selectHistoryEntry(entry) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            PrettyMathText(expr = entry.expr, color = c.textSecondary, fontSize = 14.sp)
                            Text(timeFmt, color = c.textMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(entry.result, color = c.text, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Load into calculator", tint = c.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
