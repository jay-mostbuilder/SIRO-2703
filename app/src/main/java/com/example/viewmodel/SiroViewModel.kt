package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityStatuses
import com.example.data.AppSettings
import com.example.data.AttendanceStatuses
import com.example.data.AuditEntry
import com.example.data.BlueprintSheet
import com.example.data.DailyReport
import com.example.data.DefaultData
import com.example.data.DrawingTool
import com.example.data.ExportFormat
import com.example.data.ExportOrientation
import com.example.data.ExportPaperSize
import com.example.data.IssueHistoryEntry
import com.example.data.IssueItem
import com.example.data.IssueSeverities
import com.example.data.IssueStatuses
import com.example.data.MainScreen
import com.example.data.MediaStorageHelper
import com.example.data.PhotoEvidence
import com.example.data.Project
import com.example.data.ReportStatuses
import com.example.data.SiroDatabase
import com.example.data.SiroRepository
import com.example.data.SUBKON_ACTIVITY_CATEGORIES
import com.example.data.SubkonActivity
import com.example.data.SubkonAttendance
import com.example.data.SubkonShifts
import com.example.data.TrunkingMarking
import com.example.data.TrunkingPoint
import com.example.data.UserRole
import com.example.data.WorkStatus
import com.example.data.WorkspaceTab
import com.example.data.currentDateTimeStamp
import com.example.data.currentTimeStamp
import com.example.data.shiftIsoDate
import com.example.data.todayIsoDate
import com.example.export.ReportExportEngine
import com.example.firebase.MaterialLogDoc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class PhotoTarget {
    REPORT,
    ISSUE,
    SUBKON_ACTIVITY
}

data class PendingPinAuth(
    val targetRole: UserRole,
    val isSetup: Boolean,
    val isAdminEdit: Boolean = false
)

data class PendingPdfImport(
    val uri: Uri,
    val fileName: String,
    val pageCount: Int,
    val targetSheetId: String?
)

data class ConfirmDialogState(
    val title: String,
    val message: String,
    val onConfirm: () -> Unit
)

data class SiroUiState(
    val isLoaded: Boolean = false,
    val currentRole: UserRole = UserRole.TECHNICIAN,
    val currentScreen: MainScreen = MainScreen.REPORTS,
    val activeWorkspaceTab: WorkspaceTab = WorkspaceTab.CANVAS,
    val projects: List<Project> = emptyList(),
    val reports: List<DailyReport> = emptyList(),
    val issues: List<IssueItem> = emptyList(),
    val attendances: List<SubkonAttendance> = emptyList(),
    val activities: List<SubkonActivity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val activeReportId: String? = null,
    val activeTool: DrawingTool = DrawingTool.LINE,
    val activeStatusId: String = "trunking",
    val strokeWidthIdx: Int = 1,
    val selectedMarkingId: String? = null,
    val selectedIssueId: String? = null,
    val clipboardMarking: TrunkingMarking? = null,
    val undoStackSize: Int = 0,
    val redoStackSize: Int = 0,
    val focusIssueRequestId: Long = 0L,
    val focusIssueMarker: TrunkingPoint? = null,
    // Subkon Filters & Date
    val subkonDate: String = todayIsoDate(),
    val attendanceVendorFilter: String = "ALL",
    val attendanceStatusFilter: String = "ALL",
    val activityVendorFilter: String = "ALL",
    val activityStatusFilter: String = "ALL",
    // Modals
    val showNewReportModal: Boolean = false,
    val showAddSheetModal: Boolean = false,
    val pendingPinAuth: PendingPinAuth? = null,
    val pendingPdfImport: PendingPdfImport? = null,
    val editingIssueDraft: IssueItem? = null,
    val isEditingExistingIssue: Boolean = false,
    val editingAttendanceDraft: SubkonAttendance? = null,
    val isEditingExistingAttendance: Boolean = false,
    val editingActivityDraft: SubkonActivity? = null,
    val isEditingExistingActivity: Boolean = false,
    val confirmDialog: ConfirmDialogState? = null,
    // Export / Preview
    val exportPaperSize: ExportPaperSize = ExportPaperSize.A4,
    val exportOrientation: ExportOrientation = ExportOrientation.AUTO,
    val exportFormat: ExportFormat = ExportFormat.PDF,
    val showPreviewModal: Boolean = false,
    val isPreviewingSubkon: Boolean = false,
    val previewBitmaps: List<Bitmap> = emptyList(),
    val previewPageIndex: Int = 0,
    val isGeneratingPreview: Boolean = false,
    // Issues Filter
    val issueSearchQuery: String = "",
    val issueFilterStatus: String = "ALL",
    val issueFilterSeverity: String = "ALL",
    // Toast
    val toastMessage: String? = null
) {
    val activeProject: Project?
        get() = projects.firstOrNull { it.id == settings.activeProjectId } ?: projects.firstOrNull()

    val activeReport: DailyReport?
        get() = reports.firstOrNull { it.id == activeReportId }

    val projectReports: List<DailyReport>
        get() = activeProject?.let { p -> reports.filter { it.projectId == p.id } } ?: emptyList()

    val projectIssues: List<IssueItem>
        get() = activeProject?.let { p -> issues.filter { it.projectId == p.id } } ?: emptyList()

    val projectAttendances: List<SubkonAttendance>
        get() = activeProject?.let { p -> attendances.filter { it.projectId == p.id } } ?: emptyList()

    val projectActivities: List<SubkonActivity>
        get() = activeProject?.let { p -> activities.filter { it.projectId == p.id } } ?: emptyList()

    val dateAttendances: List<SubkonAttendance>
        get() = projectAttendances.filter { it.date == subkonDate }

    val dateActivities: List<SubkonActivity>
        get() = projectActivities.filter { it.date == subkonDate }

    val knownSubkonVendors: List<String>
        get() = (
            projectAttendances.map { it.vendorName } +
                projectActivities.map { it.vendorName } +
                projectReports.map { it.vendor }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    val knownSubkonCategories: List<String>
        get() = (
            activities.map { it.category } +
                SUBKON_ACTIVITY_CATEGORIES
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val knownSubkonZones: List<String>
        get() = (
            projectReports.map { it.zone } +
                projectAttendances.map { it.zone } +
                projectActivities.map { it.zone }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    val knownProjectNames: List<String>
        get() = (
            projects.map { it.name } +
                attendances.map { it.projectName } +
                activities.map { it.projectName }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val allWorkActivities: List<String>
        get() = DefaultData.DEFAULT_WORK_ACTIVITIES + settings.customWorkActivities

    val currentStrokeWidth: Float
        get() = DefaultData.STROKE_WIDTHS.getOrElse(strokeWidthIdx) { 14f }

    fun canEditReport(report: DailyReport? = activeReport): Boolean {
        if (report == null) return false
        return !(report.status == ReportStatuses.APPROVED && currentRole == UserRole.TECHNICIAN)
    }
}

class SiroViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SiroDatabase.getInstance(application)
    val media = MediaStorageHelper(application)
    private val repo = SiroRepository(db, media)
    private val exporter = ReportExportEngine(application, media)

    private val _uiState = MutableStateFlow(SiroUiState())
    val uiState: StateFlow<SiroUiState> = _uiState.asStateFlow()

    private val undoStacks = mutableMapOf<String, ArrayDeque<List<TrunkingMarking>>>()
    private val redoStacks = mutableMapOf<String, ArrayDeque<List<TrunkingMarking>>>()

    private var pendingCameraFile: File? = null
    private var pendingCameraTarget: PhotoTarget = PhotoTarget.REPORT

    // Cloud RBAC & real-time sync hooks (wired by MainActivity)
    var cloudLockedVendor: String = ""
    var cloudIsAdmin: Boolean = false
    var onSyncAttendanceToCloud: ((SubkonAttendance, Boolean) -> Unit)? = null
    var onDeleteAttendanceFromCloud: ((String) -> Unit)? = null
    var onSyncActivityToCloud: ((SubkonActivity, Boolean) -> Unit)? = null
    var onDeleteActivityFromCloud: ((String) -> Unit)? = null
    var cloudMaterialsProvider: () -> List<MaterialLogDoc> = { emptyList() }

    fun attachCloudProjectSyncHooks(
        onProjectSaved: (Project) -> Unit,
        onReportSaved: (DailyReport) -> Unit,
        onReportDeleted: (String) -> Unit,
        onIssueSaved: (IssueItem) -> Unit,
        onIssueDeleted: (String) -> Unit
    ) {
        repo.onProjectSaved = onProjectSaved
        repo.onReportSaved = onReportSaved
        repo.onReportDeleted = onReportDeleted
        repo.onIssueSaved = onIssueSaved
        repo.onIssueDeleted = onIssueDeleted
    }

    fun applyRemoteProject(project: Project) {
        viewModelScope.launch { repo.saveProjectLocalOnly(project) }
    }

    fun applyRemoteReport(report: DailyReport) {
        viewModelScope.launch { repo.saveReportLocalOnly(report) }
    }

    fun applyRemoteIssue(issue: IssueItem) {
        viewModelScope.launch { repo.saveIssueLocalOnly(issue) }
    }

    fun applyRemoteActivityPhotos(activityId: String, photos: List<PhotoEvidence>) {
        viewModelScope.launch {
            val current = _uiState.value.activities.firstOrNull { it.id == activityId } ?: return@launch
            repo.saveActivity(current.copy(photos = photos))
        }
    }

    fun showConfirmDialog(title: String, message: String, onConfirm: () -> Unit) {
        _uiState.update {
            it.copy(confirmDialog = ConfirmDialogState(title, message, onConfirm))
        }
    }

    init {
        viewModelScope.launch {
            runCatching { repo.ensureSeeded() }.onFailure { err ->
                showToast("Peringatan database lokal: ${err.localizedMessage ?: "gagal inisialisasi"}")
            }
            val coreFlow = combine(
                repo.projects,
                repo.reports,
                repo.issues,
                repo.settings
            ) { projects, reports, issues, settings ->
                Tuple4(projects, reports, issues, settings)
            }
            val subkonFlow = combine(
                repo.attendances,
                repo.activities
            ) { attendances, activities ->
                attendances to activities
            }
            combine(coreFlow, subkonFlow) { core, subkon ->
                core to subkon
            }.collect { (core, subkon) ->
                val (projects, reports, issues, settings) = core
                val (attendances, activities) = subkon
                _uiState.update { state ->
                    val proj = projects.firstOrNull { it.id == settings.activeProjectId } ?: projects.firstOrNull()
                    val validStatus = if (proj != null && proj.statuses.none { it.id == state.activeStatusId }) {
                        proj.statuses.first().id
                    } else state.activeStatusId
                    state.copy(
                        isLoaded = true,
                        projects = projects,
                        reports = reports,
                        issues = issues,
                        attendances = attendances,
                        activities = activities,
                        settings = settings,
                        activeStatusId = validStatus
                    )
                }
            }
        }
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    // =========================================================================
    // NAVIGATION & ROLE AUTH
    // =========================================================================
    fun navigateTo(screen: MainScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun switchWorkspaceTab(tab: WorkspaceTab) {
        _uiState.update { it.copy(activeWorkspaceTab = tab) }
    }

    fun requestRoleSwitch(targetRole: UserRole) {
        val state = _uiState.value
        if (targetRole == state.currentRole) return
        if (targetRole == UserRole.TECHNICIAN) {
            applyVerifiedRole(targetRole)
            return
        }
        val savedPin = if (targetRole == UserRole.SUPERVISOR) state.settings.supervisorPin else state.settings.adminPin
        _uiState.update {
            it.copy(
                pendingPinAuth = PendingPinAuth(
                    targetRole = targetRole,
                    isSetup = savedPin.isBlank(),
                    isAdminEdit = false
                )
            )
        }
    }

    fun openAdminPinSetup(targetRole: UserRole) {
        _uiState.update {
            it.copy(
                pendingPinAuth = PendingPinAuth(
                    targetRole = targetRole,
                    isSetup = true,
                    isAdminEdit = true
                )
            )
        }
    }

    fun cancelPinModal() {
        _uiState.update { it.copy(pendingPinAuth = null) }
    }

    fun submitPin(pin: String, confirmPin: String): String? {
        val req = _uiState.value.pendingPinAuth ?: return null
        if (!pin.matches(Regex("^\\d{6}$"))) {
            return "PIN wajib terdiri dari tepat 6 digit angka (0–9)."
        }
        val curSettings = _uiState.value.settings
        if (req.isSetup || req.isAdminEdit) {
            if (pin != confirmPin) {
                return "Konfirmasi PIN tidak cocok. Silakan ulangi."
            }
            val updated = if (req.targetRole == UserRole.SUPERVISOR) {
                curSettings.copy(supervisorPin = pin)
            } else {
                curSettings.copy(adminPin = pin)
            }
            viewModelScope.launch { repo.saveSettings(updated) }
            _uiState.update { it.copy(pendingPinAuth = null) }
            if (req.isAdminEdit) {
                showToast("PIN 6 digit ${req.targetRole.displayName} diperbarui")
            } else {
                applyVerifiedRole(req.targetRole)
            }
            return null
        }

        val savedPin = if (req.targetRole == UserRole.SUPERVISOR) curSettings.supervisorPin else curSettings.adminPin
        if (pin != savedPin) {
            return "PIN 6 digit salah. Akses ditolak."
        }
        _uiState.update { it.copy(pendingPinAuth = null) }
        applyVerifiedRole(req.targetRole)
        return null
    }

    private fun applyVerifiedRole(role: UserRole) {
        _uiState.update { state ->
            val nextScreen = when {
                role == UserRole.ADMIN -> MainScreen.ADMIN
                state.currentScreen == MainScreen.ADMIN -> MainScreen.REPORTS
                else -> state.currentScreen
            }
            state.copy(currentRole = role, currentScreen = nextScreen)
        }
        showToast("Switched to ${role.displayName}")
    }

    fun toggleAdminScreen() {
        val state = _uiState.value
        if (state.currentScreen == MainScreen.ADMIN) {
            navigateTo(MainScreen.REPORTS)
        } else if (state.currentRole != UserRole.ADMIN) {
            requestRoleSwitch(UserRole.ADMIN)
        } else {
            navigateTo(MainScreen.ADMIN)
        }
    }

    // =========================================================================
    // PROJECTS & SHEETS
    // =========================================================================
    fun selectProject(projectId: String) {
        viewModelScope.launch {
            repo.saveSettings(_uiState.value.settings.copy(activeProjectId = projectId))
        }
    }

    fun createProject(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val sheetId = "sheet-${UUID.randomUUID().toString().take(8)}"
        val projId = "proj-${UUID.randomUUID().toString().take(8)}"
        val newProj = Project(
            id = projId,
            name = trimmed,
            activeSheetId = sheetId,
            sheets = listOf(BlueprintSheet(id = sheetId, name = "Sheet 1 - Utama")),
            statuses = DefaultData.DEFAULT_STATUSES
        )
        viewModelScope.launch {
            repo.saveProject(newProj)
            repo.saveSettings(_uiState.value.settings.copy(activeProjectId = projId))
            showToast("Project created")
        }
    }

    fun openAddSheetModal() = _uiState.update { it.copy(showAddSheetModal = true) }
    fun closeAddSheetModal() = _uiState.update { it.copy(showAddSheetModal = false) }

    fun createNewSheet(name: String, fileUri: Uri?) {
        val proj = _uiState.value.activeProject ?: return
        val nextNum = proj.sheets.size + 1
        val sheetName = name.trim().ifBlank { "Sheet $nextNum" }
        val newSheetId = "sheet-${UUID.randomUUID().toString().take(8)}"
        val newSheet = BlueprintSheet(id = newSheetId, name = sheetName)
        val updatedProj = proj.copy(
            sheets = proj.sheets + newSheet,
            activeSheetId = newSheetId
        )
        _uiState.update {
            it.copy(
                showAddSheetModal = false,
                selectedMarkingId = null,
                selectedIssueId = null
            )
        }
        viewModelScope.launch {
            repo.saveProject(updatedProj)
            if (fileUri != null) {
                importBlueprintUri(fileUri, newSheetId)
            } else {
                showToast("$sheetName ditambahkan")
            }
        }
    }

    fun switchActiveSheet(sheetId: String) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.activeSheetId == sheetId) return
        _uiState.update { it.copy(selectedMarkingId = null, selectedIssueId = null) }
        viewModelScope.launch {
            repo.saveProject(proj.copy(activeSheetId = sheetId))
        }
    }

    fun requestDeleteSheet(sheet: BlueprintSheet) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.sheets.size <= 1) {
            showToast("Minimal harus ada 1 sheet pada proyek.")
            return
        }
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Hapus ${sheet.name}?",
                    message = "Sheet \"${sheet.name}\" akan dihapus dari proyek. Pastikan tidak ada data penting pada sheet ini.",
                    onConfirm = {
                        viewModelScope.launch {
                            val remaining = proj.sheets.filterNot { s -> s.id == sheet.id }
                            val nextActive = if (proj.activeSheetId == sheet.id) remaining.first().id else proj.activeSheetId
                            repo.saveProject(proj.copy(sheets = remaining, activeSheetId = nextActive))
                            showToast("${sheet.name} dihapus")
                        }
                    }
                )
            )
        }
    }

    fun importBlueprintUri(uri: Uri, targetSheetId: String? = null) {
        val proj = _uiState.value.activeProject ?: return
        val destSheetId = targetSheetId ?: proj.activeSheetId
        viewModelScope.launch {
            showToast("Mengunggah denah...")
            if (media.isPdfUri(uri)) {
                val pageCount = media.getPdfPageCount(uri)
                if (pageCount <= 0) {
                    showToast("Gagal membaca file PDF")
                    return@launch
                }
                if (pageCount > 1) {
                    _uiState.update {
                        it.copy(
                            pendingPdfImport = PendingPdfImport(
                                uri = uri,
                                fileName = media.getDisplayName(uri),
                                pageCount = pageCount,
                                targetSheetId = destSheetId
                            )
                        )
                    }
                } else {
                    val result = media.renderPdfPageToBlueprintFile(uri, 0)
                    if (result != null) {
                        applyBlueprintToSheet(proj.id, destSheetId, result.first, result.second)
                    } else {
                        showToast("Gagal merender halaman PDF")
                    }
                }
            } else {
                val result = media.saveBlueprintImageFromUri(uri)
                if (result != null) {
                    applyBlueprintToSheet(proj.id, destSheetId, result.first, result.second)
                } else {
                    showToast("Gagal membaca gambar denah")
                }
            }
        }
    }

    fun confirmPdfPageImport(pageNumberOneBased: Int) {
        val pending = _uiState.value.pendingPdfImport ?: return
        val proj = _uiState.value.activeProject ?: return
        val sheetId = pending.targetSheetId ?: proj.activeSheetId
        _uiState.update { it.copy(pendingPdfImport = null) }
        viewModelScope.launch {
            val safeIdx = (pageNumberOneBased - 1).coerceIn(0, pending.pageCount - 1)
            val result = media.renderPdfPageToBlueprintFile(pending.uri, safeIdx)
            if (result != null) {
                applyBlueprintToSheet(proj.id, sheetId, result.first, result.second)
            } else {
                showToast("Gagal mengimpor halaman PDF")
            }
        }
    }

    fun cancelPdfPageImport() = _uiState.update { it.copy(pendingPdfImport = null) }

    private suspend fun applyBlueprintToSheet(projectId: String, sheetId: String, path: String, label: String) {
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val updatedSheets = proj.sheets.map { sh ->
            if (sh.id == sheetId) sh.copy(blueprintPath = path, blueprintName = label) else sh
        }
        repo.saveProject(proj.copy(sheets = updatedSheets, activeSheetId = sheetId))
        val targetName = updatedSheets.firstOrNull { it.id == sheetId }?.name ?: "Sheet"
        showToast("Denah $targetName berhasil diunggah")
    }

    // =========================================================================
    // CUSTOM STATUSES
    // =========================================================================
    fun addCustomStatus(label: String, colorHex: String) {
        val proj = _uiState.value.activeProject ?: return
        val trimmed = label.trim()
        if (trimmed.isBlank()) return
        val newStatus = WorkStatus(
            id = "st-${UUID.randomUUID().toString().take(8)}",
            label = trimmed,
            colorHex = colorHex
        )
        viewModelScope.launch {
            repo.saveProject(proj.copy(statuses = proj.statuses + newStatus))
            showToast("Status added")
        }
    }

    fun removeStatus(statusId: String) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.statuses.size <= 1) return
        val inUse = _uiState.value.reports.any { r ->
            r.projectId == proj.id && r.markings.any { it.statusId == statusId }
        }
        if (inUse) {
            showToast("Tidak dapat dihapus: warna sedang dipakai di laporan")
            return
        }
        viewModelScope.launch {
            repo.saveProject(proj.copy(statuses = proj.statuses.filterNot { it.id == statusId }))
        }
    }

    fun resetDefaultStatuses() {
        val proj = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            repo.saveProject(proj.copy(statuses = DefaultData.DEFAULT_STATUSES))
            showToast("Statuses reset")
        }
    }

    // =========================================================================
    // DAILY REPORTS
    // =========================================================================
    fun openNewReportModal() = _uiState.update { it.copy(showNewReportModal = true) }
    fun closeNewReportModal() = _uiState.update { it.copy(showNewReportModal = false) }

    fun createNewReport(
        date: String,
        zone: String,
        activities: List<String>,
        notes: String,
        vendor: String,
        workerCount: String
    ) {
        val proj = _uiState.value.activeProject ?: return
        val rep = DailyReport(
            id = "rep-${UUID.randomUUID().toString().take(8)}",
            projectId = proj.id,
            date = date.ifBlank { todayIsoDate() },
            zone = zone.trim().ifBlank { "Data Hall Area" },
            vendor = vendor.trim(),
            workerCount = workerCount.trim(),
            activities = activities,
            notes = notes.trim(),
            status = ReportStatuses.DRAFT,
            auditLog = listOf(
                AuditEntry(time = currentTimeStamp(), actor = _uiState.value.currentRole.displayName, action = "Created daily report")
            )
        )
        viewModelScope.launch {
            repo.saveReport(rep)
            _uiState.update {
                it.copy(
                    showNewReportModal = false,
                    activeReportId = rep.id,
                    currentScreen = MainScreen.WORKSPACE,
                    activeWorkspaceTab = WorkspaceTab.CANVAS,
                    selectedMarkingId = null,
                    selectedIssueId = null
                )
            }
            syncUndoRedoCounts(rep.id)
        }
    }

    fun openReportWorkspace(reportId: String) {
        _uiState.update {
            it.copy(
                activeReportId = reportId,
                currentScreen = MainScreen.WORKSPACE,
                activeWorkspaceTab = WorkspaceTab.CANVAS,
                selectedMarkingId = null,
                selectedIssueId = null
            )
        }
        syncUndoRedoCounts(reportId)
    }

    fun requestDeleteReport(report: DailyReport) {
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Hapus Laporan Harian?",
                    message = "Hapus laporan \"${report.zone}\" (${report.date}) secara permanen?",
                    onConfirm = {
                        viewModelScope.launch {
                            repo.deleteReport(report.id)
                            if (_uiState.value.activeReportId == report.id) {
                                _uiState.update { s -> s.copy(activeReportId = null, currentScreen = MainScreen.REPORTS) }
                            }
                            showToast("Laporan dihapus")
                        }
                    }
                )
            )
        }
    }

    fun updateActiveReportMeta(update: (DailyReport) -> DailyReport) {
        val rep = _uiState.value.activeReport ?: return
        if (!_uiState.value.canEditReport(rep)) return
        viewModelScope.launch { repo.saveReport(update(rep)) }
    }

    fun addCustomActivity(activity: String, attachToCurrentReport: Boolean = true) {
        val trimmed = activity.trim()
        if (trimmed.isBlank()) return
        val state = _uiState.value
        val exists = state.allWorkActivities.any { it.equals(trimmed, ignoreCase = true) }
        viewModelScope.launch {
            if (!exists) {
                repo.saveSettings(
                    state.settings.copy(customWorkActivities = state.settings.customWorkActivities + trimmed)
                )
            }
            if (attachToCurrentReport) {
                val rep = state.activeReport
                if (rep != null && state.canEditReport(rep) && !rep.activities.contains(trimmed)) {
                    repo.saveReport(rep.copy(activities = rep.activities + trimmed))
                }
            }
            showToast("Pekerjaan ditambahkan")
        }
    }

    fun toggleActivityOnActiveReport(activity: String) {
        val rep = _uiState.value.activeReport ?: return
        if (!_uiState.value.canEditReport(rep)) return
        val updated = if (rep.activities.contains(activity)) {
            rep.activities - activity
        } else {
            rep.activities + activity
        }
        viewModelScope.launch { repo.saveReport(rep.copy(activities = updated)) }
    }

    fun saveCurrentReportProgress() {
        val rep = _uiState.value.activeReport ?: return
        val log = listOf(
            AuditEntry(currentTimeStamp(), _uiState.value.currentRole.displayName, "Saved drawing progress markings")
        ) + rep.auditLog
        viewModelScope.launch {
            repo.saveReport(rep.copy(auditLog = log))
            showToast("Progress saved")
        }
    }

    fun submitReportForReview() {
        val rep = _uiState.value.activeReport ?: return
        val log = listOf(
            AuditEntry(currentTimeStamp(), _uiState.value.currentRole.displayName, "Submitted daily report for supervisor review")
        ) + rep.auditLog
        viewModelScope.launch {
            repo.saveReport(rep.copy(status = ReportStatuses.SUBMITTED, auditLog = log))
            showToast("Report submitted")
        }
    }

    fun reopenReportForRevision() {
        val rep = _uiState.value.activeReport ?: return
        val log = listOf(
            AuditEntry(currentTimeStamp(), _uiState.value.currentRole.displayName, "Reopened report for revision")
        ) + rep.auditLog
        viewModelScope.launch {
            repo.saveReport(rep.copy(status = ReportStatuses.DRAFT, auditLog = log))
            showToast("Mode revisi dibuka")
        }
    }

    fun reviewReport(status: String, comment: String) {
        val rep = _uiState.value.activeReport ?: return
        val log = listOf(
            AuditEntry(currentTimeStamp(), _uiState.value.currentRole.displayName, "$status by ${_uiState.value.currentRole.displayName}")
        ) + rep.auditLog
        viewModelScope.launch {
            repo.saveReport(
                rep.copy(
                    status = status,
                    supervisorComment = comment.trim(),
                    auditLog = log
                )
            )
            showToast("Report marked as $status")
        }
    }

    // =========================================================================
    // CANVAS DRAWING TOOLS, MARKINGS, UNDO/REDO & CLIPBOARD
    // =========================================================================
    fun setTool(tool: DrawingTool) {
        _uiState.update { state ->
            if (tool != DrawingTool.SELECT) {
                state.copy(activeTool = tool, selectedMarkingId = null, selectedIssueId = null)
            } else {
                state.copy(activeTool = tool)
            }
        }
    }

    fun setActiveStatus(statusId: String) = _uiState.update { it.copy(activeStatusId = statusId) }

    fun cycleStrokeWidth() = _uiState.update {
        it.copy(strokeWidthIdx = (it.strokeWidthIdx + 1) % DefaultData.STROKE_WIDTHS.size)
    }

    fun selectMarking(markingId: String?) = _uiState.update {
        it.copy(selectedMarkingId = markingId, selectedIssueId = if (markingId != null) null else it.selectedIssueId)
    }

    fun selectIssuePin(issueId: String?) = _uiState.update {
        it.copy(selectedIssueId = issueId, selectedMarkingId = if (issueId != null) null else it.selectedMarkingId)
    }

    private fun pushUndoSnapshot(report: DailyReport) {
        val stack = undoStacks.getOrPut(report.id) { ArrayDeque() }
        stack.addLast(report.markings)
        while (stack.size > 40) stack.removeFirst()
        redoStacks[report.id]?.clear()
        syncUndoRedoCounts(report.id)
    }

    private fun syncUndoRedoCounts(reportId: String) {
        _uiState.update {
            it.copy(
                undoStackSize = undoStacks[reportId]?.size ?: 0,
                redoStackSize = redoStacks[reportId]?.size ?: 0
            )
        }
    }

    fun addMarking(start: TrunkingPoint, end: TrunkingPoint) {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val proj = state.activeProject ?: return
        if (!state.canEditReport(rep)) {
            showToast("Laporan terkunci (Approved).")
            return
        }
        if (proj.activeSheet.blueprintPath.isBlank()) {
            showToast("Unggah denah proyek terlebih dahulu sebelum menandai.")
            return
        }
        pushUndoSnapshot(rep)
        val mk = TrunkingMarking(
            id = "mk-${UUID.randomUUID().toString().take(8)}",
            sheetId = proj.activeSheetId,
            statusId = state.activeStatusId,
            width = state.currentStrokeWidth,
            start = start,
            end = end
        )
        viewModelScope.launch {
            repo.saveReport(rep.copy(markings = rep.markings + mk))
        }
    }

    fun commitMarkingUpdate(updated: TrunkingMarking, recordUndo: Boolean) {
        val rep = _uiState.value.activeReport ?: return
        if (recordUndo) pushUndoSnapshot(rep)
        val newList = rep.markings.map { if (it.id == updated.id) updated else it }
        viewModelScope.launch { repo.saveReport(rep.copy(markings = newList)) }
    }

    fun changeSelectedMarkingStatus(statusId: String) {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val id = state.selectedMarkingId ?: return
        val target = rep.markings.firstOrNull { it.id == id } ?: return
        commitMarkingUpdate(target.copy(statusId = statusId), recordUndo = true)
    }

    fun changeSelectedMarkingWidth(delta: Float) {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val id = state.selectedMarkingId ?: return
        val target = rep.markings.firstOrNull { it.id == id } ?: return
        val nextW = (target.width + delta).coerceIn(6f, 48f)
        commitMarkingUpdate(target.copy(width = nextW), recordUndo = true)
    }

    fun deleteSelectedMarking() {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val id = state.selectedMarkingId ?: return
        pushUndoSnapshot(rep)
        _uiState.update { it.copy(selectedMarkingId = null) }
        viewModelScope.launch {
            repo.saveReport(rep.copy(markings = rep.markings.filterNot { it.id == id }))
            showToast("Garis dihapus")
        }
    }

    fun copySelectedMarking() {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val target = rep.markings.firstOrNull { it.id == state.selectedMarkingId } ?: return
        _uiState.update { it.copy(clipboardMarking = target) }
        showToast("Garis disalin")
    }

    fun cutSelectedMarking() {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val target = rep.markings.firstOrNull { it.id == state.selectedMarkingId } ?: return
        pushUndoSnapshot(rep)
        _uiState.update { it.copy(clipboardMarking = target, selectedMarkingId = null) }
        viewModelScope.launch {
            repo.saveReport(rep.copy(markings = rep.markings.filterNot { it.id == target.id }))
            showToast("Garis dipotong")
        }
    }

    fun pasteMarking() {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        val proj = state.activeProject ?: return
        val clip = state.clipboardMarking ?: return
        if (!state.canEditReport(rep)) return
        pushUndoSnapshot(rep)
        val pasted = clip.copy(
            id = "mk-${UUID.randomUUID().toString().take(8)}",
            sheetId = proj.activeSheetId,
            start = TrunkingPoint(clip.start.x + 28f, clip.start.y + 28f),
            end = TrunkingPoint(clip.end.x + 28f, clip.end.y + 28f)
        )
        _uiState.update {
            it.copy(
                clipboardMarking = pasted,
                selectedMarkingId = pasted.id,
                selectedIssueId = null,
                activeTool = DrawingTool.SELECT
            )
        }
        viewModelScope.launch {
            repo.saveReport(rep.copy(markings = rep.markings + pasted))
            showToast("Garis ditempel")
        }
    }

    fun undoLastMarking() {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        if (!state.canEditReport(rep)) return
        val uStack = undoStacks.getOrPut(rep.id) { ArrayDeque() }
        val rStack = redoStacks.getOrPut(rep.id) { ArrayDeque() }
        val prev = if (uStack.isNotEmpty()) {
            rStack.addLast(rep.markings)
            uStack.removeLast()
        } else if (rep.markings.isNotEmpty()) {
            rStack.addLast(rep.markings)
            rep.markings.dropLast(1)
        } else return

        _uiState.update { it.copy(selectedMarkingId = null) }
        syncUndoRedoCounts(rep.id)
        viewModelScope.launch { repo.saveReport(rep.copy(markings = prev)) }
    }

    fun redoLastMarking() {
        val state = _uiState.value
        val rep = state.activeReport ?: return
        if (!state.canEditReport(rep)) return
        val uStack = undoStacks.getOrPut(rep.id) { ArrayDeque() }
        val rStack = redoStacks.getOrPut(rep.id) { ArrayDeque() }
        if (rStack.isEmpty()) return
        uStack.addLast(rep.markings)
        val next = rStack.removeLast()
        _uiState.update { it.copy(selectedMarkingId = null) }
        syncUndoRedoCounts(rep.id)
        viewModelScope.launch { repo.saveReport(rep.copy(markings = next)) }
    }

    // =========================================================================
    // ISSUE & RESOLUTION MANAGEMENT
    // =========================================================================
    fun updateIssueFilter(query: String? = null, status: String? = null, severity: String? = null) {
        _uiState.update {
            it.copy(
                issueSearchQuery = query ?: it.issueSearchQuery,
                issueFilterStatus = status ?: it.issueFilterStatus,
                issueFilterSeverity = severity ?: it.issueFilterSeverity
            )
        }
    }

    private fun generateNextIssueCode(projectId: String): String {
        val maxNum = _uiState.value.issues
            .filter { it.projectId == projectId }
            .mapNotNull { Regex("(\\d+)$").find(it.code)?.groupValues?.get(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
        return "ISS-${(maxNum + 1).toString().padStart(3, '0')}"
    }

    fun openIssueEditor(issueId: String? = null, markerCoords: TrunkingPoint? = null) {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val rep = state.activeReport
        val existing = issueId?.let { id -> state.issues.firstOrNull { it.id == id } }
        val draft = if (existing != null) {
            existing.copy(
                marker = markerCoords ?: existing.marker,
                sheetId = if (markerCoords != null) proj.activeSheetId else existing.sheetId.ifBlank { proj.activeSheetId }
            )
        } else {
            IssueItem(
                id = "iss-${UUID.randomUUID().toString().take(8)}",
                code = generateNextIssueCode(proj.id),
                projectId = proj.id,
                sheetId = proj.activeSheetId,
                date = rep?.date ?: todayIsoDate(),
                title = "",
                area = if (rep != null) "${rep.zone} (${proj.activeSheet.name})" else proj.activeSheet.name,
                reportedBy = state.currentRole.displayName,
                category = "Clash / Obstruction",
                severity = IssueSeverities.MEDIUM,
                status = IssueStatuses.OPEN,
                marker = markerCoords
            )
        }
        _uiState.update {
            it.copy(
                editingIssueDraft = draft,
                isEditingExistingIssue = existing != null
            )
        }
    }

    fun updateIssueDraft(transform: (IssueItem) -> IssueItem) {
        _uiState.update { state ->
            state.editingIssueDraft?.let { d -> state.copy(editingIssueDraft = transform(d)) } ?: state
        }
    }

    fun closeIssueEditor() = _uiState.update { it.copy(editingIssueDraft = null) }

    fun saveIssueDraft(): String? {
        val state = _uiState.value
        val draft = state.editingIssueDraft ?: return null
        if (draft.title.isBlank() || draft.description.isBlank()) {
            return "Judul Issue dan Deskripsi wajib diisi."
        }
        val stamp = currentDateTimeStamp()
        val actor = state.currentRole.displayName
        val existing = state.issues.firstOrNull { it.id == draft.id }
        val historyNote = when {
            existing == null -> "Issue dibuat dengan status ${draft.status}."
            existing.status != draft.status -> "Status diubah: ${existing.status} → ${draft.status}"
            else -> "Detail issue diperbarui."
        }
        val finalIssue = draft.copy(
            title = draft.title.trim(),
            area = draft.area.trim().ifBlank { "Data Hall" },
            description = draft.description.trim(),
            solution = draft.solution.trim(),
            notes = draft.notes.trim(),
            history = draft.history + IssueHistoryEntry(stamp, actor, historyNote)
        )
        _uiState.update { it.copy(editingIssueDraft = null) }
        viewModelScope.launch {
            repo.saveIssue(finalIssue)
            showToast("${finalIssue.code} tersimpan")
        }
        return null
    }

    fun quickUpdateIssueStatus(issueId: String, nextStatus: String) {
        val iss = _uiState.value.issues.firstOrNull { it.id == issueId } ?: return
        if (iss.status == nextStatus) return
        val updated = iss.copy(
            status = nextStatus,
            history = iss.history + IssueHistoryEntry(
                currentDateTimeStamp(),
                _uiState.value.currentRole.displayName,
                "Status diubah: ${iss.status} → $nextStatus"
            )
        )
        viewModelScope.launch {
            repo.saveIssue(updated)
            showToast("${iss.code} → $nextStatus")
        }
    }

    fun moveIssuePin(issueId: String, newMarker: TrunkingPoint) {
        val iss = _uiState.value.issues.firstOrNull { it.id == issueId } ?: return
        viewModelScope.launch {
            repo.saveIssue(iss.copy(marker = newMarker))
        }
    }

    fun requestRemoveIssueMarker(issue: IssueItem) {
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Hapus Pin ${issue.code} dari Denah?",
                    message = "Pin lokasi pada denah akan dilepas, tetapi catatan & foto dokumentasi \"${issue.title}\" tetap tersimpan di tab Issues.",
                    onConfirm = {
                        viewModelScope.launch {
                            repo.saveIssue(
                                issue.copy(
                                    marker = null,
                                    history = issue.history + IssueHistoryEntry(
                                        currentDateTimeStamp(),
                                        _uiState.value.currentRole.displayName,
                                        "Pin lokasi dihapus dari denah (dokumentasi tetap disimpan)."
                                    )
                                )
                            )
                            _uiState.update { s -> if (s.selectedIssueId == issue.id) s.copy(selectedIssueId = null) else s }
                            showToast("Pin ${issue.code} dilepas dari denah")
                        }
                    }
                )
            )
        }
    }

    fun requestDeleteIssue(issue: IssueItem) {
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Hapus Permanen ${issue.code}?",
                    message = "Seluruh data, pin denah, riwayat status, dan foto dokumentasi untuk \"${issue.title}\" akan dihapus permanen.",
                    onConfirm = {
                        viewModelScope.launch {
                            repo.deleteIssue(issue.id)
                            _uiState.update { s -> if (s.selectedIssueId == issue.id) s.copy(selectedIssueId = null) else s }
                            showToast("${issue.code} dihapus permanen")
                        }
                    }
                )
            )
        }
    }

    fun jumpToIssueOnCanvas(issue: IssueItem) {
        val marker = issue.marker
        val proj = _uiState.value.activeProject
        if (marker == null || proj == null) {
            showToast("Issue ini belum memiliki pin lokasi pada denah.")
            return
        }
        val targetSheetId = issue.sheetId.ifBlank { proj.defaultSheetId }
        viewModelScope.launch {
            if (proj.activeSheetId != targetSheetId) {
                repo.saveProject(proj.copy(activeSheetId = targetSheetId))
            }
            _uiState.update {
                it.copy(
                    activeWorkspaceTab = WorkspaceTab.CANVAS,
                    activeTool = DrawingTool.SELECT,
                    selectedIssueId = issue.id,
                    selectedMarkingId = null,
                    focusIssueRequestId = System.nanoTime(),
                    focusIssueMarker = marker
                )
            }
        }
    }

    // =========================================================================
    // PHOTOS (REPORT, ISSUE & SUBKON ACTIVITY)
    // =========================================================================
    fun prepareCameraCaptureFile(target: PhotoTarget): File {
        val file = media.createCameraTempFile()
        pendingCameraFile = file
        pendingCameraTarget = target
        return file
    }

    fun onCameraCaptureResult(success: Boolean) {
        val file = pendingCameraFile
        val target = pendingCameraTarget
        pendingCameraFile = null
        if (!success || file == null) return
        viewModelScope.launch {
            val photo = media.savePhotoFromFile(file) ?: return@launch
            when (target) {
                PhotoTarget.ISSUE -> updateIssueDraft { it.copy(photos = it.photos + photo) }
                PhotoTarget.SUBKON_ACTIVITY -> updateActivityDraft { it.copy(photos = it.photos + photo) }
                PhotoTarget.REPORT -> appendPhotoToActiveReport(photo)
            }
        }
    }

    fun addReportPhotosFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val rep = _uiState.value.activeReport ?: return
        if (!_uiState.value.canEditReport(rep)) return
        viewModelScope.launch {
            val added = uris.mapNotNull { media.savePhotoFromUri(it) }
            if (added.isNotEmpty()) {
                val cur = _uiState.value.activeReport ?: return@launch
                val log = listOf(AuditEntry(currentTimeStamp(), _uiState.value.currentRole.displayName, "Attached ${added.size} site progress photo(s)")) + cur.auditLog
                repo.saveReport(cur.copy(photos = cur.photos + added, auditLog = log))
                showToast("Photo attached")
            }
        }
    }

    fun addIssuePhotosFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = uris.mapNotNull { media.savePhotoFromUri(it) }
            if (added.isNotEmpty()) {
                updateIssueDraft { it.copy(photos = it.photos + added) }
            }
        }
    }

    private suspend fun appendPhotoToActiveReport(photo: PhotoEvidence) {
        val cur = _uiState.value.activeReport ?: return
        if (!_uiState.value.canEditReport(cur)) return
        val log = listOf(AuditEntry(currentTimeStamp(), _uiState.value.currentRole.displayName, "Attached site progress photo")) + cur.auditLog
        repo.saveReport(cur.copy(photos = cur.photos + photo, auditLog = log))
        showToast("Photo attached")
    }

    fun updateReportPhotoCaption(photoId: String, caption: String) {
        val rep = _uiState.value.activeReport ?: return
        val updated = rep.photos.map { if (it.id == photoId) it.copy(caption = caption) else it }
        viewModelScope.launch { repo.saveReport(rep.copy(photos = updated)) }
    }

    fun removeReportPhoto(photoId: String) {
        val rep = _uiState.value.activeReport ?: return
        if (!_uiState.value.canEditReport(rep)) return
        viewModelScope.launch {
            repo.saveReport(rep.copy(photos = rep.photos.filterNot { it.id == photoId }))
        }
    }

    fun updateIssueDraftPhotoCaption(photoId: String, caption: String) {
        updateIssueDraft { draft ->
            draft.copy(photos = draft.photos.map { if (it.id == photoId) it.copy(caption = caption) else it })
        }
    }

    fun removeIssueDraftPhoto(photoId: String) {
        updateIssueDraft { draft ->
            draft.copy(photos = draft.photos.filterNot { it.id == photoId })
        }
    }

    // =========================================================================
    // CONFIRM DIALOG
    // =========================================================================
    fun dismissConfirmDialog() = _uiState.update { it.copy(confirmDialog = null) }

    fun confirmDialogYes() {
        val cb = _uiState.value.confirmDialog?.onConfirm
        _uiState.update { it.copy(confirmDialog = null) }
        cb?.invoke()
    }

    // =========================================================================
    // SUBCONTRACTOR ATTENDANCE & ACTIVITY REPORTS
    // =========================================================================
    fun shiftSubkonDate(deltaDays: Int) {
        _uiState.update { it.copy(subkonDate = shiftIsoDate(it.subkonDate, deltaDays)) }
    }

    fun setSubkonDateToday() {
        _uiState.update { it.copy(subkonDate = todayIsoDate()) }
    }

    fun updateAttendanceFilters(vendor: String? = null, status: String? = null) {
        _uiState.update {
            it.copy(
                attendanceVendorFilter = vendor ?: it.attendanceVendorFilter,
                attendanceStatusFilter = status ?: it.attendanceStatusFilter
            )
        }
    }

    fun updateActivityFilters(vendor: String? = null, status: String? = null) {
        _uiState.update {
            it.copy(
                activityVendorFilter = vendor ?: it.activityVendorFilter,
                activityStatusFilter = status ?: it.activityStatusFilter
            )
        }
    }

    fun openAttendanceEditor(attendanceId: String? = null) {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val existing = attendanceId?.let { id -> state.attendances.firstOrNull { it.id == id } }
        val defaultVendor = cloudLockedVendor.ifBlank { state.knownSubkonVendors.firstOrNull().orEmpty() }
        val draft = existing ?: SubkonAttendance(
            id = "att-${UUID.randomUUID().toString().take(8)}",
            projectId = proj.id,
            projectName = proj.name,
            date = state.subkonDate,
            vendorName = defaultVendor,
            workerName = "",
            role = "Installer",
            shift = SubkonShifts.DAY,
            status = AttendanceStatuses.PRESENT,
            checkInTime = currentTimeStamp(),
            checkOutTime = "",
            zone = state.activeReport?.zone ?: "Data Hall A1",
            apdChecked = true
        )
        _uiState.update {
            it.copy(
                editingAttendanceDraft = draft,
                isEditingExistingAttendance = existing != null
            )
        }
    }

    fun updateAttendanceDraft(transform: (SubkonAttendance) -> SubkonAttendance) {
        _uiState.update { state ->
            state.editingAttendanceDraft?.let { d -> state.copy(editingAttendanceDraft = transform(d)) } ?: state
        }
    }

    fun closeAttendanceEditor() = _uiState.update { it.copy(editingAttendanceDraft = null) }

    fun saveAttendanceDraft(): String? {
        val state = _uiState.value
        val draft = state.editingAttendanceDraft ?: return null
        val effectiveVendor = cloudLockedVendor.ifBlank { draft.vendorName.trim() }
        if (draft.workerName.isBlank() || effectiveVendor.isBlank()) {
            return "Nama Pekerja dan Nama Subkon/Vendor wajib diisi."
        }
        if (draft.zone.isBlank()) {
            return "Zona Kerja wajib diisi."
        }
        val wasExisting = state.isEditingExistingAttendance
        val cleaned = draft.copy(
            projectName = draft.projectName.trim().ifBlank { state.activeProject?.name.orEmpty() },
            workerName = draft.workerName.trim(),
            vendorName = effectiveVendor,
            zone = draft.zone.trim(),
            notes = draft.notes.trim(),
            checkInTime = draft.checkInTime.trim(),
            checkOutTime = draft.checkOutTime.trim()
        )
        _uiState.update { it.copy(editingAttendanceDraft = null) }
        viewModelScope.launch {
            repo.saveAttendance(cleaned)
            onSyncAttendanceToCloud?.invoke(cleaned, wasExisting)
            showToast("Absensi ${cleaned.workerName} tersimpan")
        }
        return null
    }

    fun quickCheckOutAttendance(attendanceId: String) {
        val target = _uiState.value.attendances.firstOrNull { it.id == attendanceId } ?: return
        val now = currentTimeStamp()
        val updated = target.copy(checkOutTime = now)
        viewModelScope.launch {
            repo.saveAttendance(updated)
            onSyncAttendanceToCloud?.invoke(updated, true)
            showToast("${target.workerName} check-out $now")
        }
    }

    fun quickUpdateAttendanceStatus(attendanceId: String, nextStatus: String) {
        val target = _uiState.value.attendances.firstOrNull { it.id == attendanceId } ?: return
        if (target.status == nextStatus) return
        val updated = target.copy(status = nextStatus)
        viewModelScope.launch {
            repo.saveAttendance(updated)
            onSyncAttendanceToCloud?.invoke(updated, true)
            showToast("${target.workerName} → $nextStatus")
        }
    }

    fun copyYesterdayRoster() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val targetDate = state.subkonDate
        val priorDates = state.projectAttendances
            .map { it.date }
            .filter { it < targetDate }
            .distinct()
            .sortedDescending()
        val latestPrevDate = priorDates.firstOrNull()
        if (latestPrevDate == null) {
            showToast("Belum ada daftar absensi di hari sebelumnya.")
            return
        }
        val sourceList = state.projectAttendances.filter { it.date == latestPrevDate }
        val existingKeys = state.projectAttendances
            .filter { it.date == targetDate }
            .map { "${it.vendorName.lowercase()}|${it.workerName.lowercase()}" }
            .toSet()

        val nowStamp = currentTimeStamp()
        val baseTime = System.currentTimeMillis()
        val toInsert = sourceList.mapIndexedNotNull { idx, item ->
            val key = "${item.vendorName.lowercase()}|${item.workerName.lowercase()}"
            if (existingKeys.contains(key)) null
            else item.copy(
                id = "att-${UUID.randomUUID().toString().take(8)}",
                projectId = proj.id,
                projectName = item.projectName.ifBlank { proj.name },
                date = targetDate,
                status = AttendanceStatuses.PRESENT,
                checkInTime = nowStamp,
                checkOutTime = "",
                apdChecked = true,
                notes = "",
                createdAt = baseTime + idx
            )
        }
        if (toInsert.isEmpty()) {
            showToast("Semua pekerja dari $latestPrevDate sudah ada di tanggal ini.")
            return
        }
        viewModelScope.launch {
            repo.saveAttendances(toInsert)
            showToast("${toInsert.size} pekerja disalin dari $latestPrevDate")
        }
    }

    fun requestDeleteAttendance(item: SubkonAttendance) {
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Hapus Absensi?",
                    message = "Hapus data kehadiran \"${item.workerName}\" (${item.vendorName}) pada ${item.date}?",
                    onConfirm = {
                        viewModelScope.launch {
                            repo.deleteAttendance(item.id)
                            onDeleteAttendanceFromCloud?.invoke(item.id)
                            showToast("Absensi ${item.workerName} dihapus")
                        }
                    }
                )
            )
        }
    }

    fun openActivityEditor(activityId: String? = null) {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val existing = activityId?.let { id -> state.activities.firstOrNull { it.id == id } }
        val defaultVendor = cloudLockedVendor.ifBlank { state.knownSubkonVendors.firstOrNull().orEmpty() }
        val draft = existing ?: SubkonActivity(
            id = "act-${UUID.randomUUID().toString().take(8)}",
            projectId = proj.id,
            projectName = proj.name,
            date = state.subkonDate,
            vendorName = defaultVendor,
            shift = SubkonShifts.DAY,
            zone = state.activeReport?.zone ?: "Data Hall A1",
            category = "",
            activityTitle = "",
            description = "",
            manpowerCount = state.dateAttendances.count {
                it.status == AttendanceStatuses.PRESENT || it.status == AttendanceStatuses.OVERTIME
            }.coerceAtLeast(1),
            progressPercent = 0,
            status = ActivityStatuses.IN_PROGRESS,
            reportedBy = state.currentRole.displayName
        )
        _uiState.update {
            it.copy(
                editingActivityDraft = draft,
                isEditingExistingActivity = existing != null
            )
        }
    }

    fun updateActivityDraft(transform: (SubkonActivity) -> SubkonActivity) {
        _uiState.update { state ->
            state.editingActivityDraft?.let { d -> state.copy(editingActivityDraft = transform(d)) } ?: state
        }
    }

    fun closeActivityEditor() = _uiState.update { it.copy(editingActivityDraft = null) }

    fun saveActivityDraft(): String? {
        val state = _uiState.value
        val draft = state.editingActivityDraft ?: return null
        val effectiveVendor = cloudLockedVendor.ifBlank { draft.vendorName.trim() }
        if (draft.activityTitle.isBlank() || effectiveVendor.isBlank()) {
            return "Judul Activity dan Nama Subkon/Vendor wajib diisi."
        }
        if (draft.category.isBlank()) {
            return "Kategori Pekerjaan wajib diisi (cth: Mekanikal, Elektrikal, HVAC, ICT)."
        }
        if (draft.zone.isBlank()) {
            return "Zona Kerja wajib diisi."
        }
        val wasExisting = state.isEditingExistingActivity
        val cleaned = draft.copy(
            projectName = draft.projectName.trim().ifBlank { state.activeProject?.name.orEmpty() },
            activityTitle = draft.activityTitle.trim(),
            vendorName = effectiveVendor,
            category = draft.category.trim(),
            zone = draft.zone.trim(),
            description = draft.description.trim(),
            targetOutput = draft.targetOutput.trim(),
            actualOutput = draft.actualOutput.trim(),
            permitNumber = draft.permitNumber.trim(),
            blockers = draft.blockers.trim(),
            manpowerCount = draft.manpowerCount.coerceAtLeast(0),
            progressPercent = draft.progressPercent.coerceIn(0, 100)
        )
        _uiState.update { it.copy(editingActivityDraft = null) }
        viewModelScope.launch {
            repo.saveActivity(cleaned)
            onSyncActivityToCloud?.invoke(cleaned, wasExisting)
            showToast("Activity report tersimpan")
        }
        return null
    }

    fun quickUpdateActivityStatus(activityId: String, nextStatus: String) {
        val target = _uiState.value.activities.firstOrNull { it.id == activityId } ?: return
        if (target.status == nextStatus) return
        val nextProg = if (nextStatus == ActivityStatuses.COMPLETED) 100 else target.progressPercent
        val updated = target.copy(status = nextStatus, progressPercent = nextProg)
        viewModelScope.launch {
            repo.saveActivity(updated)
            onSyncActivityToCloud?.invoke(updated, true)
            showToast("${target.activityTitle.take(18)} → $nextStatus")
        }
    }

    fun requestDeleteActivity(item: SubkonActivity) {
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    title = "Hapus Activity Report?",
                    message = "Hapus laporan \"${item.activityTitle}\" (${item.vendorName}) beserta fotonya?",
                    onConfirm = {
                        viewModelScope.launch {
                            repo.deleteActivity(item.id)
                            onDeleteActivityFromCloud?.invoke(item.id)
                            showToast("Activity report dihapus")
                        }
                    }
                )
            )
        }
    }

    fun addActivityPhotosFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = uris.mapNotNull { media.savePhotoFromUri(it) }
            if (added.isNotEmpty()) {
                updateActivityDraft { it.copy(photos = it.photos + added) }
            }
        }
    }

    fun updateActivityDraftPhotoCaption(photoId: String, caption: String) {
        updateActivityDraft { draft ->
            draft.copy(photos = draft.photos.map { if (it.id == photoId) it.copy(caption = caption) else it })
        }
    }

    fun removeActivityDraftPhoto(photoId: String) {
        updateActivityDraft { draft ->
            draft.copy(photos = draft.photos.filterNot { it.id == photoId })
        }
    }

    // =========================================================================
    // EXPORT, PREVIEW & PRINT
    // =========================================================================
    fun setExportPaperSize(size: ExportPaperSize) = _uiState.update { it.copy(exportPaperSize = size) }
    fun setExportOrientation(ori: ExportOrientation) = _uiState.update { it.copy(exportOrientation = ori) }
    fun setExportFormat(fmt: ExportFormat) = _uiState.update { it.copy(exportFormat = fmt) }

    fun openPrintPreview() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val rep = state.activeReport ?: return
        _uiState.update {
            it.copy(isGeneratingPreview = true, showPreviewModal = true, isPreviewingSubkon = false, previewPageIndex = 0)
        }
        viewModelScope.launch {
            val pages = exporter.buildReportSheetBitmaps(
                proj, rep, state.projectIssues, state.exportPaperSize, state.exportOrientation
            )
            _uiState.update { stateAfter ->
                stateAfter.previewBitmaps.forEach { if (!it.isRecycled) it.recycle() }
                stateAfter.copy(
                    isGeneratingPreview = false,
                    previewBitmaps = pages,
                    previewPageIndex = 0
                )
            }
        }
    }

    fun openSubkonPrintPreview() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        _uiState.update {
            it.copy(isGeneratingPreview = true, showPreviewModal = true, isPreviewingSubkon = true, previewPageIndex = 0)
        }
        viewModelScope.launch {
            val dateMats = cloudMaterialsProvider().filter { it.date == state.subkonDate }
            val pages = exporter.buildSubkonReportBitmaps(
                proj, state.subkonDate, state.dateAttendances, state.dateActivities, state.exportPaperSize, dateMats
            )
            _uiState.update { stateAfter ->
                stateAfter.previewBitmaps.forEach { if (!it.isRecycled) it.recycle() }
                stateAfter.copy(
                    isGeneratingPreview = false,
                    previewBitmaps = pages,
                    previewPageIndex = 0
                )
            }
        }
    }

    fun stepPreviewPage(delta: Int) {
        _uiState.update { state ->
            val maxIdx = (state.previewBitmaps.size - 1).coerceAtLeast(0)
            state.copy(previewPageIndex = (state.previewPageIndex + delta).coerceIn(0, maxIdx))
        }
    }

    fun closePreviewModal() {
        _uiState.update { state ->
            state.previewBitmaps.forEach { if (!it.isRecycled) it.recycle() }
            state.copy(showPreviewModal = false, isPreviewingSubkon = false, previewBitmaps = emptyList(), previewPageIndex = 0)
        }
    }

    fun exportReportDocument() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val rep = state.activeReport ?: return
        viewModelScope.launch {
            showToast("Menyiapkan dokumen laporan terpadu...")
            val resultMsg = exporter.exportAndShare(
                proj, rep, state.projectIssues, state.exportPaperSize, state.exportOrientation, state.exportFormat
            )
            showToast(resultMsg)
        }
    }

    fun printReportDocument() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        val rep = state.activeReport ?: return
        viewModelScope.launch {
            showToast("Menyiapkan halaman cetak...")
            exporter.printReport(proj, rep, state.projectIssues, state.exportPaperSize, state.exportOrientation)
        }
    }

    fun exportSubkonReport() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        viewModelScope.launch {
            showToast("Menyiapkan Laporan Subkon...")
            val dateMats = cloudMaterialsProvider().filter { it.date == state.subkonDate }
            val msg = exporter.exportAndShareSubkonReport(
                proj, state.subkonDate, state.dateAttendances, state.dateActivities, state.exportPaperSize, state.exportFormat, dateMats
            )
            showToast(msg)
        }
    }

    fun printSubkonReport() {
        val state = _uiState.value
        val proj = state.activeProject ?: return
        viewModelScope.launch {
            showToast("Menyiapkan halaman cetak subkon...")
            val dateMats = cloudMaterialsProvider().filter { it.date == state.subkonDate }
            exporter.printSubkonReport(
                proj, state.subkonDate, state.dateAttendances, state.dateActivities, state.exportPaperSize, dateMats
            )
        }
    }

    fun exportSubkonCsv(scopeLabel: String) {
        val state = _uiState.value
        val projName = state.activeProject?.name ?: "DC Project"
        viewModelScope.launch {
            showToast("Membuat file CSV (Excel)...")
            val dateMats = cloudMaterialsProvider().filter { it.date == state.subkonDate }
            val attList = if (cloudLockedVendor.isNotBlank()) {
                state.dateAttendances.filter { it.vendorName.equals(cloudLockedVendor, ignoreCase = true) }
            } else state.dateAttendances
            val actList = if (cloudLockedVendor.isNotBlank()) {
                state.dateActivities.filter { it.vendorName.equals(cloudLockedVendor, ignoreCase = true) }
            } else state.dateActivities
            val msg = exporter.exportSubkonCsv(
                projectName = projName,
                date = state.subkonDate,
                attendances = attList,
                activities = actList,
                materials = dateMats,
                scopeLabel = scopeLabel
            )
            showToast(msg)
        }
    }
}
