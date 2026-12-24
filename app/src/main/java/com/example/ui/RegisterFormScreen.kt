package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.AppConstants
import com.example.data.Beneficiary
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
import com.example.ui.theme.Saffron100
import com.example.ui.theme.Saffron600
import com.example.ui.theme.Saffron700
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.utils.PrintAndExportUtils

@Composable
fun RegisterFormScreen(
    viewModel: FoundationViewModel
) {
    val context = LocalContext.current
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingBeneficiary.collectAsStateWithLifecycle()
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()
    val profile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val createdSuccess by viewModel.createdSuccess.collectAsStateWithLifecycle()
    val aiState by viewModel.aiSchemeAdviceState.collectAsStateWithLifecycle()

    val activeStaff = (staffState as? UiState.Success)?.data?.filter { it.active } ?: emptyList()
    val isEditing = draft.id.isNotBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEditing) "नोंदणी संपादित करा — ${draft.refId}" else "नवीन लाभार्थी नोंदणी फॉर्म",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Navy900
                    )
                    Text(
                        text = "सबमिट केल्यावर युनिक संदर्भ क्र. (PF/CODE/YEAR/XXXX) आपोआप तयार होईल",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate600
                    )
                }
                if (isEditing) {
                    TextButton(onClick = { viewModel.resetDraft() }) {
                        Text("रद्द करा")
                    }
                }
            }
        }

        // Section 1: Camp & Location
        item {
            SectionCard(title = "१. संदर्भ व शिबिर ठिकाण तपशील") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarathiDatePickerField(
                            label = "नोंदणी दिनांक *",
                            dateISO = draft.regDate,
                            onDateSelected = { v -> viewModel.updateDraft { it.copy(regDate = v) } },
                            modifier = Modifier.weight(1f)
                        )
                        MarathiDropdownField(
                            label = "नोंदणी प्रकार *",
                            selectedValue = draft.regType,
                            options = AppConstants.REG_TYPES.map { it to it },
                            onSelect = { v -> viewModel.updateDraft { it.copy(regType = v) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    MarathiDropdownField(
                        label = "शाखा / शिबिर कोड *",
                        selectedValue = draft.branchCode,
                        options = AppConstants.BRANCH_OPTIONS.map { it.code to "${it.code} — ${it.label}" } +
                            listOf("CUSTOM" to "इतर (कस्टम कोड)"),
                        onSelect = { v -> viewModel.updateDraft { it.copy(branchCode = v) } }
                    )
                    if (draft.branchCode == "CUSTOM") {
                        PfTextField(
                            value = draft.customBranchCode,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(customBranchCode = v.uppercase().take(6)) } },
                            label = "कस्टम कोड (२-६ अक्षरे) *",
                            placeholder = "उदा. CMP1"
                        )
                    }
                    PfTextField(
                        value = draft.campName,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(campName = v) } },
                        label = "शिबिर / ठिकाणाचे नाव",
                        placeholder = "उदा. उप-जिल्हा रुग्णालय शिबिर / मुख्य कार्यालय"
                    )
                }
            }
        }

        // Section 2: Personal Info
        item {
            SectionCard(title = "२. लाभार्थीची वैयक्तिक व संपर्क माहिती") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PfTextField(
                        value = draft.fullName,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(fullName = v) } },
                        label = "लाभार्थीचे पूर्ण नाव *",
                        placeholder = "नाव, मधले नाव, आडनाव",
                        modifier = Modifier.testTag("reg_full_name")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PfTextField(
                            value = draft.ageText,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(ageText = v.filter { c -> c.isDigit() }.take(3)) } },
                            label = "वय (वर्षे)",
                            placeholder = "उदा. 45",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                        MarathiDropdownField(
                            label = "लिंग",
                            selectedValue = draft.gender,
                            options = AppConstants.GENDER_LIST.map { it to it },
                            onSelect = { v -> viewModel.updateDraft { it.copy(gender = v) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarathiDropdownField(
                            label = "तालुका *",
                            selectedValue = draft.taluka,
                            options = AppConstants.TALUKA_LIST.map { it to it },
                            onSelect = { v -> viewModel.updateDraft { it.copy(taluka = v) } },
                            modifier = Modifier.weight(1f)
                        )
                        PfTextField(
                            value = draft.village,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(village = v) } },
                            label = "गाव / वस्ती / प्रभाग *",
                            placeholder = "गावाचे नाव",
                            modifier = Modifier.weight(1f).testTag("reg_village")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PfTextField(
                            value = draft.mobile,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(mobile = v.filter { c -> c.isDigit() }.take(10)) } },
                            label = "मोबाईल क्र. (व्हॉट्सॲप) *",
                            placeholder = "१०-अंकी क्रमांक",
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier.weight(1.2f).testTag("reg_mobile")
                        )
                        MarathiDropdownField(
                            label = "माहिती स्रोत",
                            selectedValue = draft.source,
                            options = AppConstants.SOURCE_LIST.map { it to it },
                            onSelect = { v -> viewModel.updateDraft { it.copy(source = v) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PfTextField(
                            value = draft.altName,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(altName = v) } },
                            label = "पर्यायी / नातेवाईक नाव",
                            placeholder = "नातेवाईकाचे नाव",
                            modifier = Modifier.weight(1f)
                        )
                        PfTextField(
                            value = draft.altMobile,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(altMobile = v.filter { c -> c.isDigit() }.take(10)) } },
                            label = "पर्यायी मोबाईल क्र.",
                            placeholder = "१०-अंकी क्रमांक",
                            keyboardType = KeyboardType.Phone,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("प्राधान्य गट (लागू असल्यास निवडा)", style = MaterialTheme.typography.labelMedium, color = Slate700)
                    MultiSelectChipsRow(
                        items = AppConstants.PRIORITY_GROUPS,
                        selected = draft.priorityGroups,
                        onToggle = { g ->
                            viewModel.updateDraft {
                                val next = if (g in it.priorityGroups) it.priorityGroups - g else it.priorityGroups + g
                                it.copy(priorityGroups = next)
                            }
                        }
                    )
                }
            }
        }

        // Section 3: Need, Scheme & Gemini AI Advisor
        item {
            SectionCard(title = "३. गरज, शासकीय योजना व संदर्भ तपशील") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PfTextField(
                        value = draft.problemDesc,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(problemDesc = v) } },
                        label = "आजाराचे / समस्येचे किंवा अपेक्षित मदतीचे वर्णन",
                        placeholder = "थोडक्यात माहिती लिहा...",
                        singleLine = false,
                        minLines = 2
                    )

                    // Gemini AI Scheme & Doc Advisor Card
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AiPurple50),
                        border = BorderStroke(1.dp, AiPurple200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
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
                                    Icon(Icons.Default.AutoAwesome, null, tint = AiPurple700, modifier = Modifier.size(18.dp))
                                    Text("AI योजना व कागदपत्र सल्ला", style = MaterialTheme.typography.titleSmall, color = AiPurple700)
                                }
                                Button(
                                    onClick = { viewModel.analyzeDraftWithAi() },
                                    colors = ButtonDefaults.buttonColors(containerColor = AiPurple700),
                                    shape = RoundedCornerShape(10.dp),
                                    enabled = aiState !is AiTaskState.Loading,
                                    modifier = Modifier.testTag("reg_ai_analyze_button")
                                ) {
                                    Text(
                                        if (aiState is AiTaskState.Loading) "विश्लेषण..." else "सुचवा",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            when (val ai = aiState) {
                                is AiTaskState.Idle -> Text(
                                    "समस्या व माहिती लिहून 'सुचवा' दाबा — Gemini योग्य योजना, प्राधान्य स्तर आणि अपूर्ण कागदपत्र टिप्स सुचवेल.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate700
                                )
                                is AiTaskState.Loading -> LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = AiPurple700
                                )
                                is AiTaskState.Streaming -> Text(ai.partialText, style = MaterialTheme.typography.bodySmall)
                                is AiTaskState.Success -> {
                                    Text(ai.data.toFormattedMarathi(), style = MaterialTheme.typography.bodySmall, color = Slate900)
                                    OutlinedButton(
                                        onClick = { viewModel.applyAdviceToDraft(ai.data) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("सुचवलेल्या योजना व प्राधान्य लागू करा", style = MaterialTheme.typography.labelSmall, color = AiPurple700)
                                    }
                                }
                                is AiTaskState.Error -> Text(ai.message, style = MaterialTheme.typography.bodySmall, color = Red700, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text("लागू शासकीय योजना / उपक्रम", style = MaterialTheme.typography.labelMedium, color = Slate700)
                    MultiSelectChipsRow(
                        items = AppConstants.SCHEME_LIST,
                        selected = draft.schemes,
                        onToggle = { s ->
                            viewModel.updateDraft {
                                val next = if (s in it.schemes) it.schemes - s else it.schemes + s
                                it.copy(schemes = next)
                            }
                        }
                    )
                    PfTextField(
                        value = draft.otherScheme,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(otherScheme = v) } },
                        label = "इतर योजना (असल्यास नाव)",
                        placeholder = "इतर योजनेचे नाव"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarathiDropdownField(
                            label = "अपेक्षित सेवा",
                            selectedValue = draft.serviceNeeded,
                            options = AppConstants.SERVICE_NEEDED_LIST.map { it to it },
                            onSelect = { v -> viewModel.updateDraft { it.copy(serviceNeeded = v) } },
                            modifier = Modifier.weight(1f)
                        )
                        MarathiDropdownField(
                            label = "प्राधान्य स्तर *",
                            selectedValue = draft.priorityLevel,
                            options = AppConstants.PRIORITY_LEVELS.map { it to it },
                            onSelect = { v -> viewModel.updateDraft { it.copy(priorityLevel = v) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PfTextField(
                        value = draft.referredTo,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(referredTo = v) } },
                        label = "संदर्भित रुग्णालय / कार्यालय व विभाग",
                        placeholder = "रुग्णालय / तहसील / समाजकल्याण इ."
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PfTextField(
                            value = draft.officerOrDoctor,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(officerOrDoctor = v) } },
                            label = "डॉक्टर / अधिकारी (पर्यायी)",
                            placeholder = "पद किंवा नाव",
                            modifier = Modifier.weight(1f)
                        )
                        PfTextField(
                            value = draft.referralLetterNo,
                            onValueChange = { v -> viewModel.updateDraft { it.copy(referralLetterNo = v) } },
                            label = "संदर्भ पत्र क्र.",
                            placeholder = "उदा. PF/DHR/2026/0001",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PfTextField(
                        value = draft.arogyaMitraInfo,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(arogyaMitraInfo = v) } },
                        label = "आरोग्य मित्र / रुग्णालय संपर्क (पर्यायी)",
                        placeholder = "आरोग्य मित्राचे नाव व माहिती"
                    )
                }
            }
        }

        // Section 4: 8-Item Document Checklist
        item {
            val isMissing = draft.docsStatus == "अपूर्ण"
            SectionCard(
                title = "४. कागदपत्र तपासणी यादी (८ दस्तऐवज)",
                trailing = {
                    StatusPill(
                        text = if (isMissing) "अपूर्ण कागदपत्रे" else "सर्व पूर्ण",
                        backgroundColor = if (isMissing) Saffron100 else Emerald100,
                        contentColor = if (isMissing) Saffron700 else Emerald700
                    )
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppConstants.DOC_ITEMS.forEach { doc ->
                        Surface(
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = doc.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900,
                                    modifier = Modifier.weight(1.2f)
                                )
                                MarathiDropdownField(
                                    label = "स्थिती",
                                    selectedValue = draft.docs[doc.key] ?: "लागू नाही",
                                    options = AppConstants.DOC_STATUS_OPTIONS.map { it to it },
                                    onSelect = { status ->
                                        viewModel.updateDraft {
                                            it.copy(docs = it.docs + (doc.key to status))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    PfTextField(
                        value = draft.otherDocName,
                        onValueChange = { v -> viewModel.updateDraft { it.copy(otherDocName = v) } },
                        label = "इतर दस्तऐवजाचे नाव (लागू असल्यास)",
                        placeholder = "उदा. जातीचा दाखला / जन्म दाखला"
                    )
                    MarathiDatePickerField(
                        label = "अपूर्ण कागदपत्रे पूर्तता अपेक्षित दिनांक",
                        dateISO = draft.docsDueDate,
                        onDateSelected = { v -> viewModel.updateDraft { it.copy(docsDueDate = v) } },
                        allowClear = true
                    )
                }
            }
        }

        // Section 5: Staff & Consent
        item {
            SectionCard(title = "५. संमती व कर्मचारी नेमणूक") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MarathiDropdownField(
                        label = "जबाबदार कर्मचारी / प्रतिनिधी",
                        selectedValue = draft.assignedStaffId,
                        options = listOf("" to "-- कर्मचारी निवडा --") + activeStaff.map {
                            it.id to "${it.name}${if (it.roleLabel.isNotBlank()) " (${it.roleLabel})" else ""}"
                        },
                        onSelect = { id ->
                            val stf = activeStaff.firstOrNull { it.id == id }
                            viewModel.updateDraft {
                                it.copy(assignedStaffId = id, assignedStaffName = stf?.name.orEmpty())
                            }
                        }
                    )
                    if (activeStaff.isEmpty()) {
                        Text(
                            text = "सध्या कर्मचारी यादी रिकामी आहे. 'कर्मचारी' टॅबमधून नावे जोडू शकता.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Saffron700
                        )
                    }
                    Surface(
                        color = Navy50,
                        border = BorderStroke(1.dp, Navy100),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Checkbox(
                                checked = draft.consentGiven,
                                onCheckedChange = { c -> viewModel.updateDraft { it.copy(consentGiven = c) } },
                                colors = CheckboxDefaults.colors(checkedColor = Navy800),
                                modifier = Modifier.testTag("reg_consent_checkbox")
                            )
                            Text(
                                text = "\"मी दिलेली माहिती खरी असून माझ्या योजनेच्या/उपचाराच्या कामापुरती व पुढील फॉलोअपसाठी पवनराजे फाउंडेशनकडून संपर्क साधण्यास व संबंधित रुग्णालय/कार्यालयाशी ती शेअर करण्यास माझी संमती आहे. ही सेवा पूर्णपणे निःशुल्क असल्याचे मला स्पष्टपणे सांगण्यात आले आहे.\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate900,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Submit Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.resetDraft() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("रिकामा करा")
                }
                Button(
                    onClick = { viewModel.saveBeneficiary() },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("reg_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Default.Save, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isEditing) "बदल अद्ययावत करा" else "जतन करा व संदर्भ क्र. मिळवा",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    // Success Dialog
    createdSuccess?.let { record ->
        RegistrationSuccessDialog(
            record = record,
            onWhatsApp = {
                PrintAndExportUtils.openWhatsApp(
                    context,
                    record.mobile,
                    AppConstants.buildWhatsAppRegMessage(record)
                )
            },
            onPrint = {
                PrintAndExportUtils.printSingleFormA4(
                    context,
                    record,
                    letterheadMode = profile?.letterheadMode ?: false
                )
            },
            onDismiss = { viewModel.dismissSuccessDialog() }
        )
    }
}

@Composable
private fun PfTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall, color = Slate400) },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Navy800,
            unfocusedBorderColor = Slate400,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun RegistrationSuccessDialog(
    record: Beneficiary,
    onWhatsApp: () -> Unit,
    onPrint: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.CheckCircle, null, tint = Emerald700, modifier = Modifier.size(40.dp))
        },
        title = {
            Text("नोंदणी यशस्वीरित्या जतन झाली!", textAlign = TextAlign.Center)
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Slate50,
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("युनिक संदर्भ क्रमांक", style = MaterialTheme.typography.labelSmall, color = Slate600)
                        Text(record.refId, style = MaterialTheme.typography.titleLarge, color = Navy900)
                        Text(record.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = onWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Chat, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp संदेश पाठवा")
                }
                Button(
                    onClick = onPrint,
                    colors = ButtonDefaults.buttonColors(containerColor = Saffron600),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PictureAsPdf, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("एक-पानी A4 फॉर्म PDF प्रिंट")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("पुढील नोंदणी करा")
            }
        }
    )
}
