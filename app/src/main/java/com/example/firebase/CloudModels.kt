package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAP_ADMIN_EMAIL = "rajabmulyadi94@gmail.com"

const val CLOUD_ROLE_ADMIN = "admin"
const val CLOUD_ROLE_VENDOR = "vendor"

val MATERIAL_UNITS = listOf(
    "pcs", "btg", "m", "roll", "box", "set", "kg", "sak", "unit", "lot"
)

/**
 * Must match emailToKey(email) in firestore.rules identically.
 */
fun encodeEmailKey(email: String): String {
    return email.trim().lowercase()
        .replace("@", "_at_")
        .replace(".", "_dot_")
        .replace("+", "_plus_")
        .replace("-", "_dash_")
}

@Keep
@IgnoreExtraProperties
data class AuthorizedUserDoc(
    @DocumentId val id: String = "",
    val email: String = "",
    val vendorName: String = "",
    val role: String = CLOUD_ROLE_VENDOR,
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VendorDailyReportDoc(
    @DocumentId val id: String = "",
    val submittedByUid: String = "",
    val submittedByEmail: String = "",
    val vendorName: String = "",
    val projectName: String = "",
    val area: String = "",
    val date: String = "",
    val foremanCount: Long = 0L,
    val workerCount: Long = 0L,
    val hoursNormal: Double = 8.0,
    val hoursOvertime: Double = 0.0,
    val activity: String = "",
    val blocker: String = "",
    val issueLocation: String = "",
    val issueDesc: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAttendanceDoc(
    @DocumentId val id: String = "",
    val submittedByUid: String = "",
    val vendorName: String = "",
    val projectName: String = "",
    val date: String = "",
    val workerName: String = "",
    val role: String = "Installer",
    val shift: String = "Day Shift",
    val status: String = "Hadir",
    val checkInTime: String = "",
    val checkOutTime: String = "",
    val zone: String = "",
    val apdChecked: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudActivityDoc(
    @DocumentId val id: String = "",
    val submittedByUid: String = "",
    val vendorName: String = "",
    val projectName: String = "",
    val date: String = "",
    val shift: String = "Day Shift",
    val zone: String = "",
    val category: String = "",
    val activityTitle: String = "",
    val description: String = "",
    val manpowerCount: Long = 1L,
    val progressPercent: Long = 0L,
    val targetOutput: String = "",
    val actualOutput: String = "",
    val status: String = "In Progress",
    val permitNumber: String = "",
    val blockers: String = "",
    val reportedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MaterialLogDoc(
    @DocumentId val id: String = "",
    val submittedByUid: String = "",
    val vendorName: String = "",
    val projectName: String = "",
    val zone: String = "",
    val date: String = "",
    val materialName: String = "",
    val quantity: Double = 1.0,
    val unit: String = "pcs",
    val takenBy: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CloudAuthState {
    data object Loading : CloudAuthState
    data object SignedOut : CloudAuthState
    data class Unauthorized(
        val email: String,
        val displayName: String,
        val reason: String
    ) : CloudAuthState

    data class Authorized(
        val uid: String,
        val email: String,
        val displayName: String,
        val role: String,
        val vendorName: String,
        val isBootstrapAdmin: Boolean
    ) : CloudAuthState {
        val isAdmin: Boolean get() = role == CLOUD_ROLE_ADMIN || isBootstrapAdmin
        val isVendor: Boolean get() = !isAdmin
    }
}
