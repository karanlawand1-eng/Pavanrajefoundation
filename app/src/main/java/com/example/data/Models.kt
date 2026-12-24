package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val branchCode: String = "DHR",
    val letterheadMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val name: String = "",
    val mobile: String = "",
    val roleLabel: String = "",
    val branchCode: String = "DHR",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowupStage(
    val dueDate: String = "",
    val doneDate: String = "",
    val mode: String = "कॉल",
    val note: String = "",
    val done: Boolean = false,
    val byStaff: String = "",
    val satisfaction: Long = 0L,
    val cardGiven: Boolean = false
)

enum class FollowupAlertState {
    OVERDUE, TODAY, OK, CLOSED
}

data class NextPendingFollowup(
    val key: String,
    val label: String,
    val dueDate: String
)

@Keep
@IgnoreExtraProperties
data class Beneficiary(
    @DocumentId val id: String = "",
    val refId: String = "",
    val branchCode: String = "DHR",
    val year: Long = 2026L,
    val seq: Long = 1L,
    val regDate: String = "",
    val regType: String = "आरोग्य शिबिर",
    val campName: String = "",
    val taluka: String = "धाराशिव",
    val village: String = "",
    val fullName: String = "",
    val age: Long = 0L,
    val gender: String = "पु.",
    val mobile: String = "",
    val altName: String = "",
    val altMobile: String = "",
    val priorityGroups: List<String> = emptyList(),
    val source: String = "थेट",
    val problemDesc: String = "",
    val schemes: List<String> = emptyList(),
    val otherScheme: String = "",
    val serviceNeeded: String = "मोफत तपासणी",
    val priorityLevel: String = "नियमित",
    val referredTo: String = "",
    val officerOrDoctor: String = "",
    val referralLetterNo: String = "",
    val arogyaMitraInfo: String = "",
    val docs: Map<String, String> = AppConstants.defaultDocsMap(),
    val otherDocName: String = "",
    val docsStatus: String = "सर्व पूर्ण",
    val docsDueDate: String = "",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val consentGiven: Boolean = false,
    val followups: Map<String, Map<String, Any>> = emptyMap(),
    val caseStatus: String = "प्रक्रिया सुरू",
    val closureReason: String = "",
    val aiSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun stage(key: String): FollowupStage {
        val raw = followups[key] ?: return FollowupStage()
        return FollowupStage(
            dueDate = raw["dueDate"] as? String ?: "",
            doneDate = raw["doneDate"] as? String ?: "",
            mode = raw["mode"] as? String ?: "कॉल",
            note = raw["note"] as? String ?: "",
            done = raw["done"] as? Boolean ?: false,
            byStaff = raw["byStaff"] as? String ?: "",
            satisfaction = (raw["satisfaction"] as? Number)?.toLong() ?: 0L,
            cardGiven = raw["cardGiven"] as? Boolean ?: false
        )
    }

    fun nextPendingFollowup(): NextPendingFollowup? {
        for (def in AppConstants.FOLLOWUP_STAGES) {
            val s = stage(def.key)
            if (!s.done) {
                return NextPendingFollowup(def.key, def.shortLabel, s.dueDate)
            }
        }
        return null
    }

    fun followupAlertState(today: String = AppConstants.todayISO()): FollowupAlertState {
        if (caseStatus == "लाभ पूर्ण व समाधानी" || caseStatus == "अपात्र/नकार") {
            return FollowupAlertState.CLOSED
        }
        val next = nextPendingFollowup() ?: return FollowupAlertState.OK
        if (next.dueDate.isBlank()) return FollowupAlertState.OK
        return when {
            next.dueDate < today -> FollowupAlertState.OVERDUE
            next.dueDate == today -> FollowupAlertState.TODAY
            else -> FollowupAlertState.OK
        }
    }

    fun completedFollowupCount(): Int =
        AppConstants.FOLLOWUP_STAGES.count { stage(it.key).done }

    fun missingDocsLabels(): List<String> =
        AppConstants.DOC_ITEMS
            .filter { docs[it.key] == "अपूर्ण" }
            .map { it.label.replace(Regex("^[^.]+\\.\\s*"), "") }

    fun day30Satisfaction(): Int =
        stage("d30").satisfaction.toInt().coerceIn(0, 5)
}

data class AiSchemeAdvice(
    val summary: String,
    val recommendedSchemes: List<String>,
    val documentTips: List<String>,
    val suggestedPriority: String,
    val nextSteps: List<String>
) {
    fun toFormattedMarathi(): String = buildString {
        appendLine(summary.trim())
        if (recommendedSchemes.isNotEmpty()) {
            appendLine("\nशिफारस केलेल्या योजना:")
            recommendedSchemes.forEach { appendLine("• $it") }
        }
        if (documentTips.isNotEmpty()) {
            appendLine("\nकागदपत्र मार्गदर्शन:")
            documentTips.forEach { appendLine("• $it") }
        }
        if (nextSteps.isNotEmpty()) {
            appendLine("\nपुढील पावले:")
            nextSteps.forEach { appendLine("• $it") }
        }
    }.trim()
}

data class BeneficiaryDraft(
    val id: String = "",
    val refId: String = "",
    val regDate: String = AppConstants.todayISO(),
    val branchCode: String = "DHR",
    val customBranchCode: String = "",
    val regType: String = "आरोग्य शिबिर",
    val campName: String = "",
    val fullName: String = "",
    val ageText: String = "",
    val gender: String = "पु.",
    val taluka: String = "धाराशिव",
    val village: String = "",
    val mobile: String = "",
    val altName: String = "",
    val altMobile: String = "",
    val priorityGroups: Set<String> = emptySet(),
    val source: String = "थेट",
    val problemDesc: String = "",
    val schemes: Set<String> = emptySet(),
    val otherScheme: String = "",
    val serviceNeeded: String = "मोफत तपासणी",
    val priorityLevel: String = "नियमित",
    val referredTo: String = "",
    val officerOrDoctor: String = "",
    val referralLetterNo: String = "",
    val arogyaMitraInfo: String = "",
    val docs: Map<String, String> = AppConstants.defaultDocsMap(),
    val otherDocName: String = "",
    val docsDueDate: String = "",
    val assignedStaffId: String = "",
    val assignedStaffName: String = "",
    val consentGiven: Boolean = false,
    val aiSummary: String = ""
) {
    val docsStatus: String
        get() = if (docs.values.any { it == "अपूर्ण" }) "अपूर्ण" else "सर्व पूर्ण"

    val effectiveBranchCode: String
        get() = if (branchCode == "CUSTOM") {
            customBranchCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(6)
        } else branchCode

    companion object {
        fun fromBeneficiary(b: Beneficiary): BeneficiaryDraft {
            val knownBranch = AppConstants.BRANCH_OPTIONS.any { it.code == b.branchCode }
            return BeneficiaryDraft(
                id = b.id,
                refId = b.refId,
                regDate = b.regDate.ifBlank { AppConstants.todayISO() },
                branchCode = if (knownBranch) b.branchCode else "CUSTOM",
                customBranchCode = if (knownBranch) "" else b.branchCode,
                regType = b.regType.ifBlank { "आरोग्य शिबिर" },
                campName = b.campName,
                fullName = b.fullName,
                ageText = if (b.age > 0L) b.age.toString() else "",
                gender = b.gender.ifBlank { "पु." },
                taluka = b.taluka.ifBlank { "धाराशिव" },
                village = b.village,
                mobile = b.mobile,
                altName = b.altName,
                altMobile = b.altMobile,
                priorityGroups = b.priorityGroups.toSet(),
                source = b.source.ifBlank { "थेट" },
                problemDesc = b.problemDesc,
                schemes = b.schemes.toSet(),
                otherScheme = b.otherScheme,
                serviceNeeded = b.serviceNeeded.ifBlank { "मोफत तपासणी" },
                priorityLevel = b.priorityLevel.ifBlank { "नियमित" },
                referredTo = b.referredTo,
                officerOrDoctor = b.officerOrDoctor,
                referralLetterNo = b.referralLetterNo,
                arogyaMitraInfo = b.arogyaMitraInfo,
                docs = AppConstants.DOC_ITEMS.associate { it.key to (b.docs[it.key] ?: "लागू नाही") },
                otherDocName = b.otherDocName,
                docsDueDate = b.docsDueDate,
                assignedStaffId = b.assignedStaffId,
                assignedStaffName = b.assignedStaffName,
                consentGiven = b.consentGiven,
                aiSummary = b.aiSummary
            )
        }
    }
}

data class DashboardFilters(
    val branchCode: String = "",
    val taluka: String = "",
    val fromDate: String = "",
    val toDate: String = "",
    val scheme: String = "",
    val caseStatus: String = ""
)

enum class RecordFilterChip(val label: String) {
    ALL("सर्व"),
    DUE("आजचे / थकीत फॉलोअप"),
    DOCS("अपूर्ण कागदपत्रे"),
    URGENT("तातडीचे"),
    COMPLETED("लाभ पूर्ण")
}

data class BranchSummaryRow(
    val code: String,
    val label: String,
    val total: Int,
    val incompleteDocs: Int,
    val pendingFollowups: Int,
    val completed: Int,
    val avgSatisfaction: Double?
)
