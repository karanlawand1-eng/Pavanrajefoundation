package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class FoundationRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("कृपया प्रथम Google खात्याने लॉगिन करा.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)
    private fun beneficiariesCol(uid: String) = userDocRef(uid).collection("beneficiaries")
    private fun staffCol(uid: String) = userDocRef(uid).collection("staff")
    private fun countersCol(uid: String) = userDocRef(uid).collection("counters")

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDocRef(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(displayName: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val ref = userDocRef(uid)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(120),
                    "branchCode" to "DHR",
                    "letterheadMode" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        branchCode: String? = null,
        letterheadMode: Boolean? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val ref = userDocRef(uid)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            branchCode?.let { updates["branchCode"] = it.take(12) }
            letterheadMode?.let { updates["letterheadMode"] = it }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeBeneficiaries(): Flow<List<Beneficiary>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/beneficiaries"
        emitAll(
            beneficiariesCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Beneficiary::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.regDate + "_" + it.refId }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStaff(): Flow<List<StaffMember>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/staff"
        emitAll(
            staffCol(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createBeneficiary(draft: BeneficiaryDraft): Result<Beneficiary> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/beneficiaries"
        return try {
            val uid = requireUserId()
            val cleanCode = draft.effectiveBranchCode.ifBlank { "DHR" }.take(12)
            val year = draft.regDate.take(4).toLongOrNull()?.coerceIn(2000L, 2100L) ?: 2026L
            val counterKey = "${cleanCode}_${year}"
            val counterRef = countersCol(uid).document(counterKey)
            val benRef = beneficiariesCol(uid).document()
            path = benRef.path

            val defaultFollowups = AppConstants.FOLLOWUP_STAGES.associate { stage ->
                stage.key to mapOf(
                    "dueDate" to AppConstants.addDaysISO(draft.regDate, stage.daysOffset),
                    "doneDate" to "",
                    "mode" to "कॉल",
                    "note" to "",
                    "done" to false,
                    "byStaff" to "",
                    "satisfaction" to 0L,
                    "cardGiven" to false
                )
            }

            val cleanMobile = draft.mobile.filter { it.isDigit() }.take(15)
            require(cleanMobile.length >= 10) { "अचूक १०-अंकी मोबाईल क्रमांक टाका." }
            require(draft.fullName.isNotBlank()) { "लाभार्थीचे पूर्ण नाव आवश्यक आहे." }
            require(draft.village.isNotBlank()) { "गावाचे नाव आवश्यक आहे." }

            val issuedSeq = db.runTransaction { tx ->
                val snap = tx.get(counterRef)
                val nextSeq = if (snap.exists()) {
                    ((snap.getLong("seq") ?: 0L) + 1L).coerceAtLeast(1L)
                } else 1L
                val refId = "PF/$cleanCode/$year/${nextSeq.toString().padStart(4, '0')}"

                if (snap.exists()) {
                    tx.update(
                        counterRef,
                        mapOf("seq" to nextSeq, "updatedAt" to FieldValue.serverTimestamp())
                    )
                } else {
                    tx.set(
                        counterRef,
                        mapOf(
                            "seq" to nextSeq,
                            "branchCode" to cleanCode,
                            "year" to year,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val ageNum = draft.ageText.toLongOrNull()?.coerceIn(0L, 130L) ?: 0L
                val docsMap = AppConstants.DOC_ITEMS.associate { it.key to (draft.docs[it.key] ?: "लागू नाही") }
                val payload = mapOf(
                    "refId" to refId,
                    "branchCode" to cleanCode,
                    "year" to year,
                    "seq" to nextSeq,
                    "regDate" to draft.regDate.take(20),
                    "regType" to draft.regType.take(80),
                    "campName" to draft.campName.trim().take(150),
                    "taluka" to draft.taluka.take(60),
                    "village" to draft.village.trim().take(120),
                    "fullName" to draft.fullName.trim().take(150),
                    "age" to ageNum,
                    "gender" to draft.gender.take(30),
                    "mobile" to cleanMobile,
                    "altName" to draft.altName.trim().take(120),
                    "altMobile" to draft.altMobile.filter { it.isDigit() }.take(15),
                    "priorityGroups" to draft.priorityGroups.toList().take(10),
                    "source" to draft.source.take(60),
                    "problemDesc" to draft.problemDesc.trim().take(1500),
                    "schemes" to draft.schemes.toList().take(15),
                    "otherScheme" to draft.otherScheme.trim().take(150),
                    "serviceNeeded" to draft.serviceNeeded.take(100),
                    "priorityLevel" to draft.priorityLevel,
                    "referredTo" to draft.referredTo.trim().take(200),
                    "officerOrDoctor" to draft.officerOrDoctor.trim().take(150),
                    "referralLetterNo" to draft.referralLetterNo.trim().take(100),
                    "arogyaMitraInfo" to draft.arogyaMitraInfo.trim().take(200),
                    "docs" to docsMap,
                    "otherDocName" to draft.otherDocName.trim().take(150),
                    "docsStatus" to draft.docsStatus,
                    "docsDueDate" to draft.docsDueDate.take(20),
                    "assignedStaffId" to draft.assignedStaffId.take(128),
                    "assignedStaffName" to draft.assignedStaffName.take(150),
                    "consentGiven" to draft.consentGiven,
                    "followups" to defaultFollowups,
                    "caseStatus" to "प्रक्रिया सुरू",
                    "closureReason" to "",
                    "aiSummary" to draft.aiSummary.trim().take(2500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(benRef, payload)
                Pair(nextSeq, refId)
            }.await()

            val created = Beneficiary(
                id = benRef.id,
                refId = issuedSeq.second,
                branchCode = cleanCode,
                year = year,
                seq = issuedSeq.first,
                regDate = draft.regDate,
                regType = draft.regType,
                campName = draft.campName.trim(),
                taluka = draft.taluka,
                village = draft.village.trim(),
                fullName = draft.fullName.trim(),
                age = draft.ageText.toLongOrNull()?.coerceIn(0L, 130L) ?: 0L,
                gender = draft.gender,
                mobile = cleanMobile,
                altName = draft.altName.trim(),
                altMobile = draft.altMobile.filter { it.isDigit() },
                priorityGroups = draft.priorityGroups.toList(),
                source = draft.source,
                problemDesc = draft.problemDesc.trim(),
                schemes = draft.schemes.toList(),
                otherScheme = draft.otherScheme.trim(),
                serviceNeeded = draft.serviceNeeded,
                priorityLevel = draft.priorityLevel,
                referredTo = draft.referredTo.trim(),
                officerOrDoctor = draft.officerOrDoctor.trim(),
                referralLetterNo = draft.referralLetterNo.trim(),
                arogyaMitraInfo = draft.arogyaMitraInfo.trim(),
                docs = draft.docs,
                otherDocName = draft.otherDocName.trim(),
                docsStatus = draft.docsStatus,
                docsDueDate = draft.docsDueDate,
                assignedStaffId = draft.assignedStaffId,
                assignedStaffName = draft.assignedStaffName,
                consentGiven = draft.consentGiven,
                followups = defaultFollowups,
                caseStatus = "प्रक्रिया सुरू",
                aiSummary = draft.aiSummary.trim()
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBeneficiary(draft: BeneficiaryDraft): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/beneficiaries/${draft.id}"
        return try {
            val uid = requireUserId()
            require(draft.id.isNotBlank()) { "नोंद आयडी रिकामा आहे." }
            val cleanMobile = draft.mobile.filter { it.isDigit() }.take(15)
            require(cleanMobile.length >= 10) { "अचूक १०-अंकी मोबाईल क्रमांक टाका." }
            val ref = beneficiariesCol(uid).document(draft.id)
            path = ref.path
            val ageNum = draft.ageText.toLongOrNull()?.coerceIn(0L, 130L) ?: 0L
            val docsMap = AppConstants.DOC_ITEMS.associate { it.key to (draft.docs[it.key] ?: "लागू नाही") }

            val updates = mapOf(
                "regDate" to draft.regDate.take(20),
                "regType" to draft.regType.take(80),
                "campName" to draft.campName.trim().take(150),
                "taluka" to draft.taluka.take(60),
                "village" to draft.village.trim().take(120),
                "fullName" to draft.fullName.trim().take(150),
                "age" to ageNum,
                "gender" to draft.gender.take(30),
                "mobile" to cleanMobile,
                "altName" to draft.altName.trim().take(120),
                "altMobile" to draft.altMobile.filter { it.isDigit() }.take(15),
                "priorityGroups" to draft.priorityGroups.toList().take(10),
                "source" to draft.source.take(60),
                "problemDesc" to draft.problemDesc.trim().take(1500),
                "schemes" to draft.schemes.toList().take(15),
                "otherScheme" to draft.otherScheme.trim().take(150),
                "serviceNeeded" to draft.serviceNeeded.take(100),
                "priorityLevel" to draft.priorityLevel,
                "referredTo" to draft.referredTo.trim().take(200),
                "officerOrDoctor" to draft.officerOrDoctor.trim().take(150),
                "referralLetterNo" to draft.referralLetterNo.trim().take(100),
                "arogyaMitraInfo" to draft.arogyaMitraInfo.trim().take(200),
                "docs" to docsMap,
                "otherDocName" to draft.otherDocName.trim().take(150),
                "docsStatus" to draft.docsStatus,
                "docsDueDate" to draft.docsDueDate.take(20),
                "assignedStaffId" to draft.assignedStaffId.take(128),
                "assignedStaffName" to draft.assignedStaffName.take(150),
                "consentGiven" to draft.consentGiven,
                "aiSummary" to draft.aiSummary.trim().take(2500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFollowups(
        beneficiaryId: String,
        followups: Map<String, Map<String, Any>>,
        caseStatus: String,
        closureReason: String,
        aiSummary: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/beneficiaries/$beneficiaryId"
        return try {
            val uid = requireUserId()
            val ref = beneficiariesCol(uid).document(beneficiaryId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "followups" to followups,
                "caseStatus" to caseStatus,
                "closureReason" to closureReason.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            aiSummary?.let { updates["aiSummary"] = it.trim().take(2500) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBeneficiary(id: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/beneficiaries/$id"
        return try {
            val uid = requireUserId()
            val ref = beneficiariesCol(uid).document(id)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStaff(
        id: String?,
        name: String,
        mobile: String,
        roleLabel: String,
        branchCode: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff"
        return try {
            val uid = requireUserId()
            val cleanMobile = mobile.filter { it.isDigit() }.take(15)
            require(cleanMobile.length >= 10) { "अचूक १०-अंकी मोबाईल क्रमांक टाका." }
            require(name.isNotBlank()) { "कर्मचाऱ्याचे नाव आवश्यक आहे." }

            if (id.isNullOrBlank()) {
                val ref = staffCol(uid).document()
                path = ref.path
                ref.set(
                    mapOf(
                        "name" to name.trim().take(120),
                        "mobile" to cleanMobile,
                        "roleLabel" to roleLabel.trim().take(100),
                        "branchCode" to branchCode.take(12),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val ref = staffCol(uid).document(id)
                path = ref.path
                ref.update(
                    mapOf(
                        "name" to name.trim().take(120),
                        "mobile" to cleanMobile,
                        "roleLabel" to roleLabel.trim().take(100),
                        "branchCode" to branchCode.take(12),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStaffActive(id: String, active: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff/$id"
        return try {
            val uid = requireUserId()
            val ref = staffCol(uid).document(id)
            path = ref.path
            ref.update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStaff(id: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff/$id"
        return try {
            val uid = requireUserId()
            val ref = staffCol(uid).document(id)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importJsonBackupMerge(jsonString: String): Result<Pair<Int, Int>> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val root = JSONObject(jsonString)
            val bens = root.optJSONArray("beneficiaries") ?: JSONArray()
            val stfs = root.optJSONArray("staff") ?: JSONArray()
            var importedBen = 0
            var importedStf = 0

            for (i in 0 until bens.length()) {
                val obj = bens.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").replace(Regex("[^a-zA-Z0-9_\\-]"), "")
                val docRef = if (rawId.isNotBlank()) beneficiariesCol(uid).document(rawId) else beneficiariesCol(uid).document()
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) continue

                val docsObj = obj.optJSONObject("docs")
                val docsMap = AppConstants.DOC_ITEMS.associate { d ->
                    d.key to (docsObj?.optString(d.key, "लागू नाही") ?: "लागू नाही")
                }

                val regDate = obj.optString("regDate", AppConstants.todayISO()).ifBlank { AppConstants.todayISO() }
                val fuObj = obj.optJSONObject("followups")
                val fuMap = AppConstants.FOLLOWUP_STAGES.associate { stage ->
                    val s = fuObj?.optJSONObject(stage.key)
                    stage.key to mapOf(
                        "dueDate" to (s?.optString("dueDate") ?: AppConstants.addDaysISO(regDate, stage.daysOffset)),
                        "doneDate" to (s?.optString("doneDate") ?: ""),
                        "mode" to (s?.optString("mode") ?: "कॉल"),
                        "note" to (s?.optString("note") ?: ""),
                        "done" to (s?.optBoolean("done") ?: false),
                        "byStaff" to (s?.optString("byStaff") ?: ""),
                        "satisfaction" to (s?.optLong("satisfaction") ?: 0L),
                        "cardGiven" to (s?.optBoolean("cardGiven") ?: false)
                    )
                }

                val pGroups = obj.optJSONArray("priorityGroups")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                } ?: emptyList()
                val scList = obj.optJSONArray("schemes")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                } ?: emptyList()

                val mobile = obj.optString("mobile").filter { it.isDigit() }.take(15)
                if (mobile.length < 10) continue
                val fullName = obj.optString("fullName").trim()
                if (fullName.isBlank()) continue

                val rawPriority = obj.optString("priorityLevel", "नियमित")
                val priority = if (rawPriority in AppConstants.PRIORITY_LEVELS) rawPriority else "नियमित"
                val rawDocsStatus = obj.optString("docsStatus", "सर्व पूर्ण")
                val docsStatus = if (rawDocsStatus in listOf("अपूर्ण", "सर्व पूर्ण")) rawDocsStatus else "सर्व पूर्ण"
                val rawCaseStatus = obj.optString("caseStatus", "प्रक्रिया सुरू")
                val caseStatus = if (rawCaseStatus in AppConstants.CASE_STATUS_LIST) rawCaseStatus else "प्रक्रिया सुरू"

                docRef.set(
                    mapOf(
                        "refId" to obj.optString("refId", "PF/DHR/2026/0001").take(40),
                        "branchCode" to obj.optString("branchCode", "DHR").ifBlank { "DHR" }.take(12),
                        "year" to obj.optLong("year", 2026L).coerceIn(2000L, 2100L),
                        "seq" to obj.optLong("seq", 1L).coerceAtLeast(1L),
                        "regDate" to regDate.take(20),
                        "regType" to obj.optString("regType", "आरोग्य शिबिर").ifBlank { "आरोग्य शिबिर" }.take(80),
                        "campName" to obj.optString("campName", "").take(150),
                        "taluka" to obj.optString("taluka", "धाराशिव").ifBlank { "धाराशिव" }.take(60),
                        "village" to obj.optString("village", "-").ifBlank { "-" }.take(120),
                        "fullName" to fullName.take(150),
                        "age" to obj.optLong("age", 0L).coerceIn(0L, 130L),
                        "gender" to obj.optString("gender", "पु.").ifBlank { "पु." }.take(30),
                        "mobile" to mobile,
                        "altName" to obj.optString("altName", "").take(120),
                        "altMobile" to obj.optString("altMobile", "").filter { it.isDigit() }.take(15),
                        "priorityGroups" to pGroups.take(10),
                        "source" to obj.optString("source", "थेट").take(60),
                        "problemDesc" to obj.optString("problemDesc", "").take(1500),
                        "schemes" to scList.take(15),
                        "otherScheme" to obj.optString("otherScheme", "").take(150),
                        "serviceNeeded" to obj.optString("serviceNeeded", "मोफत तपासणी").take(100),
                        "priorityLevel" to priority,
                        "referredTo" to obj.optString("referredTo", "").take(200),
                        "officerOrDoctor" to obj.optString("officerOrDoctor", "").take(150),
                        "referralLetterNo" to obj.optString("referralLetterNo", "").take(100),
                        "arogyaMitraInfo" to obj.optString("arogyaMitraInfo", "").take(200),
                        "docs" to docsMap,
                        "otherDocName" to obj.optString("otherDocName", "").take(150),
                        "docsStatus" to docsStatus,
                        "docsDueDate" to obj.optString("docsDueDate", "").take(20),
                        "assignedStaffId" to obj.optString("assignedStaffId", "").take(128),
                        "assignedStaffName" to obj.optString("assignedStaffName", "").take(150),
                        "consentGiven" to obj.optBoolean("consentGiven", true),
                        "followups" to fuMap,
                        "caseStatus" to caseStatus,
                        "closureReason" to obj.optString("closureReason", "").take(500),
                        "aiSummary" to obj.optString("aiSummary", "").take(2500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                importedBen++
            }

            for (i in 0 until stfs.length()) {
                val obj = stfs.optJSONObject(i) ?: continue
                val rawId = obj.optString("id").replace(Regex("[^a-zA-Z0-9_\\-]"), "")
                val docRef = if (rawId.isNotBlank()) staffCol(uid).document(rawId) else staffCol(uid).document()
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) continue

                val name = obj.optString("name").trim()
                val mobile = obj.optString("mobile").filter { it.isDigit() }.take(15)
                if (name.isBlank() || mobile.length < 10) continue

                docRef.set(
                    mapOf(
                        "name" to name.take(120),
                        "mobile" to mobile,
                        "roleLabel" to obj.optString("roleLabel", "").take(100),
                        "branchCode" to obj.optString("branchCode", "DHR").ifBlank { "DHR" }.take(12),
                        "active" to obj.optBoolean("active", true),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                importedStf++
            }

            Result.success(Pair(importedBen, importedStf))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/import")
            Result.failure(e)
        }
    }
}
