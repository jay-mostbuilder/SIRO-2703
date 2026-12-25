package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.DrawingTool
import com.example.data.MainScreen
import com.example.data.ReportStatuses
import com.example.data.SubkonActivity
import com.example.data.SubkonAttendance
import com.example.data.UserRole
import com.example.data.WorkspaceTab
import com.example.firebase.CloudAuthState
import com.example.firebase.findActivity
import com.example.ui.components.ActivityEditorDialog
import com.example.ui.components.AddSheetDialog
import com.example.ui.components.AttendanceEditorDialog
import com.example.ui.components.BlueprintCanvasPane
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.IssueEditorDialog
import com.example.ui.components.MaterialLogEditorDialog
import com.example.ui.components.NewReportDialog
import com.example.ui.components.PdfPagePickerDialog
import com.example.ui.components.PinAuthDialog
import com.example.ui.components.PrintPreviewFullScreenDialog
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CloudinarySettingsCard
import com.example.ui.screens.CloudLoadingScreen
import com.example.ui.screens.CloudLoginScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IssuesTabContent
import com.example.ui.screens.MaterialLogScreen
import com.example.ui.screens.PhotosTabContent
import com.example.ui.screens.SubkonActivityScreen
import com.example.ui.screens.SubkonAttendanceScreen
import com.example.ui.screens.SummaryTabContent
import com.example.ui.screens.UnauthorizedAccessScreen
import com.example.ui.screens.VendorAccountEditorDialog
import com.example.ui.screens.VendorAccountsCard
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber800
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Red100
import com.example.ui.theme.Red800
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose600
import com.example.ui.theme.Rose700
import com.example.ui.theme.SafetyOrange100
import com.example.ui.theme.SafetyOrange400
import com.example.ui.theme.SafetyOrange600
import com.example.ui.theme.SafetyOrange700
import com.example.ui.theme.SiroTheme
import com.example.ui.theme.Sky100
import com.example.ui.theme.Sky800
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import com.example.viewmodel.CloudViewModel
import com.example.viewmodel.PhotoTarget
import com.example.viewmodel.SiroViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        setContent {
            SiroTheme {
                SiroAppRoot()
            }
        }
    }
}

@Composable
private fun SiroAppRoot(
    vm: SiroViewModel = viewModel(),
    cloudVm: CloudViewModel = viewModel()
) {
    val rawState by vm.uiState.collectAsStateWithLifecycle()
    val cloudState by cloudVm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val webClientId = remember(context) {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) context.getString(resId) else ""
    }

    // Attempt silent Google Sign-In once on launch
    LaunchedEffect(activity, webClientId) {
        if (activity != null && webClientId.isNotBlank()) {
            cloudVm.tryAutoSignIn(activity, webClientId)
        }
    }

    // Gate entire app behind Firebase Google Sign-In + RBAC authorization
    when (val authState = cloudState.authState) {
        is CloudAuthState.Loading -> {
            CloudLoadingScreen()
            return
        }
        is CloudAuthState.SignedOut -> {
            CloudLoginScreen(
                isSigningIn = cloudState.isSigningIn,
                errorMessage = cloudState.authError,
                onSignInClick = {
                    if (activity != null) {
                        cloudVm.signInWithGoogle(activity, webClientId)
                    }
                }
            )
            return
        }
        is CloudAuthState.Unauthorized -> {
            UnauthorizedAccessScreen(
                email = authState.email,
                displayName = authState.displayName,
                reason = authState.reason,
                onRetry = cloudVm::retryAuthorizationCheck,
                onSignOut = { cloudVm.signOut(context) }
            )
            return
        }
        is CloudAuthState.Authorized -> {
            // Wire RBAC lock & Firestore + Storage sync hooks on authorized session
            LaunchedEffect(authState.uid, authState.role, authState.vendorName, cloudState.materialLogs) {
                vm.cloudIsAdmin = authState.isAdmin
                vm.cloudLockedVendor = if (authState.isVendor) authState.vendorName else ""
                vm.onSyncAttendanceToCloud = { att, isExisting ->
                    cloudVm.syncAttendanceToCloud(att, isExisting) { err -> vm.showToast(err) }
                }
                vm.onDeleteAttendanceFromCloud = { id -> cloudVm.deleteAttendanceFromCloud(id) }
                vm.onSyncActivityToCloud = { act, isExisting ->
                    cloudVm.syncActivityToCloud(act, isExisting) { err -> vm.showToast(err) }
                }
                vm.onDeleteActivityFromCloud = { id -> cloudVm.deleteActivityFromCloud(id) }
                vm.cloudMaterialsProvider = { cloudState.materialLogs }
                vm.attachCloudProjectSyncHooks(
                    onProjectSaved = { proj ->
                        cloudVm.syncProjectToCloud(
                            project = proj,
                            onSynced = { synced -> vm.applyRemoteProject(synced) },
                            onError = { err -> vm.showToast(err) }
                        )
                    },
                    onReportSaved = { rep ->
                        cloudVm.syncDailyReportToCloud(
                            report = rep,
                            onSynced = { synced -> vm.applyRemoteReport(synced) },
                            onError = { err -> vm.showToast(err) }
                        )
                    },
                    onReportDeleted = { id -> cloudVm.deleteDailyReportFromCloud(id) },
                    onIssueSaved = { iss ->
                        cloudVm.syncIssueToCloud(
                            issue = iss,
                            onSynced = { synced -> vm.applyRemoteIssue(synced) },
                            onError = { err -> vm.showToast(err) }
                        )
                    },
                    onIssueDeleted = { id -> cloudVm.deleteIssueFromCloud(id) }
                )
            }
            // Merge incoming remote projects/blueprints into Room without echoing back
            LaunchedEffect(cloudState.cloudProjects) {
                cloudState.cloudProjects.forEach { doc ->
                    val domain = cloudVm.convertCloudProject(doc) ?: return@forEach
                    val existing = rawState.projects.firstOrNull { it.id == domain.id }
                    val mergedSheets = domain.sheets.map { s ->
                        val localSheet = existing?.sheets?.firstOrNull { it.id == s.id }
                        if (s.blueprintPath.isBlank() && localSheet?.blueprintPath?.isNotBlank() == true) {
                            s.copy(blueprintPath = localSheet.blueprintPath)
                        } else s
                    }
                    vm.applyRemoteProject(domain.copy(sheets = mergedSheets))
                }
            }
            // Merge incoming remote daily reports (markings + photos) into Room
            LaunchedEffect(cloudState.cloudDailyReports) {
                cloudState.cloudDailyReports.forEach { doc ->
                    val domain = cloudVm.convertCloudReport(doc) ?: return@forEach
                    val existing = rawState.reports.firstOrNull { it.id == domain.id }
                    val mergedPhotos = domain.photos.map { p ->
                        val localP = existing?.photos?.firstOrNull { it.id == p.id }
                        if (p.filePath.isBlank() && localP?.filePath?.isNotBlank() == true) {
                            p.copy(filePath = localP.filePath)
                        } else p
                    }
                    vm.applyRemoteReport(domain.copy(photos = mergedPhotos))
                }
            }
            // Merge incoming remote issues (marker + photos) into Room
            LaunchedEffect(cloudState.cloudIssues) {
                cloudState.cloudIssues.forEach { doc ->
                    val domain = cloudVm.convertCloudIssue(doc) ?: return@forEach
                    val existing = rawState.issues.firstOrNull { it.id == domain.id }
                    val mergedPhotos = domain.photos.map { p ->
                        val localP = existing?.photos?.firstOrNull { it.id == p.id }
                        if (p.filePath.isBlank() && localP?.filePath?.isNotBlank() == true) {
                            p.copy(filePath = localP.filePath)
                        } else p
                    }
                    vm.applyRemoteIssue(domain.copy(photos = mergedPhotos))
                }
            }
            // Cache remote activity photos synced from Web PWA
            LaunchedEffect(cloudState.cloudActivities) {
                cloudState.cloudActivities.forEach { doc ->
                    if (doc.photos.isEmpty()) return@forEach
                    val remote = cloudVm.mapCloudPhotos(doc.photos)
                    val localPhotos = rawState.activities.firstOrNull { it.id == doc.id }?.photos.orEmpty()
                    val merged = remote.map { rp ->
                        val localMatch = localPhotos.firstOrNull { it.id == rp.id }
                        if (localMatch != null && localMatch.filePath.isNotBlank()) {
                            rp.copy(filePath = localMatch.filePath)
                        } else {
                            cloudVm.cacheRemotePhoto(rp, "act_${doc.id}_${rp.id}")
                        }
                    }
                    if (merged != localPhotos) {
                        vm.applyRemoteActivityPhotos(doc.id, merged)
                    }
                }
            }
        }
    }

    val authorized = cloudState.currentAuth!!
    val activeProjectId = rawState.activeProject?.id ?: "proj-main-upload"

    // Project real-time cloud records into UI state (strictly RBAC-scoped by Firestore rules!)
    val state = remember(rawState, cloudState.cloudAttendances, cloudState.cloudActivities, activeProjectId) {
        val localPhotoMap = rawState.activities.associate { it.id to it.photos }
        val projectedAtt = cloudState.cloudAttendances.map { c ->
            SubkonAttendance(
                id = c.id,
                projectId = activeProjectId,
                projectName = c.projectName,
                date = c.date,
                vendorName = c.vendorName,
                workerName = c.workerName,
                role = c.role,
                shift = c.shift,
                status = c.status,
                checkInTime = c.checkInTime,
                checkOutTime = c.checkOutTime,
                zone = c.zone,
                apdChecked = c.apdChecked,
                notes = c.notes,
                createdAt = c.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        }
        val projectedAct = cloudState.cloudActivities.map { c ->
            val remotePhotos = cloudVm.mapCloudPhotos(c.photos)
            val localPhotos = localPhotoMap[c.id].orEmpty()
            val mergedPhotos = if (remotePhotos.isNotEmpty()) {
                remotePhotos.map { rp ->
                    val localMatch = localPhotos.firstOrNull { it.id == rp.id }
                    if (localMatch != null && localMatch.filePath.isNotBlank()) {
                        rp.copy(filePath = localMatch.filePath)
                    } else rp
                }
            } else localPhotos
            SubkonActivity(
                id = c.id,
                projectId = activeProjectId,
                projectName = c.projectName,
                date = c.date,
                vendorName = c.vendorName,
                shift = c.shift,
                zone = c.zone,
                category = c.category,
                activityTitle = c.activityTitle,
                description = c.description,
                manpowerCount = c.manpowerCount.toInt(),
                progressPercent = c.progressPercent.toInt(),
                targetOutput = c.targetOutput,
                actualOutput = c.actualOutput,
                status = c.status,
                permitNumber = c.permitNumber,
                blockers = c.blockers,
                photos = mergedPhotos,
                reportedBy = c.reportedBy,
                createdAt = c.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        }
        rawState.copy(
            attendances = projectedAtt,
            activities = projectedAct
        )
    }

    val dateMaterialLogs = remember(cloudState.materialLogs, state.subkonDate) {
        cloudState.materialLogs.filter { it.date == state.subkonDate }
    }

    // SAF / Photo Picker / Camera launchers
    var pendingSheetFileCallback by remember { mutableStateOf<((Uri) -> Unit)?>(null) }
    var pendingCameraTarget by remember { mutableStateOf(PhotoTarget.REPORT) }

    val blueprintPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val cb = pendingSheetFileCallback
            if (cb != null) {
                pendingSheetFileCallback = null
                cb(uri)
            } else {
                vm.importBlueprintUri(uri)
            }
        } else {
            pendingSheetFileCallback = null
        }
    }

    val reportPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) vm.addReportPhotosFromUris(uris)
    }

    val issuePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        if (uris.isNotEmpty()) vm.addIssuePhotosFromUris(uris)
    }

    val activityPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris ->
        if (uris.isNotEmpty()) vm.addActivityPhotosFromUris(uris)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        vm.onCameraCaptureResult(success)
    }

    fun startCamera(target: PhotoTarget) {
        val file = vm.prepareCameraCaptureFile(target)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera(pendingCameraTarget)
        } else {
            vm.showToast("Izin kamera diperlukan untuk mengambil foto lapangan.")
        }
    }

    fun requestCamera(target: PhotoTarget) {
        pendingCameraTarget = target
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            startCamera(target)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Back button handling for sub-screens
    BackHandler(enabled = state.currentScreen != MainScreen.REPORTS) {
        vm.navigateTo(MainScreen.REPORTS)
    }

    // Auto-dismiss toast
    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2500)
            vm.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate100)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Persistent Top App Bar (matches slate-950 header in prototype)
            TopAppBarHeader(
                projectName = state.activeProject?.let { p ->
                    if (p.sheets.size > 1) "${p.name} • ${p.sheets.size} Sheets" else p.name
                } ?: "Workspace Utama",
                currentRole = state.currentRole,
                cloudRoleLabel = if (authorized.isAdmin) "ADMIN" else authorized.vendorName.ifBlank { "VENDOR" },
                isCloudAdmin = authorized.isAdmin,
                onSelectRole = vm::requestRoleSwitch,
                onToggleAdmin = {
                    if (authorized.isAdmin) {
                        if (state.currentScreen == MainScreen.ADMIN) {
                            vm.navigateTo(MainScreen.REPORTS)
                        } else {
                            vm.navigateTo(MainScreen.ADMIN)
                        }
                    } else {
                        vm.showToast("Menu ini khusus Administrator.")
                    }
                },
                onSignOut = {
                    vm.showConfirmDialog(
                        title = "Keluar dari Akun Cloud?",
                        message = "Anda login sebagai ${authorized.email} (${if (authorized.isAdmin) "Administrator" else authorized.vendorName}).",
                        onConfirm = { cloudVm.signOut(context) }
                    )
                }
            )

            if (!state.isLoaded) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SafetyOrange600)
                }
            } else {
                if (state.currentScreen == MainScreen.REPORTS ||
                    state.currentScreen == MainScreen.ATTENDANCE ||
                    state.currentScreen == MainScreen.ACTIVITIES ||
                    state.currentScreen == MainScreen.MATERIALS
                ) {
                    MainModuleTabBar(
                        currentScreen = state.currentScreen,
                        reportCount = state.projectReports.size,
                        attendanceCount = state.dateAttendances.size,
                        activityCount = state.dateActivities.size,
                        materialCount = dateMaterialLogs.size,
                        onSelectScreen = vm::navigateTo
                    )
                }

                when (state.currentScreen) {
                    MainScreen.REPORTS -> {
                        DashboardScreen(
                            state = state,
                            onSelectProject = vm::selectProject,
                            onOpenAdmin = { vm.toggleAdminScreen() },
                            onAddSheet = vm::openAddSheetModal,
                            onUploadBlueprint = {
                                pendingSheetFileCallback = null
                                blueprintPicker.launch(arrayOf("image/*", "application/pdf"))
                            },
                            onNewReport = vm::openNewReportModal,
                            onOpenReport = vm::openReportWorkspace,
                            onDeleteReport = vm::requestDeleteReport
                        )
                    }

                    MainScreen.ATTENDANCE -> {
                        SubkonAttendanceScreen(
                            state = state,
                            onShiftDate = vm::shiftSubkonDate,
                            onJumpToday = vm::setSubkonDateToday,
                            onVendorFilterChange = { vm.updateAttendanceFilters(vendor = it) },
                            onStatusFilterChange = { vm.updateAttendanceFilters(status = it) },
                            onAddAttendance = { vm.openAttendanceEditor(null) },
                            onCopyYesterday = vm::copyYesterdayRoster,
                            onEditAttendance = { id -> vm.openAttendanceEditor(id) },
                            onQuickCheckOut = vm::quickCheckOutAttendance,
                            onQuickStatusChange = vm::quickUpdateAttendanceStatus,
                            onDeleteAttendance = vm::requestDeleteAttendance,
                            onPreviewReport = vm::openSubkonPrintPreview,
                            onExportReport = vm::exportSubkonReport
                        )
                    }

                    MainScreen.ACTIVITIES -> {
                        SubkonActivityScreen(
                            state = state,
                            onShiftDate = vm::shiftSubkonDate,
                            onJumpToday = vm::setSubkonDateToday,
                            onVendorFilterChange = { vm.updateActivityFilters(vendor = it) },
                            onStatusFilterChange = { vm.updateActivityFilters(status = it) },
                            onAddActivity = { vm.openActivityEditor(null) },
                            onEditActivity = { id -> vm.openActivityEditor(id) },
                            onQuickStatusChange = vm::quickUpdateActivityStatus,
                            onDeleteActivity = vm::requestDeleteActivity,
                            onPreviewReport = vm::openSubkonPrintPreview,
                            onExportReport = vm::exportSubkonReport
                        )
                    }

                    MainScreen.MATERIALS -> {
                        MaterialLogScreen(
                            selectedDate = state.subkonDate,
                            isAdmin = authorized.isAdmin,
                            lockedVendorName = if (authorized.isVendor) authorized.vendorName else "",
                            allLogsForDate = dateMaterialLogs,
                            knownVendors = (cloudState.knownCloudVendors + state.knownSubkonVendors).distinct().sorted(),
                            onShiftDate = vm::shiftSubkonDate,
                            onJumpToday = vm::setSubkonDateToday,
                            onAddMaterial = {
                                cloudVm.openMaterialEditor(
                                    existing = null,
                                    defaultDate = state.subkonDate,
                                    defaultProjectName = state.activeProject?.name.orEmpty(),
                                    defaultZone = state.activeReport?.zone ?: "Data Hall A1"
                                )
                            },
                            onEditMaterial = { mat ->
                                cloudVm.openMaterialEditor(
                                    existing = mat,
                                    defaultDate = mat.date,
                                    defaultProjectName = mat.projectName,
                                    defaultZone = mat.zone
                                )
                            },
                            onDeleteMaterial = { mat ->
                                vm.showConfirmDialog(
                                    title = "Hapus Log Material?",
                                    message = "Hapus catatan pengambilan \"${mat.materialName}\" (${mat.vendorName})?",
                                    onConfirm = { cloudVm.deleteMaterialLog(mat) { vm.showToast(it) } }
                                )
                            },
                            onExportCsv = {
                                val scope = if (authorized.isAdmin) "Semua_Vendor" else authorized.vendorName
                                vm.exportSubkonCsv(scope)
                            },
                            onPreviewPdf = vm::openSubkonPrintPreview,
                            onExportPdf = vm::exportSubkonReport
                        )
                    }

                    MainScreen.WORKSPACE -> {
                        val rep = state.activeReport
                        if (rep == null) {
                            vm.navigateTo(MainScreen.REPORTS)
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Workspace Subheader + 4 Tabs
                                WorkspaceSubHeader(
                                    reportTitle = rep.zone,
                                    reportDate = rep.date,
                                    reportStatus = rep.status,
                                    activeTab = state.activeWorkspaceTab,
                                    photoCount = rep.photos.size,
                                    issueCount = state.projectIssues.size,
                                    onBack = { vm.navigateTo(MainScreen.REPORTS) },
                                    onSelectTab = vm::switchWorkspaceTab
                                )

                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    when (state.activeWorkspaceTab) {
                                        WorkspaceTab.CANVAS -> {
                                            BlueprintCanvasPane(
                                                state = state,
                                                media = vm.media,
                                                onSetTool = vm::setTool,
                                                onSelectStatus = vm::setActiveStatus,
                                                onCycleStrokeWidth = vm::cycleStrokeWidth,
                                                onAddMarking = vm::addMarking,
                                                onCommitMarking = { mk -> vm.commitMarkingUpdate(mk, recordUndo = true) },
                                                onSelectMarking = vm::selectMarking,
                                                onChangeSelectedStatus = vm::changeSelectedMarkingStatus,
                                                onChangeSelectedWidth = vm::changeSelectedMarkingWidth,
                                                onCopySelected = vm::copySelectedMarking,
                                                onCutSelected = vm::cutSelectedMarking,
                                                onPaste = vm::pasteMarking,
                                                onDeleteSelected = vm::deleteSelectedMarking,
                                                onUndo = vm::undoLastMarking,
                                                onRedo = vm::redoLastMarking,
                                                onSave = vm::saveCurrentReportProgress,
                                                onSelectIssuePin = vm::selectIssuePin,
                                                onMoveIssuePin = vm::moveIssuePin,
                                                onOpenIssueEditor = vm::openIssueEditor,
                                                onRemoveIssuePin = vm::requestRemoveIssueMarker,
                                                onSwitchSheet = vm::switchActiveSheet,
                                                onAddSheet = vm::openAddSheetModal,
                                                onUploadBlueprint = {
                                                    pendingSheetFileCallback = null
                                                    blueprintPicker.launch(arrayOf("image/*", "application/pdf"))
                                                }
                                            )
                                        }

                                        WorkspaceTab.PHOTOS -> {
                                            PhotosTabContent(
                                                state = state,
                                                onCaptureCamera = { requestCamera(PhotoTarget.REPORT) },
                                                onPickGallery = {
                                                    reportPhotoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                onUpdateCaption = vm::updateReportPhotoCaption,
                                                onDeletePhoto = vm::removeReportPhoto
                                            )
                                        }

                                        WorkspaceTab.ISSUES -> {
                                            IssuesTabContent(
                                                state = state,
                                                onSearchChange = { vm.updateIssueFilter(query = it) },
                                                onStatusFilterChange = { vm.updateIssueFilter(status = it) },
                                                onSeverityFilterChange = { vm.updateIssueFilter(severity = it) },
                                                onAddIssue = { vm.openIssueEditor(null, null) },
                                                onEditIssue = { id -> vm.openIssueEditor(id, null) },
                                                onQuickStatusChange = vm::quickUpdateIssueStatus,
                                                onJumpToDrawing = vm::jumpToIssueOnCanvas,
                                                onDeleteIssue = vm::requestDeleteIssue,
                                                onSwitchToPlacePin = {
                                                    vm.switchWorkspaceTab(WorkspaceTab.CANVAS)
                                                    vm.setTool(DrawingTool.ISSUE)
                                                    vm.showToast("Ketuk denah untuk menaruh pin")
                                                },
                                                onPreviewReport = {
                                                    vm.switchWorkspaceTab(WorkspaceTab.SUMMARY)
                                                    vm.openPrintPreview()
                                                }
                                            )
                                        }

                                        WorkspaceTab.SUMMARY -> {
                                            SummaryTabContent(
                                                state = state,
                                                onUpdateMeta = vm::updateActiveReportMeta,
                                                onToggleActivity = vm::toggleActivityOnActiveReport,
                                                onAddCustomActivity = { vm.addCustomActivity(it, true) },
                                                onSubmitReport = vm::submitReportForReview,
                                                onReopenReport = vm::reopenReportForRevision,
                                                onReviewReport = vm::reviewReport,
                                                onPaperSizeChange = vm::setExportPaperSize,
                                                onOrientationChange = vm::setExportOrientation,
                                                onFormatChange = vm::setExportFormat,
                                                onPreview = vm::openPrintPreview,
                                                onExport = vm::exportReportDocument,
                                                onPrint = vm::printReportDocument
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MainScreen.ADMIN -> {
                        AdminScreen(
                            state = state,
                            onDone = { vm.navigateTo(MainScreen.REPORTS) },
                            onCreateProject = vm::createProject,
                            onSwitchSheet = vm::switchActiveSheet,
                            onAddSheet = vm::openAddSheetModal,
                            onDeleteSheet = vm::requestDeleteSheet,
                            onUploadBlueprint = {
                                pendingSheetFileCallback = null
                                blueprintPicker.launch(arrayOf("image/*", "application/pdf"))
                            },
                            onAddStatus = vm::addCustomStatus,
                            onRemoveStatus = vm::removeStatus,
                            onResetStatuses = vm::resetDefaultStatuses,
                            onSetupPin = vm::openAdminPinSetup,
                            cloudAdminContent = if (authorized.isAdmin) {
                                {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CloudinarySettingsCard(
                                            config = cloudState.mediaConfig,
                                            onSave = { cName, preset, folder ->
                                                cloudVm.saveMediaConfig(cName, preset, folder) { msg ->
                                                    vm.showToast(msg)
                                                }
                                            }
                                        )
                                        VendorAccountsCard(
                                            accounts = cloudState.authorizedUsers,
                                            onAddAccount = { cloudVm.openVendorAccountDialog(null) },
                                            onEditAccount = { acc -> cloudVm.openVendorAccountDialog(acc) },
                                            onToggleActive = { acc, active ->
                                                cloudVm.toggleVendorActive(acc, active) { vm.showToast(it) }
                                            },
                                            onDeleteAccount = { acc ->
                                                vm.showConfirmDialog(
                                                    title = "Hapus Akun Vendor?",
                                                    message = "Hapus otorisasi untuk \"${acc.email}\" (${acc.vendorName})?",
                                                    onConfirm = {
                                                        cloudVm.deleteVendorAccount(acc) { vm.showToast(it) }
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                }
            }
        }

        // Toast Pill Overlay
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Slate900,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, Slate700)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SafetyOrange600))
                    Text(state.toastMessage.orEmpty(), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    // =========================================================================
    // MODALS & DIALOGS
    // =========================================================================
    if (state.showAddSheetModal) {
        val nextNum = (state.activeProject?.sheets?.size ?: 1) + 1
        AddSheetDialog(
            nextSheetNumber = nextNum,
            onPickFile = { cb ->
                pendingSheetFileCallback = cb
                blueprintPicker.launch(arrayOf("image/*", "application/pdf"))
            },
            onDismiss = vm::closeAddSheetModal,
            onCreate = vm::createNewSheet
        )
    }

    if (state.showNewReportModal) {
        NewReportDialog(
            allActivities = state.allWorkActivities,
            onAddCustomActivity = { vm.addCustomActivity(it, attachToCurrentReport = false) },
            onDismiss = vm::closeNewReportModal,
            onCreate = vm::createNewReport
        )
    }

    state.editingIssueDraft?.let { draft ->
        val sheetName = state.activeProject?.sheets?.firstOrNull { it.id == draft.sheetId }?.name
            ?: state.activeProject?.activeSheet?.name ?: "Sheet 1"
        IssueEditorDialog(
            draft = draft,
            isExisting = state.isEditingExistingIssue,
            sheetName = sheetName,
            onUpdateDraft = vm::updateIssueDraft,
            onCapturePhoto = { requestCamera(PhotoTarget.ISSUE) },
            onPickPhotos = {
                issuePhotoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onUpdatePhotoCaption = vm::updateIssueDraftPhotoCaption,
            onRemovePhoto = vm::removeIssueDraftPhoto,
            onDismiss = vm::closeIssueEditor,
            onSave = vm::saveIssueDraft
        )
    }

    state.editingAttendanceDraft?.let { draft ->
        AttendanceEditorDialog(
            draft = draft,
            isExisting = state.isEditingExistingAttendance,
            knownVendors = (cloudState.knownCloudVendors + state.knownSubkonVendors).distinct().sorted(),
            knownProjectNames = state.knownProjectNames,
            knownZones = state.knownSubkonZones,
            lockedVendorName = if (authorized.isVendor) authorized.vendorName else "",
            onUpdateDraft = vm::updateAttendanceDraft,
            onDismiss = vm::closeAttendanceEditor,
            onSave = vm::saveAttendanceDraft
        )
    }

    state.editingActivityDraft?.let { draft ->
        ActivityEditorDialog(
            draft = draft,
            isExisting = state.isEditingExistingActivity,
            knownVendors = (cloudState.knownCloudVendors + state.knownSubkonVendors).distinct().sorted(),
            knownProjectNames = state.knownProjectNames,
            knownZones = state.knownSubkonZones,
            knownCategories = state.knownSubkonCategories,
            lockedVendorName = if (authorized.isVendor) authorized.vendorName else "",
            onUpdateDraft = vm::updateActivityDraft,
            onCapturePhoto = { requestCamera(PhotoTarget.SUBKON_ACTIVITY) },
            onPickPhotos = {
                activityPhotoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onUpdatePhotoCaption = vm::updateActivityDraftPhotoCaption,
            onRemovePhoto = vm::removeActivityDraftPhoto,
            onDismiss = vm::closeActivityEditor,
            onSave = vm::saveActivityDraft
        )
    }

    cloudState.editingMaterialLog?.let { matDraft ->
        MaterialLogEditorDialog(
            initial = matDraft,
            isExisting = cloudState.isEditingExistingMaterial,
            isVendorLocked = authorized.isVendor,
            knownVendors = (cloudState.knownCloudVendors + state.knownSubkonVendors).distinct().sorted(),
            knownProjectNames = state.knownProjectNames,
            knownZones = state.knownSubkonZones,
            onDismiss = cloudVm::closeMaterialEditor,
            onSave = { updated ->
                cloudVm.saveMaterialLog(updated, cloudState.isEditingExistingMaterial) { msg ->
                    vm.showToast(msg)
                }
            }
        )
    }

    if (cloudState.showVendorAccountDialog) {
        VendorAccountEditorDialog(
            initial = cloudState.editingVendorAccount,
            onDismiss = cloudVm::closeVendorAccountDialog,
            onSave = { email, vendorName, role, active, isExisting ->
                cloudVm.saveVendorAccount(email, vendorName, role, active, isExisting) { msg ->
                    vm.showToast(msg)
                }
            }
        )
    }

    state.pendingPinAuth?.let { auth ->
        PinAuthDialog(
            auth = auth,
            onDismiss = vm::cancelPinModal,
            onSubmit = vm::submitPin
        )
    }

    state.pendingPdfImport?.let { pending ->
        PdfPagePickerDialog(
            pending = pending,
            onDismiss = vm::cancelPdfPageImport,
            onConfirm = vm::confirmPdfPageImport
        )
    }

    state.confirmDialog?.let { dlg ->
        ConfirmDialog(
            state = dlg,
            onDismiss = vm::dismissConfirmDialog,
            onConfirm = vm::confirmDialogYes
        )
    }

    if (state.showPreviewModal) {
        val previewTitle = if (state.isPreviewingSubkon) {
            "Preview Laporan Subkon (${state.subkonDate}) — ${state.exportPaperSize.name}"
        } else {
            "Preview Report — ${state.exportPaperSize.name} (${state.exportOrientation.label})"
        }
        PrintPreviewFullScreenDialog(
            title = previewTitle,
            isLoading = state.isGeneratingPreview,
            pages = state.previewBitmaps,
            currentIndex = state.previewPageIndex,
            onStep = vm::stepPreviewPage,
            onSave = {
                if (state.isPreviewingSubkon) vm.exportSubkonReport() else vm.exportReportDocument()
            },
            onPrint = {
                if (state.isPreviewingSubkon) vm.printSubkonReport() else vm.printReportDocument()
            },
            onDismiss = vm::closePreviewModal
        )
    }
}

@Composable
private fun MainModuleTabBar(
    currentScreen: MainScreen,
    reportCount: Int,
    attendanceCount: Int,
    activityCount: Int,
    materialCount: Int,
    onSelectScreen: (MainScreen) -> Unit
) {
    Surface(color = Color.White, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate100)
                    .padding(3.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModuleTabItem(
                    label = "Reports",
                    icon = Icons.Default.Description,
                    badge = reportCount.toString(),
                    selected = currentScreen == MainScreen.REPORTS,
                    tag = "module_tab_reports",
                    onClick = { onSelectScreen(MainScreen.REPORTS) }
                )
                ModuleTabItem(
                    label = "Absen",
                    icon = Icons.Default.Badge,
                    badge = attendanceCount.toString(),
                    selected = currentScreen == MainScreen.ATTENDANCE,
                    tag = "module_tab_attendance",
                    onClick = { onSelectScreen(MainScreen.ATTENDANCE) }
                )
                ModuleTabItem(
                    label = "Activity",
                    icon = Icons.Default.Assignment,
                    badge = activityCount.toString(),
                    selected = currentScreen == MainScreen.ACTIVITIES,
                    tag = "module_tab_activities",
                    onClick = { onSelectScreen(MainScreen.ACTIVITIES) }
                )
                ModuleTabItem(
                    label = "Material",
                    icon = Icons.Default.Inventory2,
                    badge = materialCount.toString(),
                    selected = currentScreen == MainScreen.MATERIALS,
                    tag = "module_tab_materials",
                    onClick = { onSelectScreen(MainScreen.MATERIALS) }
                )
            }
            HorizontalDivider(color = Slate200)
        }
    }
}

@Composable
private fun ModuleTabItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Color.White else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) SafetyOrange600 else Slate600,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Slate900 else Slate600,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) SafetyOrange100 else Slate200
            ) {
                Text(
                    badge,
                    color = if (selected) SafetyOrange700 else Slate700,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun TopAppBarHeader(
    projectName: String,
    currentRole: UserRole,
    cloudRoleLabel: String,
    isCloudAdmin: Boolean,
    onSelectRole: (UserRole) -> Unit,
    onToggleAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    var roleExpanded by remember { mutableStateOf(false) }

    Surface(color = Slate950, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                val logoPreviewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.siro_logo_icon_1798156512185)
                } else {
                    null
                }
                AsyncImage(
                    model = R.drawable.siro_logo_icon_1798156512185,
                    contentDescription = "SIRO-2703 Logo",
                    placeholder = logoPreviewPainter,
                    error = logoPreviewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SIRO-2703", color = Color.White, style = MaterialTheme.typography.titleSmall)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Slate800,
                            border = BorderStroke(1.dp, Slate700)
                        ) {
                            Text(
                                cloudRoleLabel.take(14),
                                color = SafetyOrange400,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        projectName,
                        color = Slate400,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate900,
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { roleExpanded = true }
                            .testTag("role_selector_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Text(currentRole.badgeLabel.take(10), color = Slate100, style = MaterialTheme.typography.labelSmall)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Slate400, modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = roleExpanded, onDismissRequest = { roleExpanded = false }) {
                        UserRole.entries.forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role.displayName) },
                                onClick = {
                                    roleExpanded = false
                                    onSelectRole(role)
                                }
                            )
                        }
                    }
                }

                if (isCloudAdmin) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate900,
                        border = BorderStroke(1.dp, Slate700),
                        modifier = Modifier.testTag("admin_setup_button")
                    ) {
                        IconButton(onClick = onToggleAdmin) {
                            Icon(Icons.Default.Tune, contentDescription = "Project Admin Setup & Akun Vendor", tint = Slate200, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Slate900,
                    border = BorderStroke(1.dp, Slate700),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar Akun Google", tint = Slate200, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceSubHeader(
    reportTitle: String,
    reportDate: String,
    reportStatus: String,
    activeTab: WorkspaceTab,
    photoCount: Int,
    issueCount: Int,
    onBack: () -> Unit,
    onSelectTab: (WorkspaceTab) -> Unit
) {
    val (stBg, stFg) = when (reportStatus) {
        ReportStatuses.APPROVED -> Emerald100 to Emerald700
        ReportStatuses.SUBMITTED -> Sky100 to Sky800
        ReportStatuses.REVISION_REQUESTED -> Red100 to Red800
        else -> Amber100 to Amber800
    }

    Surface(color = Color.White, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = Slate100) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Slate700, modifier = Modifier.size(18.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            reportTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = Slate900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(shape = RoundedCornerShape(50), color = stBg) {
                            Text(reportStatus, color = stFg, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                    Text(reportDate, style = MaterialTheme.typography.labelSmall, color = Slate500)
                }
            }

            // 4 workspace sub-tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate100)
                    .padding(3.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WorkspaceTabButton(
                    label = "Drawing",
                    icon = Icons.Default.Edit,
                    badge = null,
                    selected = activeTab == WorkspaceTab.CANVAS,
                    tag = "tab_canvas",
                    onClick = { onSelectTab(WorkspaceTab.CANVAS) }
                )
                WorkspaceTabButton(
                    label = "Photos",
                    icon = Icons.Default.CameraAlt,
                    badge = photoCount.toString(),
                    badgeBg = Slate200,
                    badgeFg = Slate900,
                    selected = activeTab == WorkspaceTab.PHOTOS,
                    tag = "tab_photos",
                    onClick = { onSelectTab(WorkspaceTab.PHOTOS) }
                )
                WorkspaceTabButton(
                    label = "Issues",
                    icon = Icons.Default.Warning,
                    iconTint = Rose600,
                    badge = issueCount.toString(),
                    badgeBg = Rose100,
                    badgeFg = Rose700,
                    selected = activeTab == WorkspaceTab.ISSUES,
                    tag = "tab_issues",
                    onClick = { onSelectTab(WorkspaceTab.ISSUES) }
                )
                WorkspaceTabButton(
                    label = "Report",
                    icon = Icons.Default.Description,
                    badge = null,
                    selected = activeTab == WorkspaceTab.SUMMARY,
                    tag = "tab_summary",
                    onClick = { onSelectTab(WorkspaceTab.SUMMARY) }
                )
            }
            HorizontalDivider(color = Slate200)
        }
    }
}

@Composable
private fun WorkspaceTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String?,
    selected: Boolean,
    tag: String,
    iconTint: Color = if (selected) Slate900 else Slate600,
    badgeBg: Color = Slate200,
    badgeFg: Color = Slate900,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Color.White else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Slate900 else Slate600
            )
            if (badge != null) {
                Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                    Text(
                        badge,
                        color = badgeFg,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}
