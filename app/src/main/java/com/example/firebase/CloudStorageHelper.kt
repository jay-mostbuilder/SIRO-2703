package com.example.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class UploadedAsset(
    val storagePath: String,
    val downloadUrl: String
)

data class MediaStorageConfig(
    val provider: String = "cloudinary",
    val cloudName: String = "",
    val uploadPreset: String = "",
    val folder: String = "siro2703"
) {
    val isConfigured: Boolean
        get() = cloudName.isNotBlank() && uploadPreset.isNotBlank()
}

/**
 * Uploads photos & blueprint images/PDFs to free Cloudinary unsigned storage
 * (no credit card / no Firebase Blaze plan required).
 * Public cloudName + unsigned uploadPreset are stored in Firestore at app_config/media
 * and managed by Admin in real time across Android APK & Web PWA.
 */
class CloudStorageHelper(context: Context) {

    private val appContext = context.applicationContext

    init {
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
        }
    }

    private val db: FirebaseFirestore? = runCatching {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }.getOrNull()

    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()

    @Volatile
    private var cachedConfig: MediaStorageConfig? = null

    fun observeMediaConfig(): Flow<MediaStorageConfig> = callbackFlow {
        val fs = db
        if (fs == null) {
            trySend(MediaStorageConfig())
            awaitClose { }
            return@callbackFlow
        }
        val reg = fs.collection("app_config").document("media")
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null || !snap.exists()) {
                    trySend(cachedConfig ?: MediaStorageConfig())
                    return@addSnapshotListener
                }
                val cfg = MediaStorageConfig(
                    provider = snap.getString("provider") ?: "cloudinary",
                    cloudName = snap.getString("cloudName").orEmpty().trim(),
                    uploadPreset = snap.getString("uploadPreset").orEmpty().trim(),
                    folder = snap.getString("folder").orEmpty().trim().ifBlank { "siro2703" }
                )
                cachedConfig = cfg
                trySend(cfg)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveMediaConfig(cloudName: String, uploadPreset: String, folder: String = "siro2703"): Result<Unit> {
        val fs = db ?: return Result.failure(IllegalStateException("Firestore belum siap."))
        val uid = auth?.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val cleanCloud = cloudName.trim()
        val cleanPreset = uploadPreset.trim()
        val cleanFolder = folder.trim().ifBlank { "siro2703" }.take(80)
        if (!Regex("^[a-zA-Z0-9_\\-]{2,80}$").matches(cleanCloud)) {
            return Result.failure(IllegalArgumentException("Cloud Name hanya boleh huruf, angka, - atau _."))
        }
        if (!Regex("^[a-zA-Z0-9_\\-]{2,80}$").matches(cleanPreset)) {
            return Result.failure(IllegalArgumentException("Upload Preset hanya boleh huruf, angka, - atau _."))
        }
        return try {
            fs.collection("app_config").document("media").set(
                mapOf(
                    "provider" to "cloudinary",
                    "cloudName" to cleanCloud,
                    "uploadPreset" to cleanPreset,
                    "folder" to cleanFolder,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            cachedConfig = MediaStorageConfig("cloudinary", cleanCloud, cleanPreset, cleanFolder)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun requireConfig(): MediaStorageConfig {
        cachedConfig?.takeIf { it.isConfigured }?.let { return it }
        val fs = db ?: throw IllegalStateException("Firestore belum siap.")
        val snap = fs.collection("app_config").document("media").get().await()
        if (snap.exists()) {
            val cfg = MediaStorageConfig(
                provider = snap.getString("provider") ?: "cloudinary",
                cloudName = snap.getString("cloudName").orEmpty().trim(),
                uploadPreset = snap.getString("uploadPreset").orEmpty().trim(),
                folder = snap.getString("folder").orEmpty().trim().ifBlank { "siro2703" }
            )
            cachedConfig = cfg
            if (cfg.isConfigured) return cfg
        }
        throw IllegalStateException("Cloudinary belum diatur. Admin dapat mengisi Cloud Name & Upload Preset di menu Admin.")
    }

    private fun safeSegment(raw: String, fallback: String = "item"): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").take(80)
        return cleaned.ifBlank { fallback }
    }

    private suspend fun uploadToCloudinary(
        file: File,
        subFolder: String,
        publicId: String,
        isPdf: Boolean
    ): Result<UploadedAsset> = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            return@withContext Result.failure(IllegalArgumentException("File lokal tidak ditemukan."))
        }
        val maxBytes = if (isPdf) 15L * 1024L * 1024L else 10L * 1024L * 1024L
        if (file.length() > maxBytes) {
            return@withContext Result.failure(IllegalArgumentException("Ukuran file melebihi batas upload."))
        }
        return@withContext try {
            val cfg = requireConfig()
            val resourceType = if (isPdf) "raw" else "image"
            val endpoint = URL("https://api.cloudinary.com/v1_1/${cfg.cloudName}/$resourceType/upload")
            val boundary = "----SIRO2703Boundary${UUID.randomUUID().toString().replace("-", "")}"
            val fullFolder = "${cfg.folder.trim('/')}/$subFolder"

            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            fun writeField(out: BufferedOutputStream, name: String, value: String) {
                out.write("--$boundary\r\n".toByteArray())
                out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray())
                out.write("$value\r\n".toByteArray())
            }

            val mime = when (file.extension.lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "pdf" -> "application/pdf"
                else -> "image/png"
            }

            BufferedOutputStream(conn.outputStream).use { out ->
                writeField(out, "upload_preset", cfg.uploadPreset)
                writeField(out, "folder", fullFolder)
                writeField(out, "public_id", publicId)

                out.write("--$boundary\r\n".toByteArray())
                out.write("Content-Disposition: form-data; name=\"file\"; filename=\"${safeSegment(file.name, "upload.jpg")}\"\r\n".toByteArray())
                out.write("Content-Type: $mime\r\n\r\n".toByteArray())
                FileInputStream(file).use { input -> input.copyTo(out) }
                out.write("\r\n--$boundary--\r\n".toByteArray())
                out.flush()
            }

            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                return@withContext Result.failure(
                    IllegalStateException(msg?.ifBlank { null } ?: "Upload Cloudinary gagal (HTTP $code).")
                )
            }

            val json = JSONObject(body)
            val secureUrl = json.optString("secure_url")
            val storedPublicId = json.optString("public_id", "$fullFolder/$publicId")
            if (!secureUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalStateException("URL Cloudinary tidak valid."))
            }
            Result.success(UploadedAsset(storagePath = storedPublicId, downloadUrl = secureUrl))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloudinary upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun uploadBlueprintFile(
        projectId: String,
        sheetId: String,
        localPath: String,
        displayName: String
    ): Result<UploadedAsset> {
        val file = File(localPath)
        val isPdf = file.extension.equals("pdf", ignoreCase = true)
        val safeProj = safeSegment(projectId, "proj")
        val safeSheet = safeSegment(sheetId, "sheet")
        val safeName = safeSegment(displayName.substringBeforeLast('.'), "blueprint")
        return uploadToCloudinary(
            file = file,
            subFolder = "blueprints/$safeProj",
            publicId = "${safeSheet}_${safeName}_${System.currentTimeMillis()}",
            isPdf = isPdf
        )
    }

    suspend fun uploadPhotoFile(
        ownerUid: String,
        entityType: String,
        entityId: String,
        photoId: String,
        localPath: String
    ): Result<UploadedAsset> {
        val file = File(localPath)
        val safeUid = safeSegment(ownerUid, "user")
        val safeType = safeSegment(entityType, "photo")
        val safeEntity = safeSegment(entityId, "item")
        val safePhoto = safeSegment(photoId, "img")
        return uploadToCloudinary(
            file = file,
            subFolder = "photos/$safeUid/$safeType",
            publicId = "${safeEntity}_${safePhoto}",
            isPdf = false
        )
    }

    /**
     * Downloads a remote Cloudinary HTTPS URL into the local cache folder if not already cached.
     */
    suspend fun ensureLocalCache(downloadUrl: String, folder: String, key: String, ext: String = "png"): String? =
        withContext(Dispatchers.IO) {
            if (!downloadUrl.startsWith("https://")) return@withContext null
            val dir = File(appContext.filesDir, folder).apply { mkdirs() }
            val safeKey = safeSegment(key, "asset")
            val outFile = File(dir, "cloud_${safeKey}.$ext")
            if (outFile.exists() && outFile.length() > 0L) {
                return@withContext outFile.absolutePath
            }
            return@withContext try {
                URL(downloadUrl).openStream().use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
                outFile.absolutePath
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Download cache skipped for $downloadUrl: ${e.message}")
                runCatching { outFile.delete() }
                null
            }
        }

    companion object {
        private const val TAG = "SIRO2703Cloudinary"
    }
}
