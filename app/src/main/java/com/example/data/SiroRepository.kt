package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SiroRepository(
    private val db: SiroDatabase,
    private val media: MediaStorageHelper
) {
    val projects: Flow<List<Project>> = db.projectDao().observeAll().map { list -> list.map { it.toDomain() } }
    val reports: Flow<List<DailyReport>> = db.reportDao().observeAll().map { list -> list.map { it.toDomain() } }
    val issues: Flow<List<IssueItem>> = db.issueDao().observeAll().map { list -> list.map { it.toDomain() } }
    val settings: Flow<AppSettings> = db.settingsDao().observe().map { it?.toDomain() ?: AppSettings() }
    val attendances: Flow<List<SubkonAttendance>> = db.attendanceDao().observeAll().map { list -> list.map { it.toDomain() } }
    val activities: Flow<List<SubkonActivity>> = db.activityDao().observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun ensureSeeded() {
        ensureSubkonSeeded()
        if (db.projectDao().count() > 0) return

        val samplePath = media.generateDefaultSampleBlueprint()
        val today = todayIsoDate()
        val now = System.currentTimeMillis()

        val mainProj = Project(
            id = "proj-main-upload",
            name = "Workspace Utama (Upload Denah)",
            activeSheetId = "sheet-main-1",
            sheets = listOf(
                BlueprintSheet(
                    id = "sheet-main-1",
                    name = "Sheet 1 - Utama",
                    blueprintName = "Belum ada denah diunggah",
                    blueprintPath = ""
                )
            ),
            statuses = DefaultData.DEFAULT_STATUSES,
            createdAt = now
        )

        val demoProj = Project(
            id = "proj-sample-demo",
            name = "Sample Demo Workspace (JKT-04)",
            activeSheetId = "sheet-demo-1",
            sheets = listOf(
                BlueprintSheet(
                    id = "sheet-demo-1",
                    name = "Sheet 1 - Hall A",
                    blueprintName = "JKT04-DH1-TRUNKING-LAYOUT.pdf",
                    blueprintPath = samplePath
                )
            ),
            statuses = DefaultData.DEFAULT_STATUSES,
            createdAt = now + 10
        )

        db.projectDao().upsert(mainProj.toEntity())
        db.projectDao().upsert(demoProj.toEntity())

        val mainReport = DailyReport(
            id = "rep-main-1",
            projectId = "proj-main-upload",
            date = today,
            zone = "Data Hall - Trunking Area",
            safety = "Zero Accident / APD Lengkap",
            notes = "Unggah denah proyek lalu mulai menandai jalur trunking.",
            status = ReportStatuses.DRAFT,
            auditLog = listOf(
                AuditEntry(time = "08:00", actor = "System", action = "Workspace utama siap digunakan")
            ),
            createdAt = now
        )

        val demoReport = DailyReport(
            id = "rep-demo-1",
            projectId = "proj-sample-demo",
            date = today,
            zone = "Data Hall 1 - Corridor A-B & Pod A",
            vendor = "PT Mitra Infrastruktur DC",
            workerCount = "8",
            manpower = "1 Supervisor, 2 Jointer, 5 Installer",
            safety = "Zero Accident / APD Lengkap",
            activities = listOf(
                "Support & bracket installation",
                "Cable tray/trunking/wiremesh installation",
                "Grounding & bonding"
            ),
            notes = "Instalasi overhead fiber trunking Pod A & koridor utama berjalan lancar.",
            status = ReportStatuses.DRAFT,
            markings = listOf(
                TrunkingMarking(
                    id = "m1",
                    sheetId = "sheet-demo-1",
                    statusId = "trunking",
                    width = 18f,
                    start = TrunkingPoint(140f, 336f),
                    end = TrunkingPoint(880f, 336f)
                ),
                TrunkingMarking(
                    id = "m2",
                    sheetId = "sheet-demo-1",
                    statusId = "hanger",
                    width = 18f,
                    start = TrunkingPoint(880f, 336f),
                    end = TrunkingPoint(1420f, 336f)
                ),
                TrunkingMarking(
                    id = "m3",
                    sheetId = "sheet-demo-1",
                    statusId = "drilling",
                    width = 16f,
                    start = TrunkingPoint(140f, 636f),
                    end = TrunkingPoint(760f, 636f)
                )
            ),
            auditLog = listOf(
                AuditEntry(time = "08:30", actor = "Field Tech", action = "Created sample daily progress report")
            ),
            createdAt = now + 20
        )

        db.reportDao().upsert(mainReport.toEntity())
        db.reportDao().upsert(demoReport.toEntity())
        db.settingsDao().upsert(
            AppSettings(activeProjectId = "proj-main-upload").toEntity()
        )
    }

    private suspend fun ensureSubkonSeeded() {
        val today = todayIsoDate()
        val now = System.currentTimeMillis()
        if (db.attendanceDao().count() == 0) {
            val sampleAttendance = listOf(
                SubkonAttendance(
                    id = "att-demo-1",
                    projectId = "proj-sample-demo",
                    projectName = "Sample Demo Workspace (JKT-04)",
                    date = today,
                    vendorName = "PT Mitra Infrastruktur DC",
                    workerName = "Budi Santoso",
                    role = "Supervisor",
                    shift = SubkonShifts.DAY,
                    status = AttendanceStatuses.PRESENT,
                    checkInTime = "07:45",
                    checkOutTime = "",
                    zone = "Data Hall 1 - Corridor A-B",
                    apdChecked = true,
                    notes = "Briefing toolbox selesai",
                    createdAt = now
                ),
                SubkonAttendance(
                    id = "att-demo-2",
                    projectId = "proj-sample-demo",
                    projectName = "Sample Demo Workspace (JKT-04)",
                    date = today,
                    vendorName = "PT Mitra Infrastruktur DC",
                    workerName = "Andi Pratama",
                    role = "Installer",
                    shift = SubkonShifts.DAY,
                    status = AttendanceStatuses.PRESENT,
                    checkInTime = "07:52",
                    checkOutTime = "",
                    zone = "Data Hall 1 - Pod A",
                    apdChecked = true,
                    notes = "",
                    createdAt = now + 10
                ),
                SubkonAttendance(
                    id = "att-demo-3",
                    projectId = "proj-sample-demo",
                    projectName = "Sample Demo Workspace (JKT-04)",
                    date = today,
                    vendorName = "PT Sinar Fiber Nusantara",
                    workerName = "Dedi Kurniawan",
                    role = "Jointer / Splicer",
                    shift = SubkonShifts.DAY,
                    status = AttendanceStatuses.OVERTIME,
                    checkInTime = "07:58",
                    checkOutTime = "",
                    zone = "MMR-01 (Fiber Entry)",
                    apdChecked = true,
                    notes = "Target terminasi 96 core",
                    createdAt = now + 20
                ),
                SubkonAttendance(
                    id = "att-demo-4",
                    projectId = "proj-sample-demo",
                    projectName = "Sample Demo Workspace (JKT-04)",
                    date = today,
                    vendorName = "PT Mitra Infrastruktur DC",
                    workerName = "Rizky Hidayat",
                    role = "HSE / Safety Officer",
                    shift = SubkonShifts.DAY,
                    status = AttendanceStatuses.PRESENT,
                    checkInTime = "07:30",
                    checkOutTime = "",
                    zone = "Data Hall 1 - All Zones",
                    apdChecked = true,
                    notes = "Inspeksi scaffolding & PTW",
                    createdAt = now + 30
                )
            )
            db.attendanceDao().upsertAll(sampleAttendance.map { it.toEntity() })
        }

        if (db.activityDao().count() == 0) {
            val sampleActivities = listOf(
                SubkonActivity(
                    id = "act-demo-1",
                    projectId = "proj-sample-demo",
                    projectName = "Sample Demo Workspace (JKT-04)",
                    date = today,
                    vendorName = "PT Mitra Infrastruktur DC",
                    shift = SubkonShifts.DAY,
                    zone = "Data Hall 1 - Corridor A-B",
                    category = "Elektrikal",
                    activityTitle = "Pemasangan Overhead Fiber Trunking 300mm",
                    description = "Instalasi tray dan jointing bracket sepanjang jalur utama koridor A-B.",
                    manpowerCount = 5,
                    progressPercent = 75,
                    targetOutput = "48 mtr trunking",
                    actualOutput = "36 mtr terpasang",
                    status = ActivityStatuses.IN_PROGRESS,
                    permitNumber = "PTW-DC-2026-041",
                    blockers = "",
                    reportedBy = "Budi Santoso",
                    createdAt = now
                ),
                SubkonActivity(
                    id = "act-demo-2",
                    projectId = "proj-sample-demo",
                    projectName = "Sample Demo Workspace (JKT-04)",
                    date = today,
                    vendorName = "PT Sinar Fiber Nusantara",
                    shift = SubkonShifts.DAY,
                    zone = "MMR-01 → Pod A",
                    category = "ICT / Fiber Optic",
                    activityTitle = "Penarikan & Terminasi Kabel FO Backbone 96C",
                    description = "Pulling trunk FO dari rak ODF MMR-01 menuju Row A Rack 01-04.",
                    manpowerCount = 3,
                    progressPercent = 40,
                    targetOutput = "4 link terminated",
                    actualOutput = "2 link selesai QC",
                    status = ActivityStatuses.IN_PROGRESS,
                    permitNumber = "PTW-DC-2026-042",
                    blockers = "Menunggu akses izin kerja rak Row A-04 dari tim operasi.",
                    reportedBy = "Dedi Kurniawan",
                    createdAt = now + 20
                )
            )
            sampleActivities.forEach { db.activityDao().upsert(it.toEntity()) }
        }
    }

    // Optional cloud sync hooks wired by MainActivity when authenticated
    var onProjectSaved: ((Project) -> Unit)? = null
    var onReportSaved: ((DailyReport) -> Unit)? = null
    var onReportDeleted: ((String) -> Unit)? = null
    var onIssueSaved: ((IssueItem) -> Unit)? = null
    var onIssueDeleted: ((String) -> Unit)? = null

    suspend fun saveProjectLocalOnly(project: Project) = db.projectDao().upsert(project.toEntity())
    suspend fun saveReportLocalOnly(report: DailyReport) = db.reportDao().upsert(report.toEntity())
    suspend fun saveIssueLocalOnly(issue: IssueItem) = db.issueDao().upsert(issue.toEntity())

    suspend fun saveProject(project: Project) {
        db.projectDao().upsert(project.toEntity())
        onProjectSaved?.invoke(project)
    }

    suspend fun saveReport(report: DailyReport) {
        db.reportDao().upsert(report.toEntity())
        onReportSaved?.invoke(report)
    }

    suspend fun deleteReport(reportId: String) {
        db.reportDao().deleteById(reportId)
        onReportDeleted?.invoke(reportId)
    }

    suspend fun saveIssue(issue: IssueItem) {
        db.issueDao().upsert(issue.toEntity())
        onIssueSaved?.invoke(issue)
    }

    suspend fun deleteIssue(issueId: String) {
        db.issueDao().deleteById(issueId)
        onIssueDeleted?.invoke(issueId)
    }

    suspend fun saveSettings(settings: AppSettings) = db.settingsDao().upsert(settings.toEntity())
    suspend fun getSettings(): AppSettings = db.settingsDao().get()?.toDomain() ?: AppSettings()
    suspend fun saveAttendance(item: SubkonAttendance) = db.attendanceDao().upsert(item.toEntity())
    suspend fun saveAttendances(items: List<SubkonAttendance>) = db.attendanceDao().upsertAll(items.map { it.toEntity() })
    suspend fun deleteAttendance(id: String) = db.attendanceDao().deleteById(id)
    suspend fun saveActivity(item: SubkonActivity) = db.activityDao().upsert(item.toEntity())
    suspend fun deleteActivity(id: String) = db.activityDao().deleteById(id)
}
