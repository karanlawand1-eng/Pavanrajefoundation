package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.AppConstants
import com.example.data.Beneficiary
import com.example.data.FollowupAlertState
import com.example.data.RecordFilterChip
import com.example.data.UiState
import com.example.ui.theme.AiPurple200
import com.example.ui.theme.AiPurple50
import com.example.ui.theme.AiPurple700
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Navy100
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Red100
import com.example.ui.theme.Red50
import com.example.ui.theme.Red600
import com.example.ui.theme.Red700
import com.example.ui.theme.Saffron100
import com.example.ui.theme.Saffron50
import com.example.ui.theme.Saffron600
import com.example.ui.theme.Saffron700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.utils.PrintAndExportUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: FoundationViewModel
) {
    val context = LocalContext.current
    val benState by viewModel.beneficiariesState.collectAsStateWithLifecycle()
    val filters by viewModel.dashboardFilters.collectAsStateWithLifecycle()
    val aiBriefState by viewModel.aiDashboardState.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }

    when (val state = benState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Navy800)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateBox(
                    icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = Red700) },
                    title = "माहिती लोड करता आली नाही",
                    subtitle = state.message
                )
            }
        }
        is UiState.Success -> {
            val today = AppConstants.todayISO()
            val filtered = remember(state.data, filters) {
                viewModel.filterDashboard(state.data, filters)
            }
            val branchRows = remember(filtered) { viewModel.buildBranchSummary(filtered) }
            val alerts = remember(filtered, today) {
                filtered.filter {
                    val st = it.followupAlertState(today)
                    st == FollowupAlertState.OVERDUE || st == FollowupAlertState.TODAY
                }.sortedBy { it.nextPendingFollowup()?.dueDate.orEmpty() }.take(6)
            }
            val schemeCounts = remember(filtered) {
                val map = linkedMapOf<String, Int>()
                AppConstants.SCHEME_LIST.forEach { map[it] = 0 }
                filtered.forEach { b -> b.schemes.forEach { s -> map[s] = (map[s] ?: 0) + 1 } }
                map
            }
            val maxScheme = (schemeCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
            val scores = filtered.map { it.day30Satisfaction() }.filter { it in 1..5 }
            val avgScoreText = if (scores.isNotEmpty()) {
                String.format("%.1f/५", scores.average())
            } else "—"

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header & Quick Actions
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "हेड ऑफिस डॅशबोर्ड व आढावा",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Navy900
                        )
                        Text(
                            text = "सर्व शाखा व शिबिरांचा एकत्रित थेट अहवाल",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate600
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.resetDraft()
                                    viewModel.selectTab(AppTab.REGISTER)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("dash_new_reg_button")
                            ) {
                                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("नवीन नोंदणी", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { PrintAndExportUtils.shareCsvExcelReport(context, filtered) },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("dash_excel_button")
                            ) {
                                Icon(Icons.Default.TableChart, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Excel अहवाल", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { PrintAndExportUtils.printConsolidatedReportA4(context, filtered) },
                                colors = ButtonDefaults.buttonColors(containerColor = Saffron600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("dash_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF अहवाल", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { showFilters = !showFilters },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("dash_toggle_filters")
                            ) {
                                Icon(Icons.Default.FilterList, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("फिल्टर", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Expandable Filter Bar
                item {
                    AnimatedVisibility(visible = showFilters) {
                        SectionCard(
                            title = "अहवाल फिल्टर",
                            trailing = {
                                TextButton(onClick = { viewModel.resetDashboardFilters() }) {
                                    Text("साफ करा", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MarathiDropdownField(
                                        label = "शाखा / शिबिर",
                                        selectedValue = filters.branchCode,
                                        options = listOf("" to "सर्व शाखा") + AppConstants.BRANCH_OPTIONS.map { it.code to "${it.code} — ${it.label}" },
                                        onSelect = { v -> viewModel.updateDashboardFilters { it.copy(branchCode = v) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                    MarathiDropdownField(
                                        label = "तालुका",
                                        selectedValue = filters.taluka,
                                        options = listOf("" to "सर्व तालुके") + AppConstants.TALUKA_LIST.map { it to it },
                                        onSelect = { v -> viewModel.updateDashboardFilters { it.copy(taluka = v) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MarathiDatePickerField(
                                        label = "तारीख पासून",
                                        dateISO = filters.fromDate,
                                        onDateSelected = { v -> viewModel.updateDashboardFilters { it.copy(fromDate = v) } },
                                        allowClear = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MarathiDatePickerField(
                                        label = "तारीख पर्यंत",
                                        dateISO = filters.toDate,
                                        onDateSelected = { v -> viewModel.updateDashboardFilters { it.copy(toDate = v) } },
                                        allowClear = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MarathiDropdownField(
                                        label = "योजना",
                                        selectedValue = filters.scheme,
                                        options = listOf("" to "सर्व योजना") + AppConstants.SCHEME_LIST.map { it to it },
                                        onSelect = { v -> viewModel.updateDashboardFilters { it.copy(scheme = v) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                    MarathiDropdownField(
                                        label = "केस स्थिती",
                                        selectedValue = filters.caseStatus,
                                        options = listOf("" to "सर्व स्थिती") + AppConstants.CASE_STATUS_LIST.map { it to it },
                                        onSelect = { v -> viewModel.updateDashboardFilters { it.copy(caseStatus = v) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 7 KPI Cards
                item {
                    val kpis = listOf(
                        Triple("एकूण नोंदणी", filtered.size.toString(), Navy800),
                        Triple("आजच्या नोंदी", filtered.count { it.regDate == today }.toString(), Navy700),
                        Triple("अपूर्ण कागदपत्रे", filtered.count { it.docsStatus == "अपूर्ण" }.toString(), Saffron600),
                        Triple("थकीत / आजचे फॉलोअप", alerts.size.toString(), Red600),
                        Triple("तातडीची प्रकरणे", filtered.count { it.priorityLevel == "तातडीचे" && it.caseStatus != "लाभ पूर्ण व समाधानी" }.toString(), Red700),
                        Triple("लाभ पूर्ण", filtered.count { it.caseStatus == "लाभ पूर्ण व समाधानी" }.toString(), Emerald700),
                        Triple("सरासरी समाधान", avgScoreText, Saffron700)
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 3
                    ) {
                        kpis.forEach { (label, value, accent) ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Slate200)
                            ) {
                                Column {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .background(accent)
                                    )
                                    Column(Modifier.padding(10.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Slate600,
                                            maxLines = 2
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = value,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // AI Executive Summary Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, AiPurple200),
                        colors = CardDefaults.cardColors(containerColor = AiPurple50)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(AiPurple50, Navy100.copy(alpha = 0.35f))
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = AiPurple700, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "AI कार्यकारी सारांश",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AiPurple700
                                    )
                                }
                                Button(
                                    onClick = { viewModel.generateDashboardAiBrief(filtered) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AiPurple700),
                                    shape = RoundedCornerShape(10.dp),
                                    enabled = aiBriefState !is AiTaskState.Loading,
                                    modifier = Modifier.testTag("dash_ai_brief_button")
                                ) {
                                    Text(
                                        text = if (aiBriefState is AiTaskState.Loading) "तयार होत आहे..." else "सारांश तयार करा",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            when (val ai = aiBriefState) {
                                is AiTaskState.Idle -> {
                                    Text(
                                        text = "आजच्या आकडेवारीवरून प्रलंबित फॉलोअप, अपूर्ण कागदपत्रे आणि तातडीच्या कृतींचा त्वरित मराठी सारांश मिळवा.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate700
                                    )
                                }
                                is AiTaskState.Loading -> {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                                        color = AiPurple700
                                    )
                                }
                                is AiTaskState.Streaming -> {
                                    Text(
                                        text = ai.partialText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Slate900
                                    )
                                }
                                is AiTaskState.Success -> {
                                    Text(
                                        text = ai.data,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Slate900
                                    )
                                }
                                is AiTaskState.Error -> {
                                    Text(
                                        text = ai.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Red700,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Overdue & Due Today Follow-up Alerts
                item {
                    SectionCard(
                        title = "थकीत व आजचे फॉलोअप स्मरणपत्रे",
                        trailing = {
                            TextButton(onClick = { viewModel.openRecordsWithChip(RecordFilterChip.DUE) }) {
                                Text("सर्व पहा →", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    ) {
                        if (alerts.isEmpty()) {
                            Surface(
                                color = Emerald50,
                                border = BorderStroke(1.dp, Emerald100),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "सध्या कोणताही थकीत किंवा आजचा फॉलोअप प्रलंबित नाही!",
                                    color = Emerald700,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                alerts.forEach { b ->
                                    AlertItemCard(
                                        b = b,
                                        today = today,
                                        onCall = { PrintAndExportUtils.dialPhone(context, b.mobile) },
                                        onWhatsApp = {
                                            PrintAndExportUtils.openWhatsApp(
                                                context,
                                                b.mobile,
                                                AppConstants.buildWhatsApp30DayMessage(b)
                                            )
                                        },
                                        onUpdate = { viewModel.openDetail(b) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Branch Summary Table
                item {
                    SectionCard(title = "शाखा / शिबिरनिहाय एकत्रित सारांश") {
                        if (branchRows.isEmpty()) {
                            Text(
                                text = "अजून कोणतीही नोंद उपलब्ध नाही.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Slate600
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Slate100, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text("शाखा", Modifier.weight(1.8f), style = MaterialTheme.typography.labelSmall, color = Slate700)
                                    Text("एकूण", Modifier.weight(0.7f), style = MaterialTheme.typography.labelSmall, color = Slate700)
                                    Text("अपूर्ण", Modifier.weight(0.7f), style = MaterialTheme.typography.labelSmall, color = Slate700)
                                    Text("फॉलोअप", Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall, color = Slate700)
                                    Text("पूर्ण", Modifier.weight(0.6f), style = MaterialTheme.typography.labelSmall, color = Slate700)
                                }
                                branchRows.forEach { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1.8f)) {
                                            Text(row.code, style = MaterialTheme.typography.labelMedium, color = Navy900)
                                            Text(row.label, style = MaterialTheme.typography.bodySmall, color = Slate600, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text("${row.total}", Modifier.weight(0.7f), style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            "${row.incompleteDocs}",
                                            Modifier.weight(0.7f),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (row.incompleteDocs > 0) Saffron700 else Slate600
                                        )
                                        Text(
                                            "${row.pendingFollowups}",
                                            Modifier.weight(0.8f),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (row.pendingFollowups > 0) Red700 else Slate600
                                        )
                                        Text(
                                            "${row.completed}",
                                            Modifier.weight(0.6f),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Emerald700
                                        )
                                    }
                                    HorizontalDivider(color = Slate100)
                                }
                            }
                        }
                    }
                }

                // Scheme Distribution Bars
                item {
                    SectionCard(title = "योजनानिहाय वितरण") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            schemeCounts.forEach { (schemeName, count) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = schemeName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Slate700,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$count",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Navy900
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { count.toFloat() / maxScheme.toFloat() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(9.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = Navy700,
                                        trackColor = Slate200
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun AlertItemCard(
    b: Beneficiary,
    today: String,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onUpdate: () -> Unit
) {
    val isOverdue = b.followupAlertState(today) == FollowupAlertState.OVERDUE
    val next = b.nextPendingFollowup()
    Surface(
        color = if (isOverdue) Red50 else Saffron50,
        border = BorderStroke(1.dp, if (isOverdue) Red100 else Saffron100),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onUpdate() }
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(if (isOverdue) Red600 else Saffron600, CircleShape)
                )
                StatusPill(
                    text = "${if (isOverdue) "थकीत" else "आजचा"} • ${next?.label.orEmpty()}",
                    backgroundColor = if (isOverdue) Red700 else Saffron600,
                    contentColor = Color.White
                )
                Text(
                    text = b.refId,
                    style = MaterialTheme.typography.labelSmall,
                    color = Navy900
                )
            }
            Text(b.fullName, style = MaterialTheme.typography.titleMedium, color = Slate900)
            Text(
                text = "${b.village}, ता. ${b.taluka} • देय दि.: ${AppConstants.formatDateMR(next?.dueDate.orEmpty())}",
                style = MaterialTheme.typography.bodySmall,
                color = Slate700
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCall,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Call, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("कॉल", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = onWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Chat, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = onUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("अपडेट", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
