package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Html
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.AppConstants
import com.example.data.Beneficiary
import com.example.data.StaffMember
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

object PrintAndExportUtils {

    private fun esc(s: String?): String = Html.escapeHtml(s.orEmpty())

    fun dialPhone(context: Context, phone: String) {
        val clean = phone.filter { it.isDigit() }
        if (clean.length < 10) {
            Toast.makeText(context, "वैध मोबाईल क्रमांक उपलब्ध नाही.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        context.startActivity(intent)
    }

    fun openWhatsApp(context: Context, phone: String, message: String) {
        val clean = phone.filter { it.isDigit() }
        if (clean.length < 10) {
            Toast.makeText(context, "वैध मोबाईल क्रमांक उपलब्ध नाही.", Toast.LENGTH_SHORT).show()
            return
        }
        val fullPhone = if (clean.length == 10) "91$clean" else clean
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$fullPhone?text=$encoded")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            Toast.makeText(context, "WhatsApp उघडता आले नाही.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareCsvExcelReport(context: Context, list: List<Beneficiary>) {
        if (list.isEmpty()) {
            Toast.makeText(context, "एक्सपोर्ट करण्यासाठी कोणतीही नोंद उपलब्ध नाही.", Toast.LENGTH_SHORT).show()
            return
        }
        val headers = listOf(
            "संदर्भ क्र.", "नोंदणी दिनांक", "शाखा / शिबिर", "तालुका", "गाव",
            "लाभार्थीचे नाव", "वय / लिंग", "मोबाईल क्र.", "योजना", "प्राधान्य",
            "कागदपत्र स्थिती", "जबाबदार कर्मचारी", "दिवस १-३ फॉलोअप", "दिवस ७ फॉलोअप",
            "दिवस १५ फॉलोअप", "दिवस ३० फॉलोअप", "समाधान स्कोअर", "केस स्थिती"
        )
        fun csvCell(v: String) = "\"${v.replace("\"", "\"\"")}\""
        fun fmtFu(b: Beneficiary, key: String): String {
            val s = b.stage(key)
            return if (s.done) "पूर्ण (${AppConstants.formatDateMR(s.doneDate)}) ${s.note}"
            else "प्रलंबित (${AppConstants.formatDateMR(s.dueDate)})"
        }

        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for crisp Marathi in Excel
        sb.appendLine(headers.joinToString(","))
        list.forEach { b ->
            val allSchemes = (b.schemes + listOfNotNull(b.otherScheme.takeIf { it.isNotBlank() })).joinToString(", ")
            val row = listOf(
                b.refId,
                AppConstants.formatDateMR(b.regDate),
                "${b.branchCode} - ${b.campName}",
                b.taluka,
                b.village,
                b.fullName,
                "${if (b.age > 0L) b.age else ""} / ${b.gender}",
                b.mobile,
                allSchemes,
                b.priorityLevel,
                b.docsStatus,
                b.assignedStaffName,
                fmtFu(b, "d1_3"),
                fmtFu(b, "d7"),
                fmtFu(b, "d15"),
                fmtFu(b, "d30"),
                b.day30Satisfaction().takeIf { it > 0 }?.toString().orEmpty(),
                b.caseStatus
            )
            sb.appendLine(row.joinToString(",") { csvCell(it) })
        }

        shareCacheFile(
            context = context,
            fileName = "pawanraje_report_${AppConstants.todayISO()}.csv",
            mimeType = "text/csv",
            content = sb.toString(),
            chooserTitle = "Excel / CSV अहवाल शेअर करा"
        )
    }

    fun buildJsonBackupString(
        beneficiaries: List<Beneficiary>,
        staff: List<StaffMember>
    ): String {
        val root = JSONObject()
        root.put("exportedAt", AppConstants.todayISO())
        root.put("organization", AppConstants.ORG_NAME)
        root.put("helpline", AppConstants.OFFICIAL_HELPLINE)

        val benArr = JSONArray()
        beneficiaries.forEach { b ->
            val obj = JSONObject()
            obj.put("id", b.id)
            obj.put("refId", b.refId)
            obj.put("branchCode", b.branchCode)
            obj.put("year", b.year)
            obj.put("seq", b.seq)
            obj.put("regDate", b.regDate)
            obj.put("regType", b.regType)
            obj.put("campName", b.campName)
            obj.put("taluka", b.taluka)
            obj.put("village", b.village)
            obj.put("fullName", b.fullName)
            obj.put("age", b.age)
            obj.put("gender", b.gender)
            obj.put("mobile", b.mobile)
            obj.put("altName", b.altName)
            obj.put("altMobile", b.altMobile)
            obj.put("priorityGroups", JSONArray(b.priorityGroups))
            obj.put("source", b.source)
            obj.put("problemDesc", b.problemDesc)
            obj.put("schemes", JSONArray(b.schemes))
            obj.put("otherScheme", b.otherScheme)
            obj.put("serviceNeeded", b.serviceNeeded)
            obj.put("priorityLevel", b.priorityLevel)
            obj.put("referredTo", b.referredTo)
            obj.put("officerOrDoctor", b.officerOrDoctor)
            obj.put("referralLetterNo", b.referralLetterNo)
            obj.put("arogyaMitraInfo", b.arogyaMitraInfo)
            obj.put("docs", JSONObject(b.docs))
            obj.put("otherDocName", b.otherDocName)
            obj.put("docsStatus", b.docsStatus)
            obj.put("docsDueDate", b.docsDueDate)
            obj.put("assignedStaffId", b.assignedStaffId)
            obj.put("assignedStaffName", b.assignedStaffName)
            obj.put("consentGiven", b.consentGiven)
            obj.put("caseStatus", b.caseStatus)
            obj.put("closureReason", b.closureReason)
            obj.put("aiSummary", b.aiSummary)
            val fuJson = JSONObject()
            AppConstants.FOLLOWUP_STAGES.forEach { st ->
                val s = b.stage(st.key)
                fuJson.put(
                    st.key,
                    JSONObject().apply {
                        put("dueDate", s.dueDate)
                        put("doneDate", s.doneDate)
                        put("mode", s.mode)
                        put("note", s.note)
                        put("done", s.done)
                        put("byStaff", s.byStaff)
                        put("satisfaction", s.satisfaction)
                        put("cardGiven", s.cardGiven)
                    }
                )
            }
            obj.put("followups", fuJson)
            benArr.put(obj)
        }
        root.put("beneficiaries", benArr)

        val stfArr = JSONArray()
        staff.forEach { s ->
            stfArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("mobile", s.mobile)
                    put("roleLabel", s.roleLabel)
                    put("branchCode", s.branchCode)
                    put("active", s.active)
                }
            )
        }
        root.put("staff", stfArr)
        return root.toString(2)
    }

    private fun shareCacheFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ) {
        try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        } catch (_: Exception) {
            Toast.makeText(context, "फाईल शेअर करताना त्रुटी आली.", Toast.LENGTH_SHORT).show()
        }
    }

    fun printSingleFormA4(context: Context, b: Beneficiary, letterheadMode: Boolean) {
        val header = if (letterheadMode) {
            """<div style="height:7.6cm;width:100%;"></div>"""
        } else {
            """
            <div style="text-align:center;border-bottom:2px solid #1e3a8a;padding-bottom:6px;margin-bottom:8px;">
              <div style="font-size:16pt;font-weight:800;color:#1e3a8a;">${AppConstants.ORG_NAME}</div>
              <div style="font-size:9pt;">${AppConstants.ORG_ADDRESS} | हेल्पलाईन: <strong>${AppConstants.OFFICIAL_HELPLINE}</strong></div>
              <div style="font-size:8.5pt;font-weight:700;color:#b45309;margin-top:2px;">${AppConstants.FREE_SERVICE_NOTICE}</div>
            </div>
            """.trimIndent()
        }

        val docRows = buildString {
            for (i in AppConstants.DOC_ITEMS.indices step 2) {
                val a = AppConstants.DOC_ITEMS[i]
                val bDoc = AppConstants.DOC_ITEMS.getOrNull(i + 1)
                append("<tr>")
                append("<td style='width:36%;'>${esc(a.label)}</td>")
                append("<td style='width:14%;text-align:center;font-weight:700;'>${esc(b.docs[a.key] ?: "लागू नाही")}</td>")
                if (bDoc != null) {
                    append("<td style='width:36%;'>${esc(bDoc.label)}</td>")
                    append("<td style='width:14%;text-align:center;font-weight:700;'>${esc(b.docs[bDoc.key] ?: "लागू नाही")}</td>")
                } else append("<td></td><td></td>")
                append("</tr>")
            }
        }

        val fuRows = AppConstants.FOLLOWUP_STAGES.joinToString("") { def ->
            val s = b.stage(def.key)
            val title = if (def.key == "d30") "${def.shortLabel} (समाधान: ${b.day30Satisfaction().takeIf { it > 0 } ?: "—"}/५)" else def.shortLabel
            val actual = if (s.done) "${AppConstants.formatDateMR(s.doneDate)} (${esc(s.mode)})" else "—"
            "<tr><td>${esc(title)}</td><td style='text-align:center;'>${AppConstants.formatDateMR(s.dueDate)}</td><td style='text-align:center;'>$actual</td><td>${esc(s.note)}</td><td style='text-align:center;'>${esc(s.byStaff)}</td></tr>"
        }

        val html = """
<!DOCTYPE html><html lang="mr"><head><meta charset="UTF-8"/>
<style>
  @page { size: A4 portrait; margin: 8mm; }
  body { font-family: sans-serif; color: #0f172a; font-size: 9pt; margin: 0; padding: 8px; }
  table { width: 100%; border-collapse: collapse; margin-bottom: 6px; }
  th, td { border: 1px solid #334155; padding: 4px 6px; vertical-align: top; }
  th { background: #e2e8f0; text-align: left; font-weight: 700; }
  .sec { background: #1e3a8a; color: #fff; font-weight: 700; padding: 4px 6px; margin-top: 6px; }
  .tear { border-top: 1.5px dashed #0f172a; margin-top: 10px; padding-top: 6px; font-size: 8.5pt; }
</style></head><body>
$header
<table><tr>
  <th>संदर्भ क्र.</th><td><strong>${esc(b.refId)}</strong></td>
  <th>नोंदणी दिनांक</th><td>${AppConstants.formatDateMR(b.regDate)}</td>
  <th>शाखा / शिबिर</th><td>${esc(b.branchCode)} — ${esc(b.campName.ifBlank { AppConstants.branchLabel(b.branchCode) })}</td>
</tr></table>
<div class="sec">१. लाभार्थीची वैयक्तिक व संपर्क माहिती</div>
<table>
  <tr><th>पूर्ण नाव</th><td><strong>${esc(b.fullName)}</strong></td><th>वय / लिंग</th><td>${if (b.age > 0) b.age else "—"} वर्षे / ${esc(b.gender)}</td></tr>
  <tr><th>गाव / तालुका</th><td>${esc(b.village)}, ता. ${esc(b.taluka)}</td><th>मोबाईल क्र.</th><td><strong>${esc(b.mobile)}</strong></td></tr>
  <tr><th>पर्यायी संपर्क</th><td>${esc(b.altName.ifBlank { "—" })} ${if (b.altMobile.isNotBlank()) "(${esc(b.altMobile)})" else ""}</td><th>प्राधान्य गट</th><td>${esc(b.priorityGroups.joinToString(", ").ifBlank { "—" })}</td></tr>
</table>
<div class="sec">२. गरज, योजना व संदर्भ तपशील</div>
<table>
  <tr><th>समस्या / गरज</th><td colspan="3">${esc(b.problemDesc.ifBlank { "—" })}</td></tr>
  <tr><th>लागू योजना</th><td>${esc(b.schemes.joinToString(", ").ifBlank { "—" })} ${esc(b.otherScheme)}</td><th>प्राधान्य स्तर</th><td><strong>${esc(b.priorityLevel)}</strong></td></tr>
  <tr><th>संदर्भित ठिकाण</th><td>${esc(b.referredTo.ifBlank { "—" })}</td><th>संदर्भ पत्र क्र.</th><td>${esc(b.referralLetterNo.ifBlank { "—" })}</td></tr>
</table>
<div class="sec">३. कागदपत्र तपासणी यादी (${esc(b.docsStatus)})</div>
<table>$docRows</table>
<div style="border:1px solid #334155;padding:6px;margin-top:6px;font-size:8.5pt;">
  <strong>संमती:</strong> दिलेली माहिती खरी असून पुढील पाठपुराव्यासाठी व संबंधित रुग्णालय/कार्यालयाशी शेअर करण्यास माझी संमती आहे. ही सेवा पूर्णपणे निःशुल्क आहे.
  <div style="margin-top:18px;display:flex;justify-content:space-between;font-weight:700;">
    <span>लाभार्थी स्वाक्षरी: _________________</span>
    <span>कर्मचारी (${esc(b.assignedStaffName.ifBlank { "_________" })}): _________________</span>
  </div>
</div>
<div class="sec">४. ३०-दिवसांचा फॉलोअप ट्रॅकर (स्थिती: ${esc(b.caseStatus)})</div>
<table><thead><tr><th>टप्पा</th><th>अपेक्षित</th><th>प्रत्यक्ष / माध्यम</th><th>तपशील</th><th>कर्मचारी</th></tr></thead><tbody>$fuRows</tbody></table>
<div class="tear">
  ✂ <strong>लाभार्थी प्रत:</strong> संदर्भ क्र.: <strong>${esc(b.refId)}</strong> | दि.: ${AppConstants.formatDateMR(b.regDate)} | नाव: <strong>${esc(b.fullName)}</strong><br/>
  <strong>अधिकृत हेल्पलाईन: ${AppConstants.OFFICIAL_HELPLINE}</strong> | ही सेवा पूर्णपणे निःशुल्क असून पुढील ३० दिवस आमचा प्रतिनिधी आपल्याशी संपर्क साधेल.
</div>
</body></html>
        """.trimIndent()

        printHtmlDocument(context, "PF_Form_${b.refId.replace("/", "_")}", html)
    }

    fun printConsolidatedReportA4(context: Context, list: List<Beneficiary>) {
        val rows = if (list.isEmpty()) {
            "<tr><td colspan='8' style='text-align:center;'>कोणतीही नोंद नाही</td></tr>"
        } else {
            list.mapIndexed { i, b ->
                """<tr>
                  <td style='text-align:center;'>${i + 1}</td>
                  <td><strong>${esc(b.refId)}</strong></td>
                  <td>${AppConstants.formatDateMR(b.regDate)}</td>
                  <td>${esc(b.fullName)}<br/><span style='font-size:7.5pt;'>${esc(b.mobile)}</span></td>
                  <td>${esc(b.village)}, ${esc(b.taluka)}</td>
                  <td>${esc(b.schemes.joinToString(", ").ifBlank { "—" })}</td>
                  <td style='text-align:center;'>${esc(b.docsStatus)}</td>
                  <td style='text-align:center;'>${esc(b.caseStatus)}</td>
                </tr>"""
            }.joinToString("")
        }

        val html = """
<!DOCTYPE html><html lang="mr"><head><meta charset="UTF-8"/>
<style>
  @page { size: A4 portrait; margin: 8mm; }
  body { font-family: sans-serif; color: #0f172a; font-size: 8.5pt; margin: 0; padding: 8px; }
  table { width: 100%; border-collapse: collapse; }
  th, td { border: 1px solid #334155; padding: 3.5px 5px; vertical-align: top; }
  th { background: #e2e8f0; text-align: left; }
</style></head><body>
<div style="text-align:center;border-bottom:2px solid #1e3a8a;padding-bottom:6px;margin-bottom:8px;">
  <div style="font-size:15pt;font-weight:800;color:#1e3a8a;">${AppConstants.ORG_NAME} — एकत्रित लाभार्थी अहवाल</div>
  <div style="font-size:8.5pt;">${AppConstants.ORG_ADDRESS} | हेल्पलाईन: <strong>${AppConstants.OFFICIAL_HELPLINE}</strong></div>
  <div style="font-size:8pt;margin-top:2px;">प्रिंट दिनांक: ${AppConstants.formatDateMR(AppConstants.todayISO())} | एकूण नोंदी: <strong>${list.size}</strong></div>
</div>
<table>
  <thead><tr><th>#</th><th>संदर्भ क्र.</th><th>दिनांक</th><th>लाभार्थी / मोबाईल</th><th>गाव / तालुका</th><th>योजना</th><th>कागदपत्रे</th><th>स्थिती</th></tr></thead>
  <tbody>$rows</tbody>
</table>
</body></html>
        """.trimIndent()

        printHtmlDocument(context, "PF_Report_${AppConstants.todayISO()}", html)
    }

    private fun printHtmlDocument(context: Context, jobName: String, html: String) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                if (printManager != null) {
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val attrs = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .build()
                    printManager.print(jobName, adapter, attrs)
                } else {
                    Toast.makeText(context, "प्रिंट सेवा उपलब्ध नाही.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
