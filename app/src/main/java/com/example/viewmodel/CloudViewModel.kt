package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyReport
import com.example.data.IssueItem
import com.example.data.PhotoEvidence
import com.example.data.Project
import com.example.data.SubkonActivity
import com.example.data.SubkonAttendance
import com.example.firebase.AuthorizedUserDoc
import com.example.firebase.BOOTSTRAP_ADMIN_EMAIL
import com.example.firebase.CLOUD_ROLE_ADMIN
import com.example.firebase.CLOUD_ROLE_VENDOR
import com.example.firebase.CloudActivityDoc
import com.example.firebase.CloudAttendanceDoc
import com.example.firebase.CloudAuthState
import com.example.firebase.CloudDailyReportDoc
import com.example.firebase.CloudIssueDoc
import com.example.firebase.CloudProjectDoc
import com.example.firebase.CloudProjectSync
import com.example.firebase.CloudRepository
import com.example.firebase.MaterialLogDoc
import com.example.firebase.MediaStorageConfig
import com.example.firebase.VendorDailyReportDoc
import com.example.firebase.attemptSilentGoogleSignIn
import com.example.firebase.signInWithGoogleInteractive
import com.example.firebase.signOutGoogle
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudUiState(
    val authState: CloudAuthState = CloudAuthState.Loading,
    val isSigningIn: Boolean = false,
    val authError: String? = null,
    val authorizedUsers: List<AuthorizedUserDoc> = emptyList(),
    val vendorReports: List<VendorDailyReportDoc> = emptyList(),
    val cloudAttendances: List<CloudAttendanceDoc> = emptyList(),
    val cloudActivities: List<CloudActivityDoc> = emptyList(),
    val materialLogs: List<MaterialLogDoc> = emptyList(),
    val cloudProjects: List<CloudProjectDoc> = emptyList(),
    val cloudDailyReports: List<CloudDailyReportDoc> = emptyList(),
    val cloudIssues: List<CloudIssueDoc> = emptyList(),
    val mediaConfig: MediaStorageConfig = MediaStorageConfig(),
    val showVendorAccountDialog: Boolean = false,
    val editingVendorAccount: AuthorizedUserDoc? = null,
    val editingMaterialLog: MaterialLogDoc? = null,
    val isEditingExistingMaterial: Boolean = false
) {
    val currentAuth: CloudAuthState.Authorized?
        get() = authState as? CloudAuthState.Authorized

    val isAdmin: Boolean
        get() = currentAuth?.isAdmin == true

    val lockedVendorName: String
        get() = if (currentAuth?.isVendor == true) currentAuth?.vendorName.orEmpty() else ""

    val knownCloudVendors: List<String>
        get() = (
            authorizedUsers.filter { it.active && it.vendorName.isNotBlank() }.map { it.vendorName } +
                cloudAttendances.map { it.vendorName } +
                cloudActivities.map { it.vendorName } +
                materialLogs.map { it.vendorName }
            )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
}

class CloudViewModel(application: Application) : AndroidViewModel(application) {

    private val repoResult = runCatching { CloudRepository(application) }
    private val repo: CloudRepository? = repoResult.getOrNull()
    private val projectSync: CloudProjectSync? = runCatching { CloudProjectSync(application) }.getOrNull()
    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()

    private val _state = MutableStateFlow(CloudUiState())
    val state: StateFlow<CloudUiState> = _state.asStateFlow()

    private var authDocJob: Job? = null
    private var dataJobs: List<Job> = emptyList()
    private var autoSignInAttempted = false

    init {
        val initError = repoResult.exceptionOrNull()
        if (initError != null || repo == null || auth == null) {
            _state.update {
                it.copy(
                    authState = CloudAuthState.SignedOut,
                    authError = "Inisialisasi cloud gagal: ${initError?.localizedMessage ?: "Firebase belum siap."}"
                )
            }
        } else {
            val current = auth.currentUser
            if (current != null) {
                resolveAuthorizationFor(current)
            } else {
                _state.update { it.copy(authState = CloudAuthState.SignedOut) }
            }
        }
    }

    fun tryAutoSignIn(activity: Activity, serverClientId: String) {
        if (autoSignInAttempted || auth == null || auth.currentUser != null) return
        autoSignInAttempted = true
        viewModelScope.launch {
            val user = runCatching { attemptSilentGoogleSignIn(activity, serverClientId) }.getOrNull()
            if (user != null) {
                resolveAuthorizationFor(user)
            }
        }
    }

    fun signInWithGoogle(activity: Activity, serverClientId: String) {
        if (_state.value.isSigningIn) return
        if (repo == null || auth == null) {
            _state.update {
                it.copy(authError = "Koneksi Firebase belum tersedia di perangkat ini.")
            }
            return
        }
        _state.update { it.copy(isSigningIn = true, authError = null) }
        viewModelScope.launch {
            val res = signInWithGoogleInteractive(activity, serverClientId)
            res.onSuccess { user ->
                _state.update { it.copy(isSigningIn = false, authError = null) }
                resolveAuthorizationFor(user)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isSigningIn = false,
                        authError = err.message ?: "Gagal masuk dengan akun Google."
                    )
                }
            }
        }
    }

    fun retryAuthorizationCheck() {
        val user = auth?.currentUser
        if (user != null) {
            resolveAuthorizationFor(user)
        } else {
            _state.update { it.copy(authState = CloudAuthState.SignedOut) }
        }
    }

    fun signOut(context: Context) {
        cancelDataListeners()
        authDocJob?.cancel()
        viewModelScope.launch {
            signOutGoogle(context)
            _state.value = CloudUiState(authState = CloudAuthState.SignedOut)
        }
    }

    private fun cancelDataListeners() {
        dataJobs.forEach { it.cancel() }
        dataJobs = emptyList()
    }

    private fun resolveAuthorizationFor(user: FirebaseUser) {
        val email = user.email?.trim()?.lowercase().orEmpty()
        val displayName = user.displayName.orEmpty().ifBlank { email }
        if (email.isBlank()) {
            _state.update {
                it.copy(
                    authState = CloudAuthState.Unauthorized(
                        email = "-",
                        displayName = displayName,
                        reason = "Akun Google tidak memiliki alamat email yang dapat diverifikasi."
                    )
                )
            }
            return
        }

        if (email == BOOTSTRAP_ADMIN_EMAIL.lowercase()) {
            val authorized = CloudAuthState.Authorized(
                uid = user.uid,
                email = email,
                displayName = displayName,
                role = CLOUD_ROLE_ADMIN,
                vendorName = "",
                isBootstrapAdmin = true
            )
            _state.update { it.copy(authState = authorized, authError = null) }
            startDataListeners(authorized)
            return
        }

        val activeRepo = repo ?: run {
            _state.update {
                it.copy(
                    authState = CloudAuthState.SignedOut,
                    authError = "Koneksi Firebase belum tersedia di perangkat ini."
                )
            }
            return
        }
        _state.update { it.copy(authState = CloudAuthState.Loading) }
        authDocJob?.cancel()
        authDocJob = viewModelScope.launch {
            activeRepo.observeOwnAuthorizedRecord(email).collect { record ->
                when {
                    record == null -> {
                        cancelDataListeners()
                        _state.update {
                            it.copy(
                                authState = CloudAuthState.Unauthorized(
                                    email = email,
                                    displayName = displayName,
                                    reason = "Akun Google ini belum terdaftar dalam sistem otorisasi proyek."
                                )
                            )
                        }
                    }
                    !record.active -> {
                        cancelDataListeners()
                        _state.update {
                            it.copy(
                                authState = CloudAuthState.Unauthorized(
                                    email = email,
                                    displayName = displayName,
                                    reason = "Akses akun vendor (${record.vendorName.ifBlank { email }}) sedang dinonaktifkan oleh Administrator."
                                )
                            )
                        }
                    }
                    else -> {
                        val authorized = CloudAuthState.Authorized(
                            uid = user.uid,
                            email = email,
                            displayName = displayName,
                            role = record.role,
                            vendorName = record.vendorName,
                            isBootstrapAdmin = false
                        )
                        val prev = _state.value.currentAuth
                        _state.update { it.copy(authState = authorized, authError = null) }
                        if (prev?.uid != authorized.uid || prev.role != authorized.role || prev.vendorName != authorized.vendorName) {
                            startDataListeners(authorized)
                        }
                    }
                }
            }
        }
    }

    private fun startDataListeners(user: CloudAuthState.Authorized) {
        cancelDataListeners()
        val activeRepo = repo ?: return
        val jobs = mutableListOf<Job>()
        if (user.isAdmin) {
            jobs += viewModelScope.launch {
                activeRepo.observeAllAuthorizedUsers().collect { list ->
                    _state.update { it.copy(authorizedUsers = list) }
                }
            }
        }
        jobs += viewModelScope.launch {
            activeRepo.observeVendorDailyReports(user.isAdmin, user.uid).collect { list ->
                _state.update { it.copy(vendorReports = list) }
            }
        }
        jobs += viewModelScope.launch {
            activeRepo.observeAttendances(user.isAdmin, user.uid).collect { list ->
                _state.update { it.copy(cloudAttendances = list) }
            }
        }
        jobs += viewModelScope.launch {
            activeRepo.observeActivities(user.isAdmin, user.uid).collect { list ->
                _state.update { it.copy(cloudActivities = list) }
            }
        }
        jobs += viewModelScope.launch {
            activeRepo.observeMaterialLogs(user.isAdmin, user.uid).collect { list ->
                _state.update { it.copy(materialLogs = list) }
            }
        }
        val activeProjectSync = projectSync
        if (activeProjectSync != null) {
            jobs += viewModelScope.launch {
                activeProjectSync.observeProjects().collect { list ->
                    _state.update { it.copy(cloudProjects = list) }
                }
            }
            jobs += viewModelScope.launch {
                activeProjectSync.observeDailyReports(user.isAdmin, user.uid).collect { list ->
                    _state.update { it.copy(cloudDailyReports = list) }
                }
            }
            jobs += viewModelScope.launch {
                activeProjectSync.observeIssues(user.isAdmin, user.uid).collect { list ->
                    _state.update { it.copy(cloudIssues = list) }
                }
            }
            jobs += viewModelScope.launch {
                activeProjectSync.storage.observeMediaConfig().collect { cfg ->
                    _state.update { it.copy(mediaConfig = cfg) }
                }
            }
        }
        dataJobs = jobs
    }

    // =========================================================================
    // VENDOR ACCOUNT MANAGEMENT (ADMIN ONLY)
    // =========================================================================
    fun openVendorAccountDialog(existing: AuthorizedUserDoc? = null) {
        _state.update { it.copy(showVendorAccountDialog = true, editingVendorAccount = existing) }
    }

    fun closeVendorAccountDialog() {
        _state.update { it.copy(showVendorAccountDialog = false, editingVendorAccount = null) }
    }

    fun saveVendorAccount(
        email: String,
        vendorName: String,
        role: String,
        active: Boolean,
        isExisting: Boolean,
        onResult: (String) -> Unit
    ): String? {
        val cleanEmail = email.trim().lowercase()
        val cleanVendor = vendorName.trim()
        if (!Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(cleanEmail)) {
            return "Format email Google tidak valid."
        }
        if (role == CLOUD_ROLE_VENDOR && cleanVendor.isBlank()) {
            return "Nama perusahaan vendor wajib diisi untuk akun Vendor."
        }
        val activeRepo = repo ?: return "Koneksi Firebase belum tersedia."
        _state.update { it.copy(showVendorAccountDialog = false, editingVendorAccount = null) }
        viewModelScope.launch {
            val res = activeRepo.upsertAuthorizedUser(cleanEmail, cleanVendor, role, active, isExisting)
            res.onSuccess {
                onResult(if (isExisting) "Akun vendor diperbarui" else "Akun vendor berhasil didaftarkan")
            }.onFailure { err ->
                onResult("Gagal menyimpan akun: ${err.message}")
            }
        }
        return null
    }

    fun toggleVendorActive(acc: AuthorizedUserDoc, nextActive: Boolean, onResult: (String) -> Unit) {
        val activeRepo = repo ?: return
        viewModelScope.launch {
            val res = activeRepo.toggleAuthorizedUserActive(acc.id, nextActive)
            res.onSuccess {
                onResult("${acc.vendorName.ifBlank { acc.email }} ${if (nextActive) "diaktifkan" else "dinonaktifkan"}")
            }.onFailure {
                onResult("Gagal mengubah status akun.")
            }
        }
    }

    fun deleteVendorAccount(acc: AuthorizedUserDoc, onResult: (String) -> Unit) {
        val activeRepo = repo ?: return
        viewModelScope.launch {
            val res = activeRepo.deleteAuthorizedUser(acc.id)
            res.onSuccess { onResult("Akun ${acc.email} dihapus") }
                .onFailure { onResult("Gagal menghapus akun.") }
        }
    }

    // =========================================================================
    // MATERIAL WITHDRAWAL LOGS
    // =========================================================================
    fun openMaterialEditor(existing: MaterialLogDoc?, defaultDate: String, defaultProjectName: String, defaultZone: String) {
        val authUser = _state.value.currentAuth ?: return
        val draft = existing ?: MaterialLogDoc(
            date = defaultDate,
            projectName = defaultProjectName,
            zone = defaultZone,
            vendorName = if (authUser.isVendor) authUser.vendorName else "",
            quantity = 1.0,
            unit = "pcs",
            takenBy = if (authUser.isVendor) authUser.displayName else ""
        )
        _state.update {
            it.copy(
                editingMaterialLog = draft,
                isEditingExistingMaterial = existing != null
            )
        }
    }

    fun closeMaterialEditor() {
        _state.update { it.copy(editingMaterialLog = null, isEditingExistingMaterial = false) }
    }

    fun saveMaterialLog(draft: MaterialLogDoc, isExisting: Boolean, onResult: (String) -> Unit): String? {
        val authUser = _state.value.currentAuth ?: return "Silakan login terlebih dahulu."
        val lockedVendor = if (authUser.isVendor) authUser.vendorName else draft.vendorName.trim()
        if (draft.materialName.isBlank()) return "Nama Material wajib diisi."
        if (draft.quantity <= 0.0) return "Jumlah (Qty) harus lebih dari 0."
        if (draft.unit.isBlank()) return "Satuan wajib diisi."
        if (lockedVendor.isBlank()) return "Nama Vendor wajib diisi."
        if (draft.takenBy.isBlank()) return "Nama pengambil (PIC) wajib diisi."
        if (draft.zone.isBlank()) return "Zona Kerja wajib diisi."
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(draft.date)) return "Format tanggal harus YYYY-MM-DD."

        val activeRepo = repo ?: return "Koneksi Firebase belum tersedia."
        val finalDoc = draft.copy(vendorName = lockedVendor)
        _state.update { it.copy(editingMaterialLog = null, isEditingExistingMaterial = false) }
        viewModelScope.launch {
            val res = activeRepo.saveMaterialLog(finalDoc, isExisting)
            res.onSuccess {
                onResult("Pengambilan material tersimpan ke cloud")
            }.onFailure { err ->
                onResult("Gagal menyimpan material: ${err.message}")
            }
        }
        return null
    }

    fun deleteMaterialLog(item: MaterialLogDoc, onResult: (String) -> Unit) {
        val activeRepo = repo ?: return
        viewModelScope.launch {
            activeRepo.deleteMaterialLog(item.id)
                .onSuccess { onResult("Log material dihapus") }
                .onFailure { onResult("Gagal menghapus log material.") }
        }
    }

    // =========================================================================
    // CLOUD SYNC HELPERS FOR ATTENDANCE & ACTIVITY
    // =========================================================================
    fun syncAttendanceToCloud(att: SubkonAttendance, isExisting: Boolean, onError: (String) -> Unit = {}) {
        val activeRepo = repo ?: return
        val authUser = _state.value.currentAuth ?: return
        val lockedVendor = if (authUser.isVendor) authUser.vendorName else att.vendorName
        val doc = CloudAttendanceDoc(
            id = att.id,
            submittedByUid = authUser.uid,
            vendorName = lockedVendor,
            projectName = att.projectName,
            date = att.date,
            workerName = att.workerName,
            role = att.role,
            shift = att.shift,
            status = att.status,
            checkInTime = att.checkInTime,
            checkOutTime = att.checkOutTime,
            zone = att.zone,
            apdChecked = att.apdChecked,
            notes = att.notes
        )
        viewModelScope.launch {
            activeRepo.saveAttendance(doc, isExisting).onFailure {
                onError("Sinkronisasi absen gagal: ${it.message}")
            }
        }
    }

    fun deleteAttendanceFromCloud(id: String) {
        val activeRepo = repo ?: return
        viewModelScope.launch { activeRepo.deleteAttendance(id) }
    }

    fun syncActivityToCloud(act: SubkonActivity, isExisting: Boolean, onError: (String) -> Unit = {}) {
        val activeRepo = repo ?: return
        val authUser = _state.value.currentAuth ?: return
        val lockedVendor = if (authUser.isVendor) authUser.vendorName else act.vendorName
        val doc = CloudActivityDoc(
            id = act.id,
            submittedByUid = authUser.uid,
            vendorName = lockedVendor,
            projectName = act.projectName,
            date = act.date,
            shift = act.shift,
            zone = act.zone,
            category = act.category,
            activityTitle = act.activityTitle,
            description = act.description,
            manpowerCount = act.manpowerCount.toLong(),
            progressPercent = act.progressPercent.toLong(),
            targetOutput = act.targetOutput,
            actualOutput = act.actualOutput,
            status = act.status,
            permitNumber = act.permitNumber,
            blockers = act.blockers,
            reportedBy = act.reportedBy.ifBlank { lockedVendor }
        )
        viewModelScope.launch {
            activeRepo.saveActivity(doc, isExisting)
                .onSuccess {
                    projectSync?.updateActivityPhotosInCloud(act.id, act.photos)
                }
                .onFailure {
                    onError("Sinkronisasi activity gagal: ${it.message}")
                }
        }
    }

    fun deleteActivityFromCloud(id: String) {
        val activeRepo = repo ?: return
        viewModelScope.launch { activeRepo.deleteActivity(id) }
    }

    // =========================================================================
    // CLOUD SYNC HELPERS FOR PROJECTS, BLUEPRINTS, REPORTS, ISSUES & PHOTOS
    // =========================================================================
    fun syncProjectToCloud(
        project: Project,
        onSynced: (Project) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val sync = projectSync ?: return
        val authUser = _state.value.currentAuth ?: return
        viewModelScope.launch {
            sync.saveProject(project, authUser.isAdmin)
                .onSuccess { onSynced(it) }
                .onFailure { onError("Sinkronisasi proyek/denah gagal: ${it.message}") }
        }
    }

    suspend fun convertCloudProject(doc: CloudProjectDoc): Project? {
        val sync = projectSync ?: return null
        return runCatching { sync.toDomainProject(doc) }.getOrNull()
    }

    fun syncDailyReportToCloud(
        report: DailyReport,
        onSynced: (DailyReport) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val sync = projectSync ?: return
        val authUser = _state.value.currentAuth ?: return
        val lockedVendor = if (authUser.isVendor) authUser.vendorName else report.vendor
        viewModelScope.launch {
            sync.saveDailyReport(report, lockedVendor)
                .onSuccess { onSynced(it) }
                .onFailure { onError("Sinkronisasi report gagal: ${it.message}") }
        }
    }

    fun deleteDailyReportFromCloud(id: String) {
        val sync = projectSync ?: return
        viewModelScope.launch { sync.deleteDailyReport(id) }
    }

    suspend fun convertCloudReport(doc: CloudDailyReportDoc): DailyReport? {
        val sync = projectSync ?: return null
        return runCatching { sync.toDomainReport(doc) }.getOrNull()
    }

    fun syncIssueToCloud(
        issue: IssueItem,
        onSynced: (IssueItem) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val sync = projectSync ?: return
        val authUser = _state.value.currentAuth ?: return
        val lockedVendor = if (authUser.isVendor) authUser.vendorName else ""
        viewModelScope.launch {
            sync.saveIssue(issue, lockedVendor)
                .onSuccess { onSynced(it) }
                .onFailure { onError("Sinkronisasi issue gagal: ${it.message}") }
        }
    }

    fun deleteIssueFromCloud(id: String) {
        val sync = projectSync ?: return
        viewModelScope.launch { sync.deleteIssue(id) }
    }

    suspend fun convertCloudIssue(doc: CloudIssueDoc): IssueItem? {
        val sync = projectSync ?: return null
        return runCatching { sync.toDomainIssue(doc) }.getOrNull()
    }

    fun mapCloudPhotos(raw: List<Map<String, Any>>): List<PhotoEvidence> {
        val sync = projectSync ?: return emptyList()
        return raw.mapNotNull { m ->
            val p = sync.mapToPhoto(m)
            if (p.id.isBlank()) null else p
        }
    }

    suspend fun cacheRemotePhoto(photo: PhotoEvidence, key: String): PhotoEvidence {
        val sync = projectSync ?: return photo
        if (photo.filePath.isNotBlank() || !com.example.firebase.CloudStorageHelper.isRemoteUrl(photo.downloadUrl)) return photo
        val cached = sync.storage.ensureLocalCache(photo.downloadUrl, "photos", key, "jpg")
        return if (!cached.isNullOrBlank()) photo.copy(filePath = cached) else photo
    }

    fun saveMediaConfig(
        cloudName: String,
        uploadPreset: String,
        folder: String = "siro2703",
        onResult: (String) -> Unit
    ) {
        val sync = projectSync ?: run {
            onResult("Firestore belum siap.")
            return
        }
        viewModelScope.launch {
            sync.storage.saveMediaConfig(cloudName, uploadPreset, folder)
                .onSuccess { onResult("Penyimpanan media otomatis aktif lewat Firestore (tanpa API key).") }
                .onFailure { onResult("Gagal menyimpan: ${it.message}") }
        }
    }
}
