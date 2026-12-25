package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.AuditEntry
import com.example.data.BlueprintSheet
import com.example.data.DailyReport
import com.example.data.IssueHistoryEntry
import com.example.data.IssueItem
import com.example.data.PhotoEvidence
import com.example.data.Project
import com.example.data.TrunkingMarking
import com.example.data.TrunkingPoint
import com.example.data.WorkStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Syncs Projects (including blueprint images), DailyReports (markings + photos),
 * Issues (marker + photos), and Activity photos between Room/local files and
 * Firebase Firestore (including chunked media storage) so Android APK and Web PWA share real-time state.
 */
class CloudProjectSync(context: Context) {

    private val appContext = context.applicationContext
    val storage = CloudStorageHelper(appContext)

    init {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
        }
    }

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Sesi login berakhir.")

    // =========================================================================
    // MAPPING HELPERS
    // =========================================================================
    private fun photoToMap(p: PhotoEvidence): Map<String, Any> = mapOf(
        "id" to p.id,
        "url" to p.downloadUrl,
        "storagePath" to p.storagePath,
        "caption" to p.caption,
        "timestamp" to p.timestamp,
        "aspectRatio" to p.aspectRatio.toDouble()
    )

    fun mapToPhoto(m: Map<String, Any>): PhotoEvidence {
        val id = (m["id"] as? String).orEmpty()
        val url = (m["url"] as? String).orEmpty()
        val storagePath = (m["storagePath"] as? String).orEmpty()
        val caption = (m["caption"] as? String).orEmpty()
        val timestamp = (m["timestamp"] as? String).orEmpty()
        val ratio = (m["aspectRatio"] as? Number)?.toFloat() ?: (4f / 3f)
        return PhotoEvidence(
            id = id,
            filePath = "",
            aspectRatio = ratio,
            caption = caption,
            timestamp = timestamp,
            downloadUrl = url,
            storagePath = storagePath
        )
    }

    suspend fun uploadPendingPhotos(
        ownerUid: String,
        entityType: String,
        entityId: String,
        photos: List<PhotoEvidence>
    ): List<PhotoEvidence> {
        return photos.map { photo ->
            if (CloudStorageHelper.isRemoteUrl(photo.downloadUrl) || photo.filePath.isBlank()) {
                photo
            } else {
                val res = storage.uploadPhotoFile(ownerUid, entityType, entityId, photo.id, photo.filePath)
                val uploaded = res.getOrNull()
                if (uploaded != null) {
                    photo.copy(downloadUrl = uploaded.downloadUrl, storagePath = uploaded.storagePath)
                } else {
                    photo
                }
            }
        }
    }

    // =========================================================================
    // PROJECTS & BLUEPRINTS
    // =========================================================================
    fun observeProjects(): Flow<List<CloudProjectDoc>> = callbackFlow {
        val path = "projects"
        val reg = db.collection(path).addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(CloudProjectDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.orEmpty().sortedBy { it.createdAt?.seconds ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveProject(project: Project, isAdmin: Boolean): Result<Project> {
        val path = "projects/${project.id}"
        return try {
            val uid = requireUid()
            val syncedSheets = project.sheets.map { sheet ->
                if (CloudStorageHelper.isRemoteUrl(sheet.blueprintUrl) || sheet.blueprintPath.isBlank()) {
                    sheet
                } else {
                    val up = storage.uploadBlueprintFile(project.id, sheet.id, sheet.blueprintPath, sheet.blueprintName)
                        .getOrNull()
                    if (up != null) {
                        sheet.copy(blueprintUrl = up.downloadUrl, blueprintStoragePath = up.storagePath)
                    } else {
                        sheet
                    }
                }
            }
            val updatedProject = project.copy(sheets = syncedSheets)
            val sheetsPayload = syncedSheets.map { s ->
                mapOf(
                    "id" to s.id,
                    "name" to s.name,
                    "blueprintName" to s.blueprintName,
                    "blueprintPath" to "",
                    "blueprintUrl" to s.blueprintUrl,
                    "blueprintStoragePath" to s.blueprintStoragePath
                )
            }
            val statusesPayload = updatedProject.statuses.map { st ->
                mapOf("id" to st.id, "label" to st.label, "colorHex" to st.colorHex)
            }
            val ref = db.collection("projects").document(updatedProject.id)
            val snap = ref.get().await()
            if (snap.exists()) {
                val updateMap = if (isAdmin) {
                    mapOf(
                        "name" to updatedProject.name.trim(),
                        "activeSheetId" to updatedProject.activeSheetId,
                        "sheets" to sheetsPayload,
                        "statuses" to statusesPayload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "activeSheetId" to updatedProject.activeSheetId,
                        "sheets" to sheetsPayload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                ref.update(updateMap).await()
            } else if (isAdmin) {
                ref.set(
                    mapOf(
                        "submittedByUid" to uid,
                        "name" to updatedProject.name.trim(),
                        "activeSheetId" to updatedProject.activeSheetId,
                        "sheets" to sheetsPayload,
                        "statuses" to statusesPayload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(updatedProject)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toDomainProject(doc: CloudProjectDoc): Project {
        val sheets = doc.sheets.mapNotNull { m ->
            val id = (m["id"] as? String) ?: return@mapNotNull null
            val name = (m["name"] as? String).orEmpty().ifBlank { "Sheet" }
            val bpName = (m["blueprintName"] as? String).orEmpty()
            val bpUrl = (m["blueprintUrl"] as? String).orEmpty()
            val bpStorage = (m["blueprintStoragePath"] as? String).orEmpty()
            val ext = bpName.substringAfterLast('.', "png").lowercase().take(4).ifBlank { "png" }
            val localCached = if (CloudStorageHelper.isRemoteUrl(bpUrl)) {
                storage.ensureLocalCache(bpUrl, "blueprints", "${doc.id}_$id", if (ext == "pdf") "png" else ext) ?: ""
            } else ""
            BlueprintSheet(
                id = id,
                name = name,
                blueprintName = bpName,
                blueprintPath = localCached,
                blueprintUrl = bpUrl,
                blueprintStoragePath = bpStorage
            )
        }
        val statuses = doc.statuses.mapNotNull { m ->
            val id = (m["id"] as? String) ?: return@mapNotNull null
            val label = (m["label"] as? String).orEmpty()
            val color = (m["colorHex"] as? String).orEmpty().ifBlank { "#94A3B8" }
            WorkStatus(id = id, label = label, colorHex = color)
        }
        return Project(
            id = doc.id,
            name = doc.name,
            activeSheetId = doc.activeSheetId.ifBlank { sheets.firstOrNull()?.id.orEmpty() },
            sheets = sheets,
            statuses = statuses,
            createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    // =========================================================================
    // DAILY REPORTS (Markings + Photos)
    // =========================================================================
    fun observeDailyReports(isAdmin: Boolean, uid: String): Flow<List<CloudDailyReportDoc>> = callbackFlow {
        val path = "daily_reports"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereEqualTo("submittedByUid", uid)
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(CloudDailyReportDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.orEmpty().sortedWith(compareByDescending<CloudDailyReportDoc> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveDailyReport(report: DailyReport, lockedVendor: String): Result<DailyReport> {
        val path = "daily_reports/${report.id}"
        return try {
            val uid = requireUid()
            val syncedPhotos = uploadPendingPhotos(uid, "report", report.id, report.photos)
            val updated = report.copy(
                vendor = if (lockedVendor.isNotBlank()) lockedVendor else report.vendor,
                photos = syncedPhotos
            )
            val markingsPayload = updated.markings.map { mk ->
                mapOf(
                    "id" to mk.id,
                    "sheetId" to mk.sheetId,
                    "statusId" to mk.statusId,
                    "width" to mk.width.toDouble(),
                    "start" to mapOf("x" to mk.start.x.toDouble(), "y" to mk.start.y.toDouble()),
                    "end" to mapOf("x" to mk.end.x.toDouble(), "y" to mk.end.y.toDouble())
                )
            }
            val auditPayload = updated.auditLog.map { a ->
                mapOf("time" to a.time, "actor" to a.actor, "action" to a.action)
            }
            val ref = db.collection("daily_reports").document(updated.id)
            val snap = ref.get().await()
            val common = mapOf(
                "vendorName" to updated.vendor.trim(),
                "projectId" to updated.projectId,
                "date" to updated.date,
                "zone" to updated.zone.trim().ifBlank { "Data Hall" },
                "workerCount" to updated.workerCount,
                "manpower" to updated.manpower,
                "safety" to updated.safety,
                "activities" to updated.activities,
                "issuesNote" to updated.issuesNote,
                "notes" to updated.notes,
                "status" to updated.status,
                "supervisorComment" to updated.supervisorComment,
                "markings" to markingsPayload,
                "photos" to syncedPhotos.map { photoToMap(it) },
                "auditLog" to auditPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                ref.update(common).await()
            } else {
                ref.set(common + mapOf("submittedByUid" to uid, "createdAt" to FieldValue.serverTimestamp()), SetOptions.merge()).await()
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyReport(id: String) {
        runCatching {
            requireUid()
            db.collection("daily_reports").document(id).delete().await()
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun toDomainReport(doc: CloudDailyReportDoc): DailyReport {
        val markings = doc.markings.mapNotNull { m ->
            val id = (m["id"] as? String) ?: return@mapNotNull null
            val startMap = m["start"] as? Map<String, Any> ?: return@mapNotNull null
            val endMap = m["end"] as? Map<String, Any> ?: return@mapNotNull null
            TrunkingMarking(
                id = id,
                sheetId = (m["sheetId"] as? String).orEmpty(),
                statusId = (m["statusId"] as? String).orEmpty().ifBlank { "trunking" },
                width = (m["width"] as? Number)?.toFloat() ?: 14f,
                start = TrunkingPoint(
                    (startMap["x"] as? Number)?.toFloat() ?: 0f,
                    (startMap["y"] as? Number)?.toFloat() ?: 0f
                ),
                end = TrunkingPoint(
                    (endMap["x"] as? Number)?.toFloat() ?: 0f,
                    (endMap["y"] as? Number)?.toFloat() ?: 0f
                )
            )
        }
        val photos = doc.photos.mapNotNull { m ->
            val p = mapToPhoto(m)
            if (p.id.isBlank()) return@mapNotNull null
            val cached = if (CloudStorageHelper.isRemoteUrl(p.downloadUrl)) {
                storage.ensureLocalCache(p.downloadUrl, "photos", "rep_${doc.id}_${p.id}", "jpg") ?: ""
            } else ""
            p.copy(filePath = cached)
        }
        val audit = doc.auditLog.map { m ->
            AuditEntry(
                time = (m["time"] as? String).orEmpty(),
                actor = (m["actor"] as? String).orEmpty(),
                action = (m["action"] as? String).orEmpty()
            )
        }
        return DailyReport(
            id = doc.id,
            projectId = doc.projectId,
            date = doc.date,
            zone = doc.zone,
            vendor = doc.vendorName,
            workerCount = doc.workerCount,
            manpower = doc.manpower,
            safety = doc.safety,
            activities = doc.activities,
            issuesNote = doc.issuesNote,
            notes = doc.notes,
            status = doc.status,
            supervisorComment = doc.supervisorComment,
            markings = markings,
            photos = photos,
            auditLog = audit,
            createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    // =========================================================================
    // ISSUES (Marker + Photos)
    // =========================================================================
    fun observeIssues(isAdmin: Boolean, uid: String): Flow<List<CloudIssueDoc>> = callbackFlow {
        val path = "issues"
        val query = if (isAdmin) db.collection(path) else db.collection(path).whereEqualTo("submittedByUid", uid)
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(CloudIssueDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.orEmpty().sortedByDescending { it.createdAt?.seconds ?: 0L }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveIssue(issue: IssueItem, lockedVendor: String): Result<IssueItem> {
        val path = "issues/${issue.id}"
        return try {
            val uid = requireUid()
            val syncedPhotos = uploadPendingPhotos(uid, "issue", issue.id, issue.photos)
            val updated = issue.copy(photos = syncedPhotos)
            val vendorName = if (lockedVendor.isNotBlank()) lockedVendor else issue.reportedBy.trim()
            val markerPayload = updated.marker?.let { mapOf("x" to it.x.toDouble(), "y" to it.y.toDouble()) }
            val historyPayload = updated.history.map { h ->
                mapOf("time" to h.time, "actor" to h.actor, "note" to h.note)
            }
            val ref = db.collection("issues").document(updated.id)
            val snap = ref.get().await()
            val common = mapOf<String, Any?>(
                "vendorName" to vendorName,
                "code" to updated.code.ifBlank { "ISS-001" },
                "projectId" to updated.projectId,
                "sheetId" to updated.sheetId,
                "date" to updated.date,
                "title" to updated.title.trim(),
                "area" to updated.area,
                "reportedBy" to updated.reportedBy,
                "category" to updated.category,
                "severity" to updated.severity,
                "status" to updated.status,
                "description" to updated.description,
                "solution" to updated.solution,
                "notes" to updated.notes,
                "marker" to markerPayload,
                "photos" to syncedPhotos.map { photoToMap(it) },
                "history" to historyPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                ref.update(common).await()
            } else {
                ref.set(common + mapOf("submittedByUid" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteIssue(id: String) {
        runCatching {
            requireUid()
            db.collection("issues").document(id).delete().await()
        }
    }

    suspend fun toDomainIssue(doc: CloudIssueDoc): IssueItem {
        val photos = doc.photos.mapNotNull { m ->
            val p = mapToPhoto(m)
            if (p.id.isBlank()) return@mapNotNull null
            val cached = if (CloudStorageHelper.isRemoteUrl(p.downloadUrl)) {
                storage.ensureLocalCache(p.downloadUrl, "photos", "iss_${doc.id}_${p.id}", "jpg") ?: ""
            } else ""
            p.copy(filePath = cached)
        }
        val marker = doc.marker?.let {
            val x = (it["x"] as? Number)?.toFloat()
            val y = (it["y"] as? Number)?.toFloat()
            if (x != null && y != null) TrunkingPoint(x, y) else null
        }
        val history = doc.history.map { m ->
            IssueHistoryEntry(
                time = (m["time"] as? String).orEmpty(),
                actor = (m["actor"] as? String).orEmpty(),
                note = (m["note"] as? String).orEmpty()
            )
        }
        return IssueItem(
            id = doc.id,
            code = doc.code,
            projectId = doc.projectId,
            sheetId = doc.sheetId,
            date = doc.date,
            title = doc.title,
            area = doc.area,
            reportedBy = doc.reportedBy,
            category = doc.category,
            severity = doc.severity,
            status = doc.status,
            description = doc.description,
            solution = doc.solution,
            notes = doc.notes,
            marker = marker,
            photos = photos,
            history = history,
            createdAt = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    suspend fun updateActivityPhotosInCloud(activityId: String, photos: List<PhotoEvidence>) {
        runCatching {
            val uid = requireUid()
            val uploaded = uploadPendingPhotos(uid, "activity", activityId, photos)
            db.collection("subkon_activities").document(activityId).update(
                mapOf(
                    "photos" to uploaded.map { photoToMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
