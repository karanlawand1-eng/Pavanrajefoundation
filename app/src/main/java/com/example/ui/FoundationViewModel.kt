package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiSchemeAdvice
import com.example.data.AiTaskState
import com.example.data.AppConstants
import com.example.data.Beneficiary
import com.example.data.BeneficiaryDraft
import com.example.data.BranchSummaryRow
import com.example.data.DashboardFilters
import com.example.data.FollowupAlertState
import com.example.data.FoundationRepository
import com.example.data.GeminiAiRepository
import com.example.data.RecordFilterChip
import com.example.data.StaffMember
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    DASHBOARD("डॅशबोर्ड"),
    REGISTER("नोंदणी"),
    RECORDS("फॉलोअप"),
    STAFF("कर्मचारी"),
    SETTINGS("सेटिंग्ज")
}

class FoundationViewModel(
    private val repository: FoundationRepository,
    private val aiRepository: GeminiAiRepository,
    private val currentUserName: String
) : ViewModel() {

    private val _activeTab = MutableStateFlow(AppTab.DASHBOARD)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val userProfileState: StateFlow<UserProfile?> = repository.observeUserProfile()
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val beneficiariesState: StateFlow<UiState<List<Beneficiary>>> = repository.observeBeneficiaries()
        .map<List<Beneficiary>, UiState<List<Beneficiary>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            emit(UiState.Error(root.message ?: "लाभार्थी यादी लोड करताना त्रुटी आली."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val staffState: StateFlow<UiState<List<StaffMember>>> = repository.observeStaff()
        .map<List<StaffMember>, UiState<List<StaffMember>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            emit(UiState.Error(root.message ?: "कर्मचारी यादी लोड करताना त्रुटी आली."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _dashboardFilters = MutableStateFlow(DashboardFilters())
    val dashboardFilters: StateFlow<DashboardFilters> = _dashboardFilters.asStateFlow()

    private val _recordSearch = MutableStateFlow("")
    val recordSearch: StateFlow<String> = _recordSearch.asStateFlow()

    private val _recordChip = MutableStateFlow(RecordFilterChip.ALL)
    val recordChip: StateFlow<RecordFilterChip> = _recordChip.asStateFlow()

    private val _draft = MutableStateFlow(BeneficiaryDraft())
    val draft: StateFlow<BeneficiaryDraft> = _draft.asStateFlow()

    private val _isSavingBeneficiary = MutableStateFlow(false)
    val isSavingBeneficiary: StateFlow<Boolean> = _isSavingBeneficiary.asStateFlow()

    private val _createdSuccess = MutableStateFlow<Beneficiary?>(null)
    val createdSuccess: StateFlow<Beneficiary?> = _createdSuccess.asStateFlow()

    private val _selectedDetail = MutableStateFlow<Beneficiary?>(null)
    val selectedDetail: StateFlow<Beneficiary?> = _selectedDetail.asStateFlow()

    private val _aiDashboardState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val aiDashboardState: StateFlow<AiTaskState<String>> = _aiDashboardState.asStateFlow()

    private val _aiSchemeAdviceState = MutableStateFlow<AiTaskState<AiSchemeAdvice>>(AiTaskState.Idle)
    val aiSchemeAdviceState: StateFlow<AiTaskState<AiSchemeAdvice>> = _aiSchemeAdviceState.asStateFlow()

    private val _aiWhatsAppState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val aiWhatsAppState: StateFlow<AiTaskState<String>> = _aiWhatsAppState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserName)
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun openRecordsWithChip(chip: RecordFilterChip) {
        _recordChip.value = chip
        _activeTab.value = AppTab.RECORDS
    }

    fun updateDashboardFilters(transform: (DashboardFilters) -> DashboardFilters) {
        _dashboardFilters.value = transform(_dashboardFilters.value)
    }

    fun resetDashboardFilters() {
        _dashboardFilters.value = DashboardFilters()
    }

    fun updateRecordSearch(q: String) {
        _recordSearch.value = q
    }

    fun selectRecordChip(chip: RecordFilterChip) {
        _recordChip.value = chip
    }

    fun updateDraft(transform: (BeneficiaryDraft) -> BeneficiaryDraft) {
        _draft.value = transform(_draft.value)
    }

    fun resetDraft() {
        val defaultBranch = userProfileState.value?.branchCode ?: "DHR"
        _draft.value = BeneficiaryDraft(branchCode = defaultBranch)
        _aiSchemeAdviceState.value = AiTaskState.Idle
    }

    fun loadForEdit(b: Beneficiary) {
        _selectedDetail.value = null
        _draft.value = BeneficiaryDraft.fromBeneficiary(b)
        _aiSchemeAdviceState.value = AiTaskState.Idle
        _activeTab.value = AppTab.REGISTER
    }

    fun dismissSuccessDialog() {
        _createdSuccess.value = null
    }

    fun openDetail(b: Beneficiary) {
        _selectedDetail.value = b
        _aiWhatsAppState.value = AiTaskState.Idle
        _aiSchemeAdviceState.value = AiTaskState.Idle
    }

    fun closeDetail() {
        _selectedDetail.value = null
        _aiWhatsAppState.value = AiTaskState.Idle
    }

    fun saveBeneficiary() {
        val current = _draft.value
        if (current.fullName.isBlank()) {
            _messages.tryEmit("कृपया लाभार्थीचे पूर्ण नाव टाका.")
            return
        }
        val cleanMobile = current.mobile.filter { it.isDigit() }
        if (cleanMobile.length != 10) {
            _messages.tryEmit("कृपया अचूक १०-अंकी मोबाईल क्रमांक टाका.")
            return
        }
        if (current.village.isBlank()) {
            _messages.tryEmit("कृपया गाव / वस्तीचे नाव टाका.")
            return
        }
        if (current.branchCode == "CUSTOM" && current.effectiveBranchCode.length < 2) {
            _messages.tryEmit("कृपया किमान २ अक्षरांचा कस्टम कोड टाका.")
            return
        }
        if (!current.consentGiven) {
            _messages.tryEmit("कृपया लाभार्थीची संमती चेकबॉक्स निवडा.")
            return
        }

        viewModelScope.launch {
            _isSavingBeneficiary.value = true
            try {
                if (current.id.isBlank()) {
                    val res = repository.createBeneficiary(current)
                    res.onSuccess { created ->
                        _createdSuccess.value = created
                        resetDraft()
                    }.onFailure { err ->
                        _messages.tryEmit(err.localizedMessage ?: "नोंदणी जतन करताना त्रुटी आली.")
                    }
                } else {
                    val res = repository.updateBeneficiary(current)
                    res.onSuccess {
                        _messages.tryEmit("नोंदणी अद्ययावत झाली!")
                        resetDraft()
                        _activeTab.value = AppTab.RECORDS
                    }.onFailure { err ->
                        _messages.tryEmit(err.localizedMessage ?: "बदल जतन करताना त्रुटी आली.")
                    }
                }
            } finally {
                _isSavingBeneficiary.value = false
            }
        }
    }

    fun saveFollowupUpdate(
        beneficiaryId: String,
        followups: Map<String, Map<String, Any>>,
        caseStatus: String,
        closureReason: String,
        aiSummary: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateFollowups(
                beneficiaryId = beneficiaryId,
                followups = followups,
                caseStatus = caseStatus,
                closureReason = closureReason,
                aiSummary = aiSummary
            )
            res.onSuccess {
                _messages.tryEmit("फॉलोअप माहिती जतन झाली!")
                _selectedDetail.value = null
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "फॉलोअप जतन करताना त्रुटी आली.")
            }
        }
    }

    fun deleteBeneficiary(id: String) {
        viewModelScope.launch {
            val res = repository.deleteBeneficiary(id)
            res.onSuccess {
                _messages.tryEmit("नोंदणी हटवली.")
                _selectedDetail.value = null
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "नोंदणी हटवता आली नाही.")
            }
        }
    }

    fun saveStaffMember(
        id: String?,
        name: String,
        mobile: String,
        roleLabel: String,
        branchCode: String,
        onDone: () -> Unit
    ) {
        val cleanMobile = mobile.filter { it.isDigit() }
        if (name.isBlank()) {
            _messages.tryEmit("कृपया कर्मचाऱ्याचे नाव टाका.")
            return
        }
        if (cleanMobile.length != 10) {
            _messages.tryEmit("कृपया अचूक १०-अंकी मोबाईल क्रमांक टाका.")
            return
        }
        viewModelScope.launch {
            val res = repository.saveStaff(id, name, cleanMobile, roleLabel, branchCode)
            res.onSuccess {
                _messages.tryEmit("कर्मचारी माहिती जतन झाली!")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "कर्मचारी जतन करताना त्रुटी आली.")
            }
        }
    }

    fun toggleStaffActive(staff: StaffMember) {
        viewModelScope.launch {
            val next = !staff.active
            repository.toggleStaffActive(staff.id, next)
                .onSuccess {
                    _messages.tryEmit(if (next) "कर्मचारी सक्रिय केला." else "कर्मचारी निष्क्रिय केला.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "स्थिती बदलता आली नाही.")
                }
        }
    }

    fun deleteStaffMember(id: String) {
        viewModelScope.launch {
            repository.deleteStaff(id)
                .onSuccess { _messages.tryEmit("कर्मचारी हटवला.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "कर्मचारी हटवता आला नाही.") }
        }
    }

    fun toggleLetterheadMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateUserPreferences(letterheadMode = enabled)
                .onSuccess { _messages.tryEmit("लेटरहेड प्रिंट सेटिंग जतन झाली.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "सेटिंग जतन करताना त्रुटी.") }
        }
    }

    fun updateDefaultBranch(branchCode: String) {
        viewModelScope.launch {
            repository.updateUserPreferences(branchCode = branchCode)
                .onSuccess { _messages.tryEmit("डिफॉल्ट शाखा बदलली: $branchCode") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "शाखा बदलता आली नाही.") }
        }
    }

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            repository.importJsonBackupMerge(json)
                .onSuccess { (bens, stfs) ->
                    _messages.tryEmit("बॅकअप सुरक्षित मर्ज झाला! ($bens लाभार्थी, $stfs कर्मचारी)")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "JSON बॅकअप वाचताना त्रुटी आली.")
                }
        }
    }

    // ---- GEMINI AI FEATURES ----

    fun analyzeDraftWithAi() {
        val d = _draft.value
        viewModelScope.launch {
            _aiSchemeAdviceState.value = AiTaskState.Loading
            val res = aiRepository.analyzeBeneficiary(
                ageText = d.ageText,
                gender = d.gender,
                taluka = d.taluka,
                priorityGroups = d.priorityGroups,
                problemDesc = d.problemDesc,
                selectedSchemes = d.schemes,
                docs = d.docs
            )
            res.onSuccess { advice ->
                _aiSchemeAdviceState.value = AiTaskState.Success(advice)
                _draft.value = _draft.value.copy(aiSummary = advice.toFormattedMarathi())
            }.onFailure { err ->
                _aiSchemeAdviceState.value = AiTaskState.Error(
                    err.localizedMessage ?: "AI विश्लेषण करताना त्रुटी आली."
                )
            }
        }
    }

    fun analyzeBeneficiaryWithAi(b: Beneficiary) {
        viewModelScope.launch {
            _aiSchemeAdviceState.value = AiTaskState.Loading
            val res = aiRepository.analyzeBeneficiary(
                ageText = if (b.age > 0) b.age.toString() else "",
                gender = b.gender,
                taluka = b.taluka,
                priorityGroups = b.priorityGroups,
                problemDesc = b.problemDesc,
                selectedSchemes = b.schemes,
                docs = b.docs
            )
            res.onSuccess { advice ->
                _aiSchemeAdviceState.value = AiTaskState.Success(advice)
            }.onFailure { err ->
                _aiSchemeAdviceState.value = AiTaskState.Error(
                    err.localizedMessage ?: "AI विश्लेषण करताना त्रुटी आली."
                )
            }
        }
    }

    fun applyAdviceToDraft(advice: AiSchemeAdvice) {
        val matched = AppConstants.SCHEME_LIST.filter { s ->
            advice.recommendedSchemes.any { rec ->
                rec.contains(s.take(6), ignoreCase = true) || s.contains(rec.take(6), ignoreCase = true)
            }
        }.toSet()
        _draft.value = _draft.value.copy(
            schemes = _draft.value.schemes + matched,
            priorityLevel = advice.suggestedPriority,
            aiSummary = advice.toFormattedMarathi()
        )
        _messages.tryEmit("AI शिफारस केलेल्या योजना व प्राधान्य स्तर लागू केले!")
    }

    fun generateAiWhatsAppDraft(b: Beneficiary, isThirtyDay: Boolean) {
        viewModelScope.launch {
            _aiWhatsAppState.value = AiTaskState.Loading
            var lastText = ""
            aiRepository.streamWhatsAppDraft(b, isThirtyDay)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _aiWhatsAppState.value = AiTaskState.Error(
                        error.localizedMessage ?: "AI संदेश तयार करताना त्रुटी आली."
                    )
                }
                .collect { partial ->
                    lastText = partial
                    _aiWhatsAppState.value = AiTaskState.Streaming(partial)
                }
            if (lastText.isNotBlank()) {
                _aiWhatsAppState.value = AiTaskState.Success(lastText)
            }
        }
    }

    fun generateDashboardAiBrief(filtered: List<Beneficiary>) {
        if (filtered.isEmpty()) {
            _messages.tryEmit("AI सारांशासाठी किमान १ नोंद आवश्यक आहे.")
            return
        }
        val today = AppConstants.todayISO()
        val total = filtered.size
        val todayCount = filtered.count { it.regDate == today }
        val incompleteDocs = filtered.count { it.docsStatus == "अपूर्ण" }
        val overdueCount = filtered.count { it.followupAlertState(today) == FollowupAlertState.OVERDUE }
        val dueTodayCount = filtered.count { it.followupAlertState(today) == FollowupAlertState.TODAY }
        val urgentCount = filtered.count { it.priorityLevel == "तातडीचे" && it.caseStatus != "लाभ पूर्ण व समाधानी" }
        val completedCount = filtered.count { it.caseStatus == "लाभ पूर्ण व समाधानी" }
        val topTalukas = filtered.groupingBy { it.taluka }.eachCount().entries
            .sortedByDescending { it.value }.take(4).joinToString(", ") { "${it.key}: ${it.value}" }
        val topSchemes = filtered.flatMap { it.schemes }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.take(4).joinToString(", ") { "${it.key}: ${it.value}" }

        val statsText = """
- एकूण नोंदणी: $total (आजच्या: $todayCount)
- अपूर्ण कागदपत्रे: $incompleteDocs
- थकीत फॉलोअप: $overdueCount | आजचे फॉलोअप: $dueTodayCount
- तातडीची प्रकरणे: $urgentCount
- लाभ पूर्ण व समाधानी: $completedCount
- प्रमुख तालुके: $topTalukas
- प्रमुख योजना: $topSchemes
        """.trimIndent()

        viewModelScope.launch {
            _aiDashboardState.value = AiTaskState.Loading
            var lastText = ""
            aiRepository.streamDashboardBrief(statsText)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _aiDashboardState.value = AiTaskState.Error(
                        error.localizedMessage ?: "AI कार्यकारी सारांश तयार करताना त्रुटी आली."
                    )
                }
                .collect { partial ->
                    lastText = partial
                    _aiDashboardState.value = AiTaskState.Streaming(partial)
                }
            if (lastText.isNotBlank()) {
                _aiDashboardState.value = AiTaskState.Success(lastText)
            }
        }
    }

    fun filterDashboard(list: List<Beneficiary>, filters: DashboardFilters): List<Beneficiary> =
        list.filter { b ->
            if (filters.branchCode.isNotBlank() && b.branchCode != filters.branchCode) return@filter false
            if (filters.taluka.isNotBlank() && b.taluka != filters.taluka) return@filter false
            if (filters.fromDate.isNotBlank() && b.regDate < filters.fromDate) return@filter false
            if (filters.toDate.isNotBlank() && b.regDate > filters.toDate) return@filter false
            if (filters.scheme.isNotBlank() && !b.schemes.contains(filters.scheme)) return@filter false
            if (filters.caseStatus.isNotBlank() && b.caseStatus != filters.caseStatus) return@filter false
            true
        }

    fun buildBranchSummary(list: List<Beneficiary>): List<BranchSummaryRow> {
        val today = AppConstants.todayISO()
        return list.groupBy { it.branchCode.ifBlank { "DHR" } }
            .entries.map { (code, items) ->
                val scores = items.map { it.day30Satisfaction() }.filter { it in 1..5 }
                BranchSummaryRow(
                    code = code,
                    label = AppConstants.branchLabel(code),
                    total = items.size,
                    incompleteDocs = items.count { it.docsStatus == "अपूर्ण" },
                    pendingFollowups = items.count {
                        val st = it.followupAlertState(today)
                        st == FollowupAlertState.OVERDUE || st == FollowupAlertState.TODAY
                    },
                    completed = items.count { it.caseStatus == "लाभ पूर्ण व समाधानी" },
                    avgSatisfaction = if (scores.isNotEmpty()) scores.average() else null
                )
            }
            .sortedByDescending { it.total }
    }

    fun notifyMessage(msg: String) {
        _messages.tryEmit(msg)
    }
}
