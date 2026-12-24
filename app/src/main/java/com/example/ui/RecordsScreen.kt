package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Navy100
import com.example.ui.theme.Navy50
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Red100
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.Saffron100
import com.example.ui.theme.Saffron600
import com.example.ui.theme.Saffron700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.utils.PrintAndExportUtils

@Composable
fun RecordsScreen(
    viewModel: FoundationViewModel
) {
    val context = LocalContext.current
    val benState by viewModel.beneficiariesState.collectAsStateWithLifecycle()
    val search by viewModel.recordSearch.collectAsStateWithLifecycle()
    val activeChip by viewModel.recordChip.collectAsStateWithLifecycle()
    val profile by viewModel.userProfileState.collectAsStateWithLifecycle()

    when (val state = benState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Navy800)
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EmptyStateBox(
                icon = { Icon(Icons.Default.FilterAlt, null, tint = Red700) },
                title = "यादी लोड करता आली नाही",
                subtitle = state.message
            )
        }
        is UiState.Success -> {
            val today = AppConstants.todayISO()
            val filtered = remember(state.data, search, activeChip, today) {
                val q = search.trim().lowercase()
                state.data.filter { b ->
                    when (activeChip) {
                        RecordFilterChip.DUE -> {
                            val st = b.followupAlertState(today)
                            if (st != FollowupAlertState.OVERDUE && st != FollowupAlertState.TODAY) return@filter false
                        }
                        RecordFilterChip.DOCS -> if (b.docsStatus != "अपूर्ण") return@filter false
                        RecordFilterChip.URGENT -> if (b.priorityLevel != "तातडीचे") return@filter false
                        RecordFilterChip.COMPLETED -> if (b.caseStatus != "लाभ पूर्ण व समाधानी") return@filter false
                        RecordFilterChip.ALL -> Unit
                    }
                    if (q.isNotBlank()) {
                        val hay = "${b.fullName} ${b.refId} ${b.village} ${b.taluka} ${b.mobile} ${b.schemes.joinToString(" ")}".lowercase()
                        if (!hay.contains(q)) return@filter false
                    }
                    true
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("लाभार्थी यादी व ३०-दिवस फॉलोअप", style = MaterialTheme.typography.headlineSmall, color = Navy900)
                            Text("एकूण ${filtered.size} नोंदी आढळल्या", style = MaterialTheme.typography.bodySmall, color = Slate600)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { PrintAndExportUtils.shareCsvExcelReport(context, filtered) }) {
                                Icon(Icons.Default.TableChart, "Excel एक्सपोर्ट", tint = Emerald700)
                            }
                            IconButton(onClick = { PrintAndExportUtils.printConsolidatedReportA4(context, filtered) }) {
                                Icon(Icons.Default.PictureAsPdf, "PDF प्रिंट", tint = Saffron600)
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { viewModel.updateRecordSearch(it) },
                        placeholder = { Text("नाव, संदर्भ क्र., गाव किंवा मोबाईलने शोधा...") },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Navy800) },
                        trailingIcon = if (search.isNotBlank()) {
                            {
                                IconButton(onClick = { viewModel.updateRecordSearch("") }) {
                                    Icon(Icons.Default.Close, "साफ करा")
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Navy800,
                            unfocusedBorderColor = Slate400,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("records_search_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecordFilterChip.entries.forEach { chip ->
                            val selected = chip == activeChip
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectRecordChip(chip) },
                                label = {
                                    Text(
                                        chip.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else Slate700
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Navy800,
                                    containerColor = Color.White
                                )
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateBox(
                            icon = { Icon(Icons.Default.Search, null, tint = Navy800) },
                            title = "कोणतीही नोंद आढळली नाही",
                            subtitle = "या फिल्टरनुसार कोणताही लाभार्थी सापडला नाही.",
                            action = {
                                Button(
                                    onClick = {
                                        viewModel.resetDraft()
                                        viewModel.selectTab(AppTab.REGISTER)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("पहिली नोंदणी करा")
                                }
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { b ->
                        BeneficiaryCard(
                            b = b,
                            today = today,
                            onCall = { PrintAndExportUtils.dialPhone(context, b.mobile) },
                            onOpenDetail = { viewModel.openDetail(b) },
                            onPrint = {
                                PrintAndExportUtils.printSingleFormA4(
                                    context,
                                    b,
                                    letterheadMode = profile?.letterheadMode ?: false
                                )
                            }
                        )
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun BeneficiaryCard(
    b: Beneficiary,
    today: String,
    onCall: () -> Unit,
    onOpenDetail: () -> Unit,
    onPrint: () -> Unit
) {
    val alert = b.followupAlertState(today)
    val next = b.nextPendingFollowup()
    val prioBg = when (b.priorityLevel) {
        "तातडीचे" -> Red100
        "मध्यम" -> Saffron100
        else -> Slate100
    }
    val prioFg = when (b.priorityLevel) {
        "तातडीचे" -> Red700
        "मध्यम" -> Saffron700
        else -> Slate700
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate200),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    Text(b.refId, style = MaterialTheme.typography.labelSmall, color = Navy800)
                    Text(b.fullName, style = MaterialTheme.typography.titleMedium, color = Slate900)
                }
                StatusPill(b.priorityLevel, prioBg, prioFg)
            }
            Text(
                text = "${b.village}, ता. ${b.taluka} • दि. ${AppConstants.formatDateMR(b.regDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = Slate600
            )
            if (b.schemes.isNotEmpty()) {
                Text(
                    text = "योजना: ${b.schemes.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = "कागदपत्रे: ${b.docsStatus}",
                    backgroundColor = if (b.docsStatus == "अपूर्ण") Saffron100 else Emerald100,
                    contentColor = if (b.docsStatus == "अपूर्ण") Saffron700 else Emerald700
                )
                StatusPill(
                    text = if (next != null) "${next.label}: ${AppConstants.formatDateMR(next.dueDate)}" else "फॉलोअप पूर्ण",
                    backgroundColor = when (alert) {
                        FollowupAlertState.OVERDUE -> Red100
                        FollowupAlertState.TODAY -> Saffron100
                        else -> Navy50
                    },
                    contentColor = when (alert) {
                        FollowupAlertState.OVERDUE -> Red700
                        FollowupAlertState.TODAY -> Saffron700
                        else -> Navy800
                    }
                )
            }
            Text(
                text = "स्थिती: ${b.caseStatus} • फॉलोअप: ${b.completedFollowupCount()}/४ पूर्ण",
                style = MaterialTheme.typography.labelSmall,
                color = Slate700
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCall,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Icon(Icons.Default.Call, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("कॉल", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = onOpenDetail,
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Text("फॉलोअप / तपशील", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = onPrint,
                    colors = ButtonDefaults.buttonColors(containerColor = Saffron600),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, "A4 PDF", Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeneficiaryDetailSheet(
    record: Beneficiary,
    viewModel: FoundationViewModel,
    letterheadMode: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val aiWhatsApp by viewModel.aiWhatsAppState.collectAsStateWithLifecycle()
    val aiAdvice by viewModel.aiSchemeAdviceState.collectAsStateWithLifecycle()

    var caseStatus by remember(record.id) { mutableStateOf(record.caseStatus) }
    var closureReason by remember(record.id) { mutableStateOf(record.closureReason) }
    var satisfaction by remember(record.id) { mutableIntStateOf(record.day30Satisfaction()) }
    var cardGiven by remember(record.id) { mutableStateOf(record.stage("d30").cardGiven) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val stageDone = remember(record.id) {
        mutableStateMapOf<String, Boolean>().apply {
            AppConstants.FOLLOWUP_STAGES.forEach { put(it.key, record.stage(it.key).done) }
        }
    }
    val stageDate = remember(record.id) {
        mutableStateMapOf<String, String>().apply {
            AppConstants.FOLLOWUP_STAGES.forEach { put(it.key, record.stage(it.key).doneDate) }
        }
    }
    val stageMode = remember(record.id) {
        mutableStateMapOf<String, String>().apply {
            AppConstants.FOLLOWUP_STAGES.forEach { put(it.key, record.stage(it.key).mode) }
        }
    }
    val stageNote = remember(record.id) {
        mutableStateMapOf<String, String>().apply {
            AppConstants.FOLLOWUP_STAGES.forEach { put(it.key, record.stage(it.key).note) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${record.refId} • ${AppConstants.formatDateMR(record.regDate)}", style = MaterialTheme.typography.labelSmall, color = Saffron700)
                    Text(record.fullName, style = MaterialTheme.typography.titleLarge, color = Navy900)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, "बंद करा")
                }
            }

            // Summary Card
            val missingDocs = record.missingDocsLabels()
            Surface(
                color = Navy50,
                border = BorderStroke(1.dp, Navy100),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("गाव / तालुका: ${record.village}, ता. ${record.taluka}", style = MaterialTheme.typography.bodySmall)
                    Text("मोबाईल: ${record.mobile}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Navy800)
                    Text("योजना: ${record.schemes.joinToString(", ").ifBlank { "—" }} ${record.otherScheme}", style = MaterialTheme.typography.bodySmall)
                    Text("जबाबदार कर्मचारी: ${record.assignedStaffName.ifBlank { "नियुक्त नाही" }}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = if (missingDocs.isNotEmpty()) "अपूर्ण कागदपत्रे: ${missingDocs.joinToString(", ")}" else "सर्व आवश्यक कागदपत्रे पूर्ण",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (missingDocs.isNotEmpty()) Saffron700 else Emerald700
                    )
                }
            }

            // AI Assistance inside Detail Sheet
            Surface(
                color = AiPurple50,
                border = BorderStroke(1.dp, AiPurple200),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = AiPurple700, modifier = Modifier.size(18.dp))
                        Text("Gemini AI सहाय्य", style = MaterialTheme.typography.titleSmall, color = AiPurple700)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.generateAiWhatsAppDraft(record, isThirtyDay = true) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("३०-दिवस संदेश", style = MaterialTheme.typography.labelSmall, color = AiPurple700)
                        }
                        OutlinedButton(
                            onClick = { viewModel.analyzeBeneficiaryWithAi(record) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("योजना सल्ला", style = MaterialTheme.typography.labelSmall, color = AiPurple700)
                        }
                    }
                    when (val wa = aiWhatsApp) {
                        is AiTaskState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = AiPurple700)
                        is AiTaskState.Streaming -> Text(wa.partialText, style = MaterialTheme.typography.bodySmall)
                        is AiTaskState.Success -> {
                            Text(wa.data, style = MaterialTheme.typography.bodySmall, color = Slate900)
                            Button(
                                onClick = { PrintAndExportUtils.openWhatsApp(context, record.mobile, wa.data) },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Chat, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("हा AI संदेश WhatsApp वर पाठवा", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        is AiTaskState.Error -> Text(wa.message, style = MaterialTheme.typography.bodySmall, color = Red700)
                        AiTaskState.Idle -> Unit
                    }
                    when (val adv = aiAdvice) {
                        is AiTaskState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = AiPurple700)
                        is AiTaskState.Success -> Text(adv.data.toFormattedMarathi(), style = MaterialTheme.typography.bodySmall, color = Slate900)
                        is AiTaskState.Error -> Text(adv.message, style = MaterialTheme.typography.bodySmall, color = Red700)
                        else -> if (record.aiSummary.isNotBlank()) {
                            Text(record.aiSummary, style = MaterialTheme.typography.bodySmall, color = Slate700)
                        }
                    }
                }
            }

            // 30-Day Follow-up Tracker
            Text("३०-दिवसांचा फॉलोअप ट्रॅकर", style = MaterialTheme.typography.titleMedium, color = Navy900)
            AppConstants.FOLLOWUP_STAGES.forEach { def ->
                val isDone = stageDone[def.key] == true
                Surface(
                    color = Slate50,
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(
                                    checked = isDone,
                                    onCheckedChange = { checked ->
                                        stageDone[def.key] = checked
                                        if (checked && stageDate[def.key].isNullOrBlank()) {
                                            stageDate[def.key] = AppConstants.todayISO()
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = Emerald700)
                                )
                                Text(def.fullTitle, style = MaterialTheme.typography.labelMedium, color = Navy900)
                            }
                            Text(
                                "देय: ${AppConstants.formatDateMR(record.stage(def.key).dueDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Slate600
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MarathiDatePickerField(
                                label = "प्रत्यक्ष दि.",
                                dateISO = stageDate[def.key].orEmpty(),
                                onDateSelected = { stageDate[def.key] = it },
                                modifier = Modifier.weight(1f)
                            )
                            MarathiDropdownField(
                                label = "माध्यम",
                                selectedValue = stageMode[def.key] ?: "कॉल",
                                options = AppConstants.FOLLOWUP_MODES.map { it to it },
                                onSelect = { stageMode[def.key] = it },
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                        OutlinedTextField(
                            value = stageNote[def.key].orEmpty(),
                            onValueChange = { stageNote[def.key] = it },
                            label = { Text("नोंद / स्थिती") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (def.key == "d30") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MarathiDropdownField(
                                    label = "समाधान स्कोअर (१-५)",
                                    selectedValue = satisfaction.toString(),
                                    options = listOf(
                                        "0" to "निवडा", "1" to "१ ★", "2" to "२ ★★",
                                        "3" to "३ ★★★", "4" to "४ ★★★★", "5" to "५ ★★★★★"
                                    ),
                                    onSelect = { satisfaction = it.toIntOrNull() ?: 0 },
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = cardGiven,
                                        onCheckedChange = { cardGiven = it },
                                        colors = CheckboxDefaults.colors(checkedColor = Navy800)
                                    )
                                    Text("संदर्भ कार्ड दिले", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Final Case Status
            MarathiDropdownField(
                label = "अंतिम केस स्थिती",
                selectedValue = caseStatus,
                options = AppConstants.CASE_STATUS_LIST.map { it to it },
                onSelect = { caseStatus = it }
            )
            OutlinedTextField(
                value = closureReason,
                onValueChange = { closureReason = it },
                label = { Text("कारण / टीप (अपात्र किंवा वाढीव मुदत)") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick WhatsApp Templates
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        PrintAndExportUtils.openWhatsApp(context, record.mobile, AppConstants.buildWhatsAppRegMessage(record))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("WA: कागदपत्रे", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        PrintAndExportUtils.openWhatsApp(context, record.mobile, AppConstants.buildWhatsApp30DayMessage(record))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("WA: ३०-दिवस", style = MaterialTheme.typography.labelSmall)
                }
            }

            // Save Follow-up Button
            Button(
                onClick = {
                    val map = AppConstants.FOLLOWUP_STAGES.associate { def ->
                        val prev = record.stage(def.key)
                        val done = stageDone[def.key] == true
                        def.key to mapOf(
                            "dueDate" to prev.dueDate,
                            "doneDate" to stageDate[def.key].orEmpty().ifBlank { if (done) AppConstants.todayISO() else "" },
                            "mode" to (stageMode[def.key] ?: "कॉल"),
                            "note" to stageNote[def.key].orEmpty().trim(),
                            "done" to done,
                            "byStaff" to record.assignedStaffName,
                            "satisfaction" to if (def.key == "d30") satisfaction.toLong() else 0L,
                            "cardGiven" to if (def.key == "d30") cardGiven else false
                        )
                    }
                    val newSummary = (aiAdvice as? AiTaskState.Success)?.data?.toFormattedMarathi()
                    viewModel.saveFollowupUpdate(record.id, map, caseStatus, closureReason, newSummary)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("detail_save_followup_button")
            ) {
                Text("फॉलोअप माहिती जतन करा", style = MaterialTheme.typography.labelLarge)
            }

            // Edit / Print / Delete row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = { viewModel.loadForEdit(record) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("संपादन", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { PrintAndExportUtils.printSingleFormA4(context, record, letterheadMode) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, null, Modifier.size(16.dp), tint = Saffron700)
                    Spacer(Modifier.width(4.dp))
                    Text("A4 PDF", style = MaterialTheme.typography.labelSmall, color = Saffron700)
                }
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, null, Modifier.size(16.dp), tint = Red700)
                    Spacer(Modifier.width(4.dp))
                    Text("हटवा", color = Red700, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("नोंदणी हटवा") },
            text = { Text("तुम्हाला ${record.refId} (${record.fullName}) ही नोंद कायमची हटवायची आहे का?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteBeneficiary(record.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Red700)
                ) { Text("होय, हटवा") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("रद्द करा") }
            }
        )
    }
}
