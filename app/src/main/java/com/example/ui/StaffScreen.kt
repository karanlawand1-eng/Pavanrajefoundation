package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppConstants
import com.example.data.StaffMember
import com.example.data.UiState
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Navy50
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Red700
import com.example.ui.theme.Saffron50
import com.example.ui.theme.Saffron700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.utils.PrintAndExportUtils

@Composable
fun StaffScreen(
    viewModel: FoundationViewModel
) {
    val context = LocalContext.current
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()

    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var roleLabel by remember { mutableStateOf("") }
    var branchCode by remember { mutableStateOf("DHR") }
    var deleteTarget by remember { mutableStateOf<StaffMember?>(null) }

    fun resetForm() {
        editingId = null
        name = ""
        mobile = ""
        roleLabel = ""
        branchCode = "DHR"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("कर्मचारी व्यवस्थापन", style = MaterialTheme.typography.headlineSmall, color = Navy900)
                Text(
                    "येथे जोडलेली नावे नोंदणी फॉर्म व फॉलोअपमध्ये आपोआप उपलब्ध होतील",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate600
                )
            }
        }

        item {
            SectionCard(
                title = if (editingId == null) "+ नवीन कर्मचारी / प्रतिनिधी जोडा" else "कर्मचारी माहिती संपादित करा"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("कर्मचाऱ्याचे पूर्ण नाव *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("staff_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it.filter { c -> c.isDigit() }.take(10) },
                            label = { Text("मोबाईल क्र. *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("staff_mobile_input")
                        )
                        MarathiDropdownField(
                            label = "शाखा कोड",
                            selectedValue = branchCode,
                            options = AppConstants.BRANCH_OPTIONS.map { it.code to "${it.code} — ${it.label}" } +
                                listOf("ALL" to "सर्व शाखा"),
                            onSelect = { branchCode = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = roleLabel,
                        onValueChange = { roleLabel = it },
                        label = { Text("पद / जबाबदारी") },
                        placeholder = { Text("उदा. तालुका प्रतिनिधी / फॉलोअप") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.saveStaffMember(
                                    id = editingId,
                                    name = name,
                                    mobile = mobile,
                                    roleLabel = roleLabel,
                                    branchCode = branchCode,
                                    onDone = { resetForm() }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("staff_save_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (editingId == null) "कर्मचारी जतन करा" else "बदल जतन करा")
                        }
                        if (editingId != null) {
                            OutlinedButton(
                                onClick = { resetForm() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) { Text("रद्द") }
                        }
                    }
                }
            }
        }

        when (val state = staffState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Navy800)
                }
            }
            is UiState.Error -> item {
                EmptyStateBox(
                    icon = { Icon(Icons.Default.Group, null, tint = Red700) },
                    title = "कर्मचारी यादी लोड झाली नाही",
                    subtitle = state.message
                )
            }
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        EmptyStateBox(
                            icon = { Icon(Icons.Default.Group, null, tint = Navy800, modifier = Modifier.size(28.dp)) },
                            title = "सध्या कोणताही कर्मचारी जोडलेला नाही",
                            subtitle = "वरील फॉर्ममधून प्रतिनिधींचे नाव व मोबाईल क्रमांक जोडा."
                        )
                    }
                } else {
                    items(state.data, key = { it.id }) { s ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.titleMedium, color = Navy900)
                                        Text(
                                            "${s.roleLabel.ifBlank { "प्रतिनिधी" }} • शाखा: ${s.branchCode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Slate600
                                        )
                                    }
                                    StatusPill(
                                        text = if (s.active) "सक्रिय" else "निष्क्रिय",
                                        backgroundColor = if (s.active) Emerald100 else Slate200,
                                        contentColor = if (s.active) Emerald700 else Slate600
                                    )
                                }
                                Text(s.mobile, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { PrintAndExportUtils.dialPhone(context, s.mobile) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Call, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("कॉल", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Button(
                                        onClick = {
                                            PrintAndExportUtils.openWhatsApp(context, s.mobile, "नमस्कार ${s.name}, ${AppConstants.ORG_NAME}.")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Chat, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("WA", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            editingId = s.id
                                            name = s.name
                                            mobile = s.mobile
                                            roleLabel = s.roleLabel
                                            branchCode = s.branchCode
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, "संपादन", Modifier.size(16.dp))
                                    }
                                    TextButton(onClick = { viewModel.toggleStaffActive(s) }) {
                                        Text(
                                            if (s.active) "थांबवा" else "सुरू",
                                            color = Saffron700,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    TextButton(onClick = { deleteTarget = s }) {
                                        Icon(Icons.Default.Delete, "हटवा", Modifier.size(16.dp), tint = Red700)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("कर्मचारी हटवा") },
            text = { Text("${target.name} यांना यादीतून कायमचे हटवायचे का?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteStaffMember(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Red700)
                ) { Text("होय, हटवा") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("रद्द करा") }
            }
        )
    }
}
