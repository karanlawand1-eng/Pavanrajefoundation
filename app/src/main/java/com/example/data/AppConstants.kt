package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BranchOption(val code: String, val label: String)
data class DocItemDef(val key: String, val label: String)
data class FollowupStageDef(val key: String, val shortLabel: String, val fullTitle: String, val daysOffset: Int)

object AppConstants {
    const val ORG_NAME = "पवनराजे फाउंडेशन, धाराशिव"
    const val ORG_ADDRESS = "पवनराजे कॉम्प्लेक्स, छत्रपती संभाजीनगर रोड, धाराशिव"
    const val OFFICIAL_NUM_1 = "9145066909"
    const val OFFICIAL_NUM_2 = "9158066909"
    const val OFFICIAL_HELPLINE = "$OFFICIAL_NUM_1 / $OFFICIAL_NUM_2"
    const val FREE_SERVICE_NOTICE = "\"शासकीय योजना मार्गदर्शन, नोंदणी व संदर्भ सेवा पूर्णपणे निःशुल्क आहे.\""

    val BRANCH_OPTIONS = listOf(
        BranchOption("DHR", "धाराशिव"),
        BranchOption("KLB", "कळंब"),
        BranchOption("BHM", "भूम"),
        BranchOption("TLJ", "तुळजापूर"),
        BranchOption("UMR", "उमरगा"),
        BranchOption("LHR", "लोहारा"),
        BranchOption("WSH", "वाशी"),
        BranchOption("PRD", "परंडा"),
        BranchOption("TER", "विशेष शिबिर - तेर")
    )

    val REG_TYPES = listOf("आरोग्य शिबिर", "दैनंदिन कार्यालय", "फिरती सेवा / घरभेट")
    val TALUKA_LIST = listOf("धाराशिव", "कळंब", "भूम", "तुळजापूर", "उमरगा", "लोहारा", "वाशी", "परंडा", "इतर")
    val GENDER_LIST = listOf("पु.", "स्त्री", "इतर")
    val SOURCE_LIST = listOf("थेट", "आशा/अंगणवाडी", "ग्रामपंचायत", "योजना मित्र")
    val PRIORITY_GROUPS = listOf("ज्येष्ठ नागरिक", "दिव्यांग", "विद्यार्थी", "महिला", "BPL")
    val SCHEME_LIST = listOf(
        "PM-JAY / MJPJAY",
        "आयुष्मान वय वंदना",
        "मुख्यमंत्री सहाय्यता निधी (CMRF)",
        "शासकीय रुग्णालय उपचार",
        "दिव्यांग प्रमाणपत्र / UDID",
        "श्रवणयंत्र / ट्रायसिकल (CSR)",
        "इतर"
    )
    val SERVICE_NEEDED_LIST = listOf(
        "मोफत तपासणी",
        "कॅशलेस शस्त्रक्रिया",
        "चॅरिटी बेड",
        "सहाय्यक साहित्य",
        "अर्ज / दाखला मार्गदर्शन"
    )
    val PRIORITY_LEVELS = listOf("नियमित", "मध्यम", "तातडीचे")
    val CASE_STATUS_LIST = listOf(
        "प्रक्रिया सुरू",
        "लाभ पूर्ण व समाधानी",
        "वाढीव मुदत",
        "अन्यत्र संदर्भित",
        "अपात्र/नकार"
    )
    val DOC_STATUS_OPTIONS = listOf("आहे", "अपूर्ण", "लागू नाही")
    val FOLLOWUP_MODES = listOf("कॉल", "भेट", "घरभेट")

    val DOC_ITEMS = listOf(
        DocItemDef("aadhaar", "१. आधार कार्ड (लाभार्थी)"),
        DocItemDef("ration", "२. रेशन कार्ड (पिवळे/केशरी/अंत्योदय)"),
        DocItemDef("ayushman", "३. आयुष्मान / MJPJAY कार्ड"),
        DocItemDef("incomeCert", "४. उत्पन्नाचा दाखला (तहसीलदार)"),
        DocItemDef("medicalReport", "५. वैद्यकीय अहवाल / प्रिस्क्रिप्शन"),
        DocItemDef("udid", "६. दिव्यांग प्रमाणपत्र / UDID कार्ड"),
        DocItemDef("bonafide", "७. शाळा बोनाफाईड / फोटो"),
        DocItemDef("bankOrOther", "८. बँक पासबुक / इतर")
    )

    val FOLLOWUP_STAGES = listOf(
        FollowupStageDef("d1_3", "दिवस १–३", "दिवस १–३ (पहिला संपर्क / प्रवेश)", 3),
        FollowupStageDef("d7", "दिवस ७", "दिवस ७ (प्रक्रिया / शस्त्रक्रिया)", 7),
        FollowupStageDef("d15", "दिवस १५", "दिवस १५ (प्रकृती / मंजुरी चौकशी)", 15),
        FollowupStageDef("d30", "दिवस ३०", "दिवस ३० (घरभेट / अंतिम अभिप्राय)", 30)
    )

    fun branchLabel(code: String): String =
        BRANCH_OPTIONS.firstOrNull { it.code == code }?.label ?: code

    fun defaultDocsMap(): Map<String, String> =
        DOC_ITEMS.associate { it.key to "लागू नाही" }

    fun todayISO(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun addDaysISO(baseISO: String, days: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = try {
            sdf.parse(baseISO) ?: Date()
        } catch (_: Exception) {
            Date()
        }
        cal.add(Calendar.DAY_OF_YEAR, days)
        return sdf.format(cal.time)
    }

    fun formatDateMR(iso: String): String {
        if (iso.isBlank()) return "—"
        val parts = iso.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
    }

    fun buildWhatsAppRegMessage(b: Beneficiary): String {
        val allSchemes = (b.schemes + listOfNotNull(b.otherScheme.takeIf { it.isNotBlank() }))
            .joinToString(", ")
            .ifBlank { "शासकीय योजना मार्गदर्शन" }
        val missing = b.missingDocsLabels()
        val docLines = if (missing.isNotEmpty()) {
            missing.mapIndexed { idx, label -> "${idx + 1}) $label" }.joinToString("\n")
        } else {
            "सर्व आवश्यक कागदपत्रे उपलब्ध आहेत."
        }
        return """
नमस्कार ${b.fullName} जी,
$ORG_NAME मार्फत आपली नोंदणी झाली आहे.
संदर्भ क्र.: ${b.refId}
योजना/उपक्रम: $allSchemes

पुढील प्रक्रियेसाठी कागदपत्र स्थिती:
$docLines

कृपया अपूर्ण कागदपत्रे तयार झाल्यावर या क्रमांकावर फोटो पाठवा किंवा आमच्याशी संपर्क साधा.
ही सेवा पूर्णपणे निःशुल्क आहे.
हेल्पलाईन: $OFFICIAL_HELPLINE
— $ORG_NAME
        """.trimIndent()
    }

    fun buildWhatsApp30DayMessage(b: Beneficiary): String = """
नमस्कार ${b.fullName} जी,
पवनराजे फाउंडेशन (संदर्भ क्र.: ${b.refId}) तर्फे आपल्याला मिळालेल्या सेवेला आज ३० दिवस पूर्ण होत आहेत.
सध्या आपली/कुटुंबातील सदस्याची प्रकृती कशी आहे? आपल्याला काही अडचण किंवा पुढील मदतीची गरज असल्यास कृपया या संदेशाला उत्तर द्या किंवा $OFFICIAL_HELPLINE वर कॉल करा.
आमच्या सेवेबद्दल आपला अनुभव १ ते ५ मध्ये कळवावा.
— $ORG_NAME
    """.trimIndent()
}
