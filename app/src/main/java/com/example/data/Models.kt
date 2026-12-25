package com.example.data

import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class UserRole(val key: String, val displayName: String, val badgeLabel: String) {
    TECHNICIAN("technician", "Field Tech", "Field Tech"),
    SUPERVISOR("supervisor", "Supervisor", "Supervisor"),
    ADMIN("admin", "Project Admin", "Project Admin");

    companion object {
        fun fromKey(key: String?): UserRole = entries.firstOrNull { it.key == key } ?: TECHNICIAN
    }
}

enum class MainScreen {
    REPORTS,
    ATTENDANCE,
    ACTIVITIES,
    MATERIALS,
    WORKSPACE,
    ADMIN
}

enum class WorkspaceTab(val label: String) {
    CANVAS("Drawing"),
    PHOTOS("Photos"),
    ISSUES("Issues"),
    SUMMARY("Report")
}

enum class DrawingTool(val label: String) {
    PAN("Move"),
    LINE("Line"),
    ISSUE("Issue"),
    SELECT("Select")
}

enum class ExportPaperSize(val key: String, val label: String) {
    A4("a4", "A4 (Default)"),
    A3("a3", "A3 (Large)")
}

enum class ExportOrientation(val key: String, val label: String) {
    AUTO("auto", "Auto Fit"),
    PORTRAIT("portrait", "Portrait"),
    LANDSCAPE("landscape", "Landscape"),
    ROTATE_90("rotate90", "Rotate 90°")
}

enum class ExportFormat(val key: String, val label: String) {
    PDF("pdf", "PDF Document"),
    PNG("png", "PNG Image"),
    JPG("jpg", "JPG Image")
}

object ReportStatuses {
    const val DRAFT = "Draft"
    const val SUBMITTED = "Submitted"
    const val APPROVED = "Approved"
    const val REVISION_REQUESTED = "Revision Requested"
}

object IssueStatuses {
    const val OPEN = "Open"
    const val IN_PROGRESS = "In Progress"
    const val RESOLVED = "Resolved"
    const val CLOSED = "Closed"
    val ALL = listOf(OPEN, IN_PROGRESS, RESOLVED, CLOSED)
}

object IssueSeverities {
    const val LOW = "Low"
    const val MEDIUM = "Medium"
    const val HIGH = "High"
    const val CRITICAL = "Critical"
    val ALL = listOf(LOW, MEDIUM, HIGH, CRITICAL)
}

val ISSUE_CATEGORIES = listOf(
    "Clash / Obstruction",
    "Routing Alignment",
    "Support / Hanger",
    "Access / Permit",
    "Material / Spec",
    "Safety / K3",
    "Other"
)

@JsonClass(generateAdapter = true)
data class WorkStatus(
    val id: String,
    val label: String,
    val colorHex: String
)

@JsonClass(generateAdapter = true)
data class BlueprintSheet(
    val id: String,
    val name: String,
    val blueprintName: String = "Belum ada denah diunggah",
    val blueprintPath: String = "",
    val blueprintUrl: String = "",
    val blueprintStoragePath: String = ""
)

data class Project(
    val id: String,
    val name: String,
    val activeSheetId: String,
    val sheets: List<BlueprintSheet>,
    val statuses: List<WorkStatus>,
    val createdAt: Long = System.currentTimeMillis()
) {
    val activeSheet: BlueprintSheet
        get() = sheets.firstOrNull { it.id == activeSheetId } ?: sheets.first()

    val defaultSheetId: String
        get() = sheets.firstOrNull()?.id ?: ""
}

@JsonClass(generateAdapter = true)
data class TrunkingPoint(
    val x: Float,
    val y: Float
)

@JsonClass(generateAdapter = true)
data class TrunkingMarking(
    val id: String,
    val sheetId: String,
    val statusId: String,
    val width: Float = 14f,
    val start: TrunkingPoint,
    val end: TrunkingPoint
)

@JsonClass(generateAdapter = true)
data class PhotoEvidence(
    val id: String,
    val filePath: String,
    val aspectRatio: Float = 4f / 3f,
    val caption: String = "",
    val timestamp: String = currentTimeStamp(),
    val downloadUrl: String = "",
    val storagePath: String = ""
)

@JsonClass(generateAdapter = true)
data class AuditEntry(
    val time: String,
    val actor: String,
    val action: String
)

data class DailyReport(
    val id: String,
    val projectId: String,
    val date: String,
    val zone: String,
    val vendor: String = "",
    val workerCount: String = "",
    val manpower: String = "",
    val safety: String = "Zero Accident / APD Lengkap",
    val activities: List<String> = emptyList(),
    val issuesNote: String = "",
    val notes: String = "",
    val status: String = ReportStatuses.DRAFT,
    val supervisorComment: String = "",
    val markings: List<TrunkingMarking> = emptyList(),
    val photos: List<PhotoEvidence> = emptyList(),
    val auditLog: List<AuditEntry> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    fun markingsForSheet(sheetId: String, defaultSheetId: String): List<TrunkingMarking> =
        markings.filter { (it.sheetId.ifBlank { defaultSheetId }) == sheetId }
}

@JsonClass(generateAdapter = true)
data class IssueHistoryEntry(
    val time: String,
    val actor: String,
    val note: String
)

data class IssueItem(
    val id: String,
    val code: String,
    val projectId: String,
    val sheetId: String,
    val date: String,
    val title: String,
    val area: String,
    val reportedBy: String,
    val category: String = "Clash / Obstruction",
    val severity: String = IssueSeverities.MEDIUM,
    val status: String = IssueStatuses.OPEN,
    val description: String = "",
    val solution: String = "",
    val notes: String = "",
    val marker: TrunkingPoint? = null,
    val photos: List<PhotoEvidence> = emptyList(),
    val history: List<IssueHistoryEntry> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class AppSettings(
    val activeProjectId: String = "proj-main-upload",
    val supervisorPin: String = "",
    val adminPin: String = "",
    val customWorkActivities: List<String> = emptyList()
)

object AttendanceStatuses {
    const val PRESENT = "Hadir"
    const val OVERTIME = "Lembur"
    const val PERMIT = "Izin"
    const val SICK = "Sakit"
    const val ABSENT = "Alpha"
    val ALL = listOf(PRESENT, OVERTIME, PERMIT, SICK, ABSENT)
}

object SubkonShifts {
    const val DAY = "Day Shift"
    const val NIGHT = "Night Shift"
    const val OVERTIME = "Overtime"
    val ALL = listOf(DAY, NIGHT, OVERTIME)
}

val SUBKON_ROLES = listOf(
    "Supervisor",
    "HSE / Safety Officer",
    "Lead / Foreman",
    "Installer",
    "Jointer / Splicer",
    "Technician / QC",
    "Rigger / Helper",
    "Other"
)

object ActivityStatuses {
    const val PLANNED = "Planned"
    const val IN_PROGRESS = "In Progress"
    const val COMPLETED = "Completed"
    const val BLOCKED = "Blocked"
    val ALL = listOf(PLANNED, IN_PROGRESS, COMPLETED, BLOCKED)
}

val SUBKON_ACTIVITY_CATEGORIES = listOf(
    "Mekanikal",
    "Elektrikal",
    "HVAC / Piping",
    "Plumbing",
    "ICT / Fiber Optic",
    "Cable Tray & Trunking",
    "Grounding & Bonding",
    "Firestop",
    "Testing & Commissioning",
    "HSE / K3"
)

data class SubkonAttendance(
    val id: String,
    val projectId: String,
    val projectName: String = "",
    val date: String,
    val vendorName: String,
    val workerName: String,
    val role: String = "Installer",
    val shift: String = SubkonShifts.DAY,
    val status: String = AttendanceStatuses.PRESENT,
    val checkInTime: String = currentTimeStamp(),
    val checkOutTime: String = "",
    val zone: String = "Data Hall A1",
    val apdChecked: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class SubkonActivity(
    val id: String,
    val projectId: String,
    val projectName: String = "",
    val date: String,
    val vendorName: String,
    val shift: String = SubkonShifts.DAY,
    val zone: String = "Data Hall A1",
    val category: String = "",
    val activityTitle: String,
    val description: String = "",
    val manpowerCount: Int = 1,
    val progressPercent: Int = 0,
    val targetOutput: String = "",
    val actualOutput: String = "",
    val status: String = ActivityStatuses.IN_PROGRESS,
    val permitNumber: String = "",
    val blockers: String = "",
    val photos: List<PhotoEvidence> = emptyList(),
    val reportedBy: String = "Field Tech",
    val createdAt: Long = System.currentTimeMillis()
)

fun shiftIsoDate(dateStr: String, deltaDays: Int): String {
    return runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = sdf.parse(dateStr) ?: return dateStr
        val cal = java.util.Calendar.getInstance().apply {
            time = parsed
            add(java.util.Calendar.DAY_OF_MONTH, deltaDays)
        }
        sdf.format(cal.time)
    }.getOrDefault(dateStr)
}

object DefaultData {
    val DEFAULT_STATUSES = listOf(
        WorkStatus(id = "drilling", label = "Drilling completed", colorHex = "#EAB308"),
        WorkStatus(id = "hanger", label = "Hanger/Bracket installed", colorHex = "#3B82F6"),
        WorkStatus(id = "trunking", label = "Trunking installed", colorHex = "#22C55E"),
        WorkStatus(id = "pending", label = "Pending / Issue", colorHex = "#EF4444"),
        WorkStatus(id = "planned", label = "Planned / Not started", colorHex = "#94A3B8")
    )

    val DEFAULT_WORK_ACTIVITIES = listOf(
        "Preparation & setting out",
        "Support & bracket installation",
        "Cable tray/trunking/wiremesh installation",
        "Fitting & Accessories installation",
        "Jointing connection",
        "Grounding & bonding",
        "Alignment & Quality Control"
    )

    val STROKE_WIDTHS = listOf(10f, 14f, 20f, 28f)
}

fun todayIsoDate(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun currentTimeStamp(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())

fun currentDateTimeStamp(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

fun parseHexColor(hex: String, fallback: Long = 0xFF94A3B8): Long {
    return try {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> ("FF$clean").toLong(16)
            8 -> clean.toLong(16)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

fun issueStatusColorInt(status: String): Int = when (status) {
    IssueStatuses.IN_PROGRESS -> 0xFFF59E0B.toInt()
    IssueStatuses.RESOLVED -> 0xFF10B981.toInt()
    IssueStatuses.CLOSED -> 0xFF64748B.toInt()
    else -> 0xFFE11D48.toInt()
}
