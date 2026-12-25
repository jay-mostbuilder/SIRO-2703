package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudRepository(context: Context) {

    private val appContext = context.applicationContext

    init {
        runCatching {
            if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(appContext)
            }
        }
    }

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private fun requireUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sesi login berakhir. Silakan login kembali.")
    }

    private fun requireEmailLower(): String {
        return auth.currentUser?.email?.trim()?.lowercase()
            ?: throw IllegalStateException("Email akun Google tidak ditemukan.")
    }

    private fun isBenignAuthCancel(e: Exception): Boolean {
        return e is FirebaseFirestoreException &&
            (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED) &&
            auth.currentUser == null
    }

    private fun <T> unwrapResult(e: Throwable, op: OperationType, path: String): Result<T> {
        if (e is CancellationException) throw e
        handleFirestoreError(e, op, path)
        return Result.failure(e)
    }

    // =========================================================================
    // AUTHORIZED USERS (RBAC)
    // =========================================================================
    fun observeOwnAuthorizedRecord(email: String): Flow<AuthorizedUserDoc?> = callbackFlow {
        val key = encodeEmailKey(email)
        val path = "authorized_users/$key"
        val reg: ListenerRegistration = db.collection("authorized_users")
            .document(key)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (isBenignAuthCancel(error)) {
                        trySend(null)
                    } else {
                        handleFirestoreError(error, OperationType.GET, path)
                        trySend(null)
                    }
                    return@addSnapshotListener
                }
                val doc = snap?.takeIf { it.exists() }
                    ?.toObject(
                        AuthorizedUserDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                trySend(doc)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllAuthorizedUsers(): Flow<List<AuthorizedUserDoc>> = callbackFlow {
        val path = "authorized_users"
        val reg = db.collection(path)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (isBenignAuthCancel(error)) {
                        trySend(emptyList())
                    } else {
                        handleFirestoreError(error, OperationType.LIST, path)
                        trySend(emptyList())
                    }
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { d ->
                    d.toObject(
                        AuthorizedUserDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty().sortedWith(compareBy({ it.role }, { it.vendorName.lowercase() }, { it.email }))
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsertAuthorizedUser(
        email: String,
        vendorName: String,
        role: String,
        active: Boolean,
        isExisting: Boolean
    ): Result<Unit> {
        val lower = email.trim().lowercase()
        val key = encodeEmailKey(lower)
        val path = "authorized_users/$key"
        return try {
            val uid = requireUid()
            val ref = db.collection("authorized_users").document(key)
            if (isExisting) {
                val data = mapOf<String, Any>(
                    "vendorName" to vendorName.trim(),
                    "role" to role,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(data).await()
            } else {
                val data = mapOf<String, Any>(
                    "email" to lower,
                    "vendorName" to vendorName.trim(),
                    "role" to role,
                    "active" to active,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(data, SetOptions.merge()).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
        }
    }

    suspend fun toggleAuthorizedUserActive(docId: String, nextActive: Boolean): Result<Unit> {
        val path = "authorized_users/$docId"
        return try {
            requireUid()
            db.collection("authorized_users").document(docId)
                .update(
                    mapOf(
                        "active" to nextActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, OperationType.UPDATE, path)
        }
    }

    suspend fun deleteAuthorizedUser(docId: String): Result<Unit> {
        val path = "authorized_users/$docId"
        return try {
            requireUid()
            db.collection("authorized_users").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, OperationType.DELETE, path)
        }
    }

    // =========================================================================
    // VENDOR DAILY REPORTS
    // =========================================================================
    fun observeVendorDailyReports(isAdmin: Boolean, uid: String): Flow<List<VendorDailyReportDoc>> = callbackFlow {
        val path = "vendor_daily_reports"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("submittedByUid", uid)
        }
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                if (!isBenignAuthCancel(error)) handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(
                    VendorDailyReportDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedWith(compareByDescending<VendorDailyReportDoc> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveVendorDailyReport(doc: VendorDailyReportDoc, isExisting: Boolean): Result<Unit> {
        val id = doc.id.ifBlank { "vrep-${UUID.randomUUID().toString().take(12)}" }
        val path = "vendor_daily_reports/$id"
        return try {
            val uid = requireUid()
            val email = requireEmailLower()
            val ref = db.collection("vendor_daily_reports").document(id)
            if (isExisting) {
                val updateMap = mapOf<String, Any>(
                    "vendorName" to doc.vendorName.trim(),
                    "projectName" to doc.projectName.trim(),
                    "area" to doc.area.trim(),
                    "date" to doc.date,
                    "foremanCount" to doc.foremanCount.coerceAtLeast(0L),
                    "workerCount" to doc.workerCount.coerceAtLeast(0L),
                    "hoursNormal" to doc.hoursNormal.coerceIn(0.0, 24.0),
                    "hoursOvertime" to doc.hoursOvertime.coerceIn(0.0, 24.0),
                    "activity" to doc.activity.trim(),
                    "blocker" to doc.blocker.trim(),
                    "issueLocation" to doc.issueLocation.trim(),
                    "issueDesc" to doc.issueDesc.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateMap).await()
            } else {
                val createMap = mapOf<String, Any>(
                    "submittedByUid" to uid,
                    "submittedByEmail" to email,
                    "vendorName" to doc.vendorName.trim(),
                    "projectName" to doc.projectName.trim(),
                    "area" to doc.area.trim(),
                    "date" to doc.date,
                    "foremanCount" to doc.foremanCount.coerceAtLeast(0L),
                    "workerCount" to doc.workerCount.coerceAtLeast(0L),
                    "hoursNormal" to doc.hoursNormal.coerceIn(0.0, 24.0),
                    "hoursOvertime" to doc.hoursOvertime.coerceIn(0.0, 24.0),
                    "activity" to doc.activity.trim(),
                    "blocker" to doc.blocker.trim(),
                    "issueLocation" to doc.issueLocation.trim(),
                    "issueDesc" to doc.issueDesc.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
        }
    }

    suspend fun deleteVendorDailyReport(id: String): Result<Unit> {
        val path = "vendor_daily_reports/$id"
        return try {
            requireUid()
            db.collection("vendor_daily_reports").document(id).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, OperationType.DELETE, path)
        }
    }

    // =========================================================================
    // SUBKON ATTENDANCE
    // =========================================================================
    fun observeAttendances(isAdmin: Boolean, uid: String): Flow<List<CloudAttendanceDoc>> = callbackFlow {
        val path = "subkon_attendance"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("submittedByUid", uid)
        }
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                if (!isBenignAuthCancel(error)) handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(
                    CloudAttendanceDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedWith(compareByDescending<CloudAttendanceDoc> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveAttendance(doc: CloudAttendanceDoc, isExisting: Boolean): Result<Unit> {
        val id = doc.id.ifBlank { "att-${UUID.randomUUID().toString().take(12)}" }
        val path = "subkon_attendance/$id"
        return try {
            val uid = requireUid()
            val ref = db.collection("subkon_attendance").document(id)
            if (isExisting) {
                ref.update(
                    mapOf(
                        "vendorName" to doc.vendorName.trim(),
                        "projectName" to doc.projectName.trim(),
                        "date" to doc.date,
                        "workerName" to doc.workerName.trim(),
                        "role" to doc.role.trim(),
                        "shift" to doc.shift.trim(),
                        "status" to doc.status,
                        "checkInTime" to doc.checkInTime.trim(),
                        "checkOutTime" to doc.checkOutTime.trim(),
                        "zone" to doc.zone.trim(),
                        "apdChecked" to doc.apdChecked,
                        "notes" to doc.notes.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "submittedByUid" to uid,
                        "vendorName" to doc.vendorName.trim(),
                        "projectName" to doc.projectName.trim(),
                        "date" to doc.date,
                        "workerName" to doc.workerName.trim(),
                        "role" to doc.role.trim(),
                        "shift" to doc.shift.trim(),
                        "status" to doc.status,
                        "checkInTime" to doc.checkInTime.trim(),
                        "checkOutTime" to doc.checkOutTime.trim(),
                        "zone" to doc.zone.trim(),
                        "apdChecked" to doc.apdChecked,
                        "notes" to doc.notes.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
        }
    }

    suspend fun deleteAttendance(id: String): Result<Unit> {
        val path = "subkon_attendance/$id"
        return try {
            requireUid()
            db.collection("subkon_attendance").document(id).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, OperationType.DELETE, path)
        }
    }

    // =========================================================================
    // SUBKON ACTIVITIES
    // =========================================================================
    fun observeActivities(isAdmin: Boolean, uid: String): Flow<List<CloudActivityDoc>> = callbackFlow {
        val path = "subkon_activities"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("submittedByUid", uid)
        }
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                if (!isBenignAuthCancel(error)) handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(
                    CloudActivityDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedWith(compareByDescending<CloudActivityDoc> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveActivity(doc: CloudActivityDoc, isExisting: Boolean): Result<Unit> {
        val id = doc.id.ifBlank { "act-${UUID.randomUUID().toString().take(12)}" }
        val path = "subkon_activities/$id"
        return try {
            val uid = requireUid()
            val ref = db.collection("subkon_activities").document(id)
            if (isExisting) {
                ref.update(
                    mapOf(
                        "vendorName" to doc.vendorName.trim(),
                        "projectName" to doc.projectName.trim(),
                        "date" to doc.date,
                        "shift" to doc.shift.trim(),
                        "zone" to doc.zone.trim(),
                        "category" to doc.category.trim(),
                        "activityTitle" to doc.activityTitle.trim(),
                        "description" to doc.description.trim(),
                        "manpowerCount" to doc.manpowerCount.coerceAtLeast(0L),
                        "progressPercent" to doc.progressPercent.coerceIn(0L, 100L),
                        "targetOutput" to doc.targetOutput.trim(),
                        "actualOutput" to doc.actualOutput.trim(),
                        "status" to doc.status,
                        "permitNumber" to doc.permitNumber.trim(),
                        "blockers" to doc.blockers.trim(),
                        "reportedBy" to doc.reportedBy.trim().ifBlank { doc.vendorName.trim() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "submittedByUid" to uid,
                        "vendorName" to doc.vendorName.trim(),
                        "projectName" to doc.projectName.trim(),
                        "date" to doc.date,
                        "shift" to doc.shift.trim(),
                        "zone" to doc.zone.trim(),
                        "category" to doc.category.trim(),
                        "activityTitle" to doc.activityTitle.trim(),
                        "description" to doc.description.trim(),
                        "manpowerCount" to doc.manpowerCount.coerceAtLeast(0L),
                        "progressPercent" to doc.progressPercent.coerceIn(0L, 100L),
                        "targetOutput" to doc.targetOutput.trim(),
                        "actualOutput" to doc.actualOutput.trim(),
                        "status" to doc.status,
                        "permitNumber" to doc.permitNumber.trim(),
                        "blockers" to doc.blockers.trim(),
                        "reportedBy" to doc.reportedBy.trim().ifBlank { doc.vendorName.trim() },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
        }
    }

    suspend fun deleteActivity(id: String): Result<Unit> {
        val path = "subkon_activities/$id"
        return try {
            requireUid()
            db.collection("subkon_activities").document(id).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, OperationType.DELETE, path)
        }
    }

    // =========================================================================
    // MATERIAL LOGS (Warehouse Withdrawal)
    // =========================================================================
    fun observeMaterialLogs(isAdmin: Boolean, uid: String): Flow<List<MaterialLogDoc>> = callbackFlow {
        val path = "material_logs"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("submittedByUid", uid)
        }
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                if (!isBenignAuthCancel(error)) handleFirestoreError(error, OperationType.LIST, path)
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull {
                it.toObject(
                    MaterialLogDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.orEmpty().sortedWith(compareByDescending<MaterialLogDoc> { it.date }.thenByDescending { it.createdAt?.seconds ?: 0L })
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun saveMaterialLog(doc: MaterialLogDoc, isExisting: Boolean): Result<Unit> {
        val id = doc.id.ifBlank { "mat-${UUID.randomUUID().toString().take(12)}" }
        val path = "material_logs/$id"
        return try {
            val uid = requireUid()
            val ref = db.collection("material_logs").document(id)
            if (isExisting) {
                ref.update(
                    mapOf(
                        "vendorName" to doc.vendorName.trim(),
                        "projectName" to doc.projectName.trim(),
                        "zone" to doc.zone.trim(),
                        "date" to doc.date,
                        "materialName" to doc.materialName.trim(),
                        "quantity" to doc.quantity.coerceAtLeast(0.01),
                        "unit" to doc.unit.trim().ifBlank { "pcs" },
                        "takenBy" to doc.takenBy.trim(),
                        "notes" to doc.notes.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "submittedByUid" to uid,
                        "vendorName" to doc.vendorName.trim(),
                        "projectName" to doc.projectName.trim(),
                        "zone" to doc.zone.trim(),
                        "date" to doc.date,
                        "materialName" to doc.materialName.trim(),
                        "quantity" to doc.quantity.coerceAtLeast(0.01),
                        "unit" to doc.unit.trim().ifBlank { "pcs" },
                        "takenBy" to doc.takenBy.trim(),
                        "notes" to doc.notes.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
        }
    }

    suspend fun deleteMaterialLog(id: String): Result<Unit> {
        val path = "material_logs/$id"
        return try {
            requireUid()
            db.collection("material_logs").document(id).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            unwrapResult(e, OperationType.DELETE, path)
        }
    }
}
