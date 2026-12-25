package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val activeSheetId: String,
    val sheetsJson: String,
    val statusesJson: String,
    val createdAt: Long
)

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val date: String,
    val zone: String,
    val vendor: String,
    val workerCount: String,
    val manpower: String,
    val safety: String,
    val activitiesJson: String,
    val issuesNote: String,
    val notes: String,
    val status: String,
    val supervisorComment: String,
    val markingsJson: String,
    val photosJson: String,
    val auditLogJson: String,
    val createdAt: Long
)

@Entity(tableName = "issues")
data class IssueEntity(
    @PrimaryKey val id: String,
    val code: String,
    val projectId: String,
    val sheetId: String,
    val date: String,
    val title: String,
    val area: String,
    val reportedBy: String,
    val category: String,
    val severity: String,
    val status: String,
    val description: String,
    val solution: String,
    val notes: String,
    val markerX: Float?,
    val markerY: Float?,
    val photosJson: String,
    val historyJson: String,
    val createdAt: Long
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val activeProjectId: String,
    val supervisorPin: String,
    val adminPin: String,
    val customWorkActivitiesJson: String
)

@Entity(tableName = "subkon_attendance")
data class SubkonAttendanceEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val date: String,
    val vendorName: String,
    val workerName: String,
    val role: String,
    val shift: String,
    val status: String,
    val checkInTime: String,
    val checkOutTime: String,
    val zone: String,
    val apdChecked: Boolean,
    val notes: String,
    val createdAt: Long
)

@Entity(tableName = "subkon_activities")
data class SubkonActivityEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val date: String,
    val vendorName: String,
    val shift: String,
    val zone: String,
    val category: String,
    val activityTitle: String,
    val description: String,
    val manpowerCount: Int,
    val progressPercent: Int,
    val targetOutput: String,
    val actualOutput: String,
    val status: String,
    val permitNumber: String,
    val blockers: String,
    val photosJson: String,
    val reportedBy: String,
    val createdAt: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(report: ReportEntity)

    @Query("DELETE FROM reports WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface IssueDao {
    @Query("SELECT * FROM issues ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<IssueEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(issue: IssueEntity)

    @Query("DELETE FROM issues WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}

@Dao
interface SubkonAttendanceDao {
    @Query("SELECT * FROM subkon_attendance ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<SubkonAttendanceEntity>>

    @Query("SELECT COUNT(*) FROM subkon_attendance")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SubkonAttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SubkonAttendanceEntity>)

    @Query("DELETE FROM subkon_attendance WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SubkonActivityDao {
    @Query("SELECT * FROM subkon_activities ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<SubkonActivityEntity>>

    @Query("SELECT COUNT(*) FROM subkon_activities")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SubkonActivityEntity)

    @Query("DELETE FROM subkon_activities WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        ReportEntity::class,
        IssueEntity::class,
        AppSettingsEntity::class,
        SubkonAttendanceEntity::class,
        SubkonActivityEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SiroDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun reportDao(): ReportDao
    abstract fun issueDao(): IssueDao
    abstract fun settingsDao(): SettingsDao
    abstract fun attendanceDao(): SubkonAttendanceDao
    abstract fun activityDao(): SubkonActivityDao

    companion object {
        @Volatile
        private var INSTANCE: SiroDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subkon_attendance` (
                        `id` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `vendorName` TEXT NOT NULL,
                        `workerName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `shift` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `checkInTime` TEXT NOT NULL,
                        `checkOutTime` TEXT NOT NULL,
                        `zone` TEXT NOT NULL,
                        `apdChecked` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subkon_activities` (
                        `id` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `vendorName` TEXT NOT NULL,
                        `shift` TEXT NOT NULL,
                        `zone` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `activityTitle` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `manpowerCount` INTEGER NOT NULL,
                        `progressPercent` INTEGER NOT NULL,
                        `targetOutput` TEXT NOT NULL,
                        `actualOutput` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `permitNumber` TEXT NOT NULL,
                        `blockers` TEXT NOT NULL,
                        `photosJson` TEXT NOT NULL,
                        `reportedBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `subkon_attendance` ADD COLUMN `projectName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `subkon_activities` ADD COLUMN `projectName` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): SiroDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SiroDatabase::class.java,
                    "siro_1992_room.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
        }
    }
}

object JsonCodec {
    private val moshi: Moshi = Moshi.Builder().build()

    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )
    private val sheetsAdapter = moshi.adapter<List<BlueprintSheet>>(
        Types.newParameterizedType(List::class.java, BlueprintSheet::class.java)
    )
    private val statusesAdapter = moshi.adapter<List<WorkStatus>>(
        Types.newParameterizedType(List::class.java, WorkStatus::class.java)
    )
    private val markingsAdapter = moshi.adapter<List<TrunkingMarking>>(
        Types.newParameterizedType(List::class.java, TrunkingMarking::class.java)
    )
    private val photosAdapter = moshi.adapter<List<PhotoEvidence>>(
        Types.newParameterizedType(List::class.java, PhotoEvidence::class.java)
    )
    private val auditAdapter = moshi.adapter<List<AuditEntry>>(
        Types.newParameterizedType(List::class.java, AuditEntry::class.java)
    )
    private val historyAdapter = moshi.adapter<List<IssueHistoryEntry>>(
        Types.newParameterizedType(List::class.java, IssueHistoryEntry::class.java)
    )

    fun encodeStrings(list: List<String>): String = stringListAdapter.toJson(list)
    fun decodeStrings(json: String): List<String> = runCatching { stringListAdapter.fromJson(json) }.getOrNull() ?: emptyList()

    fun encodeSheets(list: List<BlueprintSheet>): String = sheetsAdapter.toJson(list)
    fun decodeSheets(json: String): List<BlueprintSheet> = runCatching { sheetsAdapter.fromJson(json) }.getOrNull() ?: emptyList()

    fun encodeStatuses(list: List<WorkStatus>): String = statusesAdapter.toJson(list)
    fun decodeStatuses(json: String): List<WorkStatus> = runCatching { statusesAdapter.fromJson(json) }.getOrNull() ?: DefaultData.DEFAULT_STATUSES

    fun encodeMarkings(list: List<TrunkingMarking>): String = markingsAdapter.toJson(list)
    fun decodeMarkings(json: String): List<TrunkingMarking> = runCatching { markingsAdapter.fromJson(json) }.getOrNull() ?: emptyList()

    fun encodePhotos(list: List<PhotoEvidence>): String = photosAdapter.toJson(list)
    fun decodePhotos(json: String): List<PhotoEvidence> = runCatching { photosAdapter.fromJson(json) }.getOrNull() ?: emptyList()

    fun encodeAudit(list: List<AuditEntry>): String = auditAdapter.toJson(list)
    fun decodeAudit(json: String): List<AuditEntry> = runCatching { auditAdapter.fromJson(json) }.getOrNull() ?: emptyList()

    fun encodeHistory(list: List<IssueHistoryEntry>): String = historyAdapter.toJson(list)
    fun decodeHistory(json: String): List<IssueHistoryEntry> = runCatching { historyAdapter.fromJson(json) }.getOrNull() ?: emptyList()
}

fun ProjectEntity.toDomain(): Project {
    val parsedSheets = JsonCodec.decodeSheets(sheetsJson).ifEmpty {
        listOf(BlueprintSheet(id = "sheet-$id-1", name = "Sheet 1 - Utama"))
    }
    val validActive = parsedSheets.firstOrNull { it.id == activeSheetId }?.id ?: parsedSheets.first().id
    val parsedStatuses = JsonCodec.decodeStatuses(statusesJson).ifEmpty { DefaultData.DEFAULT_STATUSES }
    return Project(
        id = id,
        name = name,
        activeSheetId = validActive,
        sheets = parsedSheets,
        statuses = parsedStatuses,
        createdAt = createdAt
    )
}

fun Project.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    name = name,
    activeSheetId = activeSheetId,
    sheetsJson = JsonCodec.encodeSheets(sheets),
    statusesJson = JsonCodec.encodeStatuses(statuses),
    createdAt = createdAt
)

fun ReportEntity.toDomain(): DailyReport = DailyReport(
    id = id,
    projectId = projectId,
    date = date,
    zone = zone,
    vendor = vendor,
    workerCount = workerCount,
    manpower = manpower,
    safety = safety,
    activities = JsonCodec.decodeStrings(activitiesJson),
    issuesNote = issuesNote,
    notes = notes,
    status = status,
    supervisorComment = supervisorComment,
    markings = JsonCodec.decodeMarkings(markingsJson),
    photos = JsonCodec.decodePhotos(photosJson),
    auditLog = JsonCodec.decodeAudit(auditLogJson),
    createdAt = createdAt
)

fun DailyReport.toEntity(): ReportEntity = ReportEntity(
    id = id,
    projectId = projectId,
    date = date,
    zone = zone,
    vendor = vendor,
    workerCount = workerCount,
    manpower = manpower,
    safety = safety,
    activitiesJson = JsonCodec.encodeStrings(activities),
    issuesNote = issuesNote,
    notes = notes,
    status = status,
    supervisorComment = supervisorComment,
    markingsJson = JsonCodec.encodeMarkings(markings),
    photosJson = JsonCodec.encodePhotos(photos),
    auditLogJson = JsonCodec.encodeAudit(auditLog),
    createdAt = createdAt
)

fun IssueEntity.toDomain(): IssueItem = IssueItem(
    id = id,
    code = code,
    projectId = projectId,
    sheetId = sheetId,
    date = date,
    title = title,
    area = area,
    reportedBy = reportedBy,
    category = category,
    severity = severity,
    status = status,
    description = description,
    solution = solution,
    notes = notes,
    marker = if (markerX != null && markerY != null) TrunkingPoint(markerX, markerY) else null,
    photos = JsonCodec.decodePhotos(photosJson),
    history = JsonCodec.decodeHistory(historyJson),
    createdAt = createdAt
)

fun IssueItem.toEntity(): IssueEntity = IssueEntity(
    id = id,
    code = code,
    projectId = projectId,
    sheetId = sheetId,
    date = date,
    title = title,
    area = area,
    reportedBy = reportedBy,
    category = category,
    severity = severity,
    status = status,
    description = description,
    solution = solution,
    notes = notes,
    markerX = marker?.x,
    markerY = marker?.y,
    photosJson = JsonCodec.encodePhotos(photos),
    historyJson = JsonCodec.encodeHistory(history),
    createdAt = createdAt
)

fun AppSettingsEntity.toDomain(): AppSettings = AppSettings(
    activeProjectId = activeProjectId,
    supervisorPin = supervisorPin,
    adminPin = adminPin,
    customWorkActivities = JsonCodec.decodeStrings(customWorkActivitiesJson)
)

fun AppSettings.toEntity(): AppSettingsEntity = AppSettingsEntity(
    id = 1,
    activeProjectId = activeProjectId,
    supervisorPin = supervisorPin,
    adminPin = adminPin,
    customWorkActivitiesJson = JsonCodec.encodeStrings(customWorkActivities)
)

fun SubkonAttendanceEntity.toDomain(): SubkonAttendance = SubkonAttendance(
    id = id,
    projectId = projectId,
    projectName = projectName,
    date = date,
    vendorName = vendorName,
    workerName = workerName,
    role = role,
    shift = shift,
    status = status,
    checkInTime = checkInTime,
    checkOutTime = checkOutTime,
    zone = zone,
    apdChecked = apdChecked,
    notes = notes,
    createdAt = createdAt
)

fun SubkonAttendance.toEntity(): SubkonAttendanceEntity = SubkonAttendanceEntity(
    id = id,
    projectId = projectId,
    projectName = projectName,
    date = date,
    vendorName = vendorName,
    workerName = workerName,
    role = role,
    shift = shift,
    status = status,
    checkInTime = checkInTime,
    checkOutTime = checkOutTime,
    zone = zone,
    apdChecked = apdChecked,
    notes = notes,
    createdAt = createdAt
)

fun SubkonActivityEntity.toDomain(): SubkonActivity = SubkonActivity(
    id = id,
    projectId = projectId,
    projectName = projectName,
    date = date,
    vendorName = vendorName,
    shift = shift,
    zone = zone,
    category = category,
    activityTitle = activityTitle,
    description = description,
    manpowerCount = manpowerCount,
    progressPercent = progressPercent,
    targetOutput = targetOutput,
    actualOutput = actualOutput,
    status = status,
    permitNumber = permitNumber,
    blockers = blockers,
    photos = JsonCodec.decodePhotos(photosJson),
    reportedBy = reportedBy,
    createdAt = createdAt
)

fun SubkonActivity.toEntity(): SubkonActivityEntity = SubkonActivityEntity(
    id = id,
    projectId = projectId,
    projectName = projectName,
    date = date,
    vendorName = vendorName,
    shift = shift,
    zone = zone,
    category = category,
    activityTitle = activityTitle,
    description = description,
    manpowerCount = manpowerCount,
    progressPercent = progressPercent,
    targetOutput = targetOutput,
    actualOutput = actualOutput,
    status = status,
    permitNumber = permitNumber,
    blockers = blockers,
    photosJson = JsonCodec.encodePhotos(photos),
    reportedBy = reportedBy,
    createdAt = createdAt
)
