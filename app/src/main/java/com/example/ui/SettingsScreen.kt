package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppConstants
import com.example.data.UiState
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.Saffron100
import com.example.ui.theme.Saffron50
import com.example.ui.theme.Saffron600
import com.example.ui.theme.Saffron700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.utils.PrintAndExportUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SettingsScreen(
    viewModel: FoundationViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val benState by viewModel.beneficiariesState.collectAsStateWithLifecycle()
    val staffState by viewModel.staffState.collectAsStateWithLifecycle()
    val currentUser = Firebase.auth.currentUser

    val beneficiaries = (benState as? UiState.Success)?.data ?: emptyList()
    val staffList = (staffState as? UiState.Success)?.data ?: emptyList()

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = PrintAndExportUtils.buildJsonBackupString(beneficiaries, staffList)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                viewModel.notifyMessage("JSON बॅकअप यशस्वीरित्या जतन झाला!")
            } catch (_: Exception) {
                viewModel.notifyMessage("JSON बॅकअप जतन करताना त्रुटी आली.")
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    viewModel.importBackupJson(json)
                }
            } catch (_: Exception) {
                viewModel.notifyMessage("बॅकअप फाईल वाचता आली नाही.")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("सेटिंग्ज, प्रिंट व बॅकअप", style = MaterialTheme.typography.headlineSmall, color = Navy900)
        }

        // Account Card
        item {
            SectionCard(title = "१. लॉगिन खाते (Google)") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.AccountCircle, null, tint = Navy800, modifier = Modifier.size(38.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.displayName ?: "अधिकृत वापरकर्ता",
                                style = MaterialTheme.typography.titleMedium,
                                color = Slate900
                            )
                            Text(
                                text = currentUser?.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                        }
                    }
                    MarathiDropdownField(
                        label = "डिफॉल्ट शाखा कोड",
                        selectedValue = profile?.branchCode ?: "DHR",
                        options = AppConstants.BRANCH_OPTIONS.map { it.code to "${it.code} — ${it.label}" },
                        onSelect = { viewModel.updateDefaultBranch(it) }
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Red700.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Red50,
                            contentColor = Red700
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("settings_logout_button")
                    ) {
                        Icon(Icons.Default.Logout, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("खात्यातून बाहेर पडा (लॉगआउट)")
                    }
                }
            }
        }

        // Print & Letterhead Mode
        item {
            SectionCard(title = "२. प्रिंट / A4 PDF सेटिंग्ज") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "लेटरहेड प्रिंट मोड (७.६ सेमी वरची जागा रिकामी)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Slate900
                                )
                                Text(
                                    "प्री-प्रिंटेड लेटरहेडवर एक-पानी लाभार्थी फॉर्म प्रिंट करण्यासाठी हा पर्याय सुरू करा.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate600
                                )
                            }
                            Switch(
                                checked = profile?.letterheadMode ?: false,
                                onCheckedChange = { viewModel.toggleLetterheadMode(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = Navy800),
                                modifier = Modifier.testTag("settings_letterhead_switch")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { PrintAndExportUtils.printConsolidatedReportA4(context, beneficiaries) },
                            colors = ButtonDefaults.buttonColors(containerColor = Saffron600),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF अहवाल", style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { PrintAndExportUtils.shareCsvExcelReport(context, beneficiaries) },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.TableChart, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel / CSV", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // JSON Backup & Restore
        item {
            SectionCard(title = "३. डेटा बॅकअप व रिस्टोर (JSON)") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "सर्व लाभार्थी (${beneficiaries.size}) आणि कर्मचारी (${staffList.size}) नोंदींचा बॅकअप जतन करा किंवा जुन्या फाईलमधून सुरक्षित मर्ज रिस्टोर करा.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate700
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                exportJsonLauncher.launch("pawanraje_backup_${AppConstants.todayISO()}.json")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("बॅकअप घ्या", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                importJsonLauncher.launch(arrayOf("application/json", "text/*"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("रिस्टोर करा", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Official Helpline & Privacy
        item {
            SectionCard(title = "४. अधिकृत संपर्क व गोपनीयता नियम") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(AppConstants.ORG_NAME, style = MaterialTheme.typography.titleSmall, color = Navy900)
                    Text(AppConstants.ORG_ADDRESS, style = MaterialTheme.typography.bodySmall, color = Slate600)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { PrintAndExportUtils.dialPhone(context, AppConstants.OFFICIAL_NUM_1) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Phone, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppConstants.OFFICIAL_NUM_1, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { PrintAndExportUtils.dialPhone(context, AppConstants.OFFICIAL_NUM_2) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Phone, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppConstants.OFFICIAL_NUM_2, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        color = Saffron50,
                        border = BorderStroke(1.dp, Saffron100),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${AppConstants.FREE_SERVICE_NOTICE} लाभार्थींची कागदपत्रे व माहिती फक्त अधिकृत समन्वयासाठीच वापरावी.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Saffron700,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
