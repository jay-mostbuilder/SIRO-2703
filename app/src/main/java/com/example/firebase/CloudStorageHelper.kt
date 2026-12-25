package com.example.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.UUID

data class UploadedAsset(
    val storagePath: String,
    val downloadUrl: String
)

data class MediaStorageConfig(
    val provider: String = "firestore",
    val cloudName: String = "",
    val uploadPreset: String = "",
    val folder: String = "siro2703"
) {
    val isConfigured: Boolean
        get() = true
}

/**
 * Built-in zero-API-key media storage powered by Firestore chunked documents
 * (`media_assets/{assetId}` + `chunks/{index}`).
 *
 * - 100% FREE on Firebase Spark (no credit card, no Blaze upgrade, no Cloudinary API key!)
 * - Syncs photos & blueprints in real time between Android APK and Web PWA.
 * - Also continues to display any existing https:// image URLs transparently.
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

    fun observeMediaConfig(): Flow<MediaStorageConfig> = callbackFlow {
        trySend(MediaStorageConfig(provider = "firestore"))
        awaitClose { }
    }

    suspend fun saveMediaConfig(
        cloudName: String,
        uploadPreset: String,
        folder: String = "siro2703"
    ): Result<Unit> = Result.success(Unit)

    private fun safeSegment(raw: String, fallback: String = "item"): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").take(64)
        return cleaned.ifBlank { fallback }
    }

    private fun compressImageToJpeg(file: File, maxDim: Int, quality: Int): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) {
            return file.readBytes()
        }
        var sampleSize = 1
        while (maxOf(rawW / sampleSize, rawH / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: return file.readBytes()

        val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val finalBmp = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded

        val out = ByteArrayOutputStream()
        finalBmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (finalBmp !== decoded) finalBmp.recycle()
        decoded.recycle()
        return out.toByteArray()
    }

    private suspend fun uploadToFirestoreChunks(
        file: File,
        entityType: String,
        displayName: String,
        maxDim: Int,
        quality: Int
    ): Result<UploadedAsset> = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            return@withContext Result.failure(IllegalArgumentException("File lokal tidak ditemukan."))
        }
        val fs = db ?: return@withContext Result.failure(IllegalStateException("Firestore belum siap."))
        val uid = auth?.currentUser?.uid ?: return@withContext Result.failure(IllegalStateException("Sesi login berakhir."))

        return@withContext try {
            val isPdf = file.extension.equals("pdf", ignoreCase = true)
            val bytes = if (isPdf) file.readBytes() else compressImageToJpeg(file, maxDim, quality)
            val mimeType = if (isPdf) "application/pdf" else "image/jpeg"

            if (bytes.isEmpty() || bytes.size > 6_000_000) {
                return@withContext Result.failure(IllegalArgumentException("Ukuran file terlalu besar (maks 6 MB setelah kompresi)."))
            }

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val chunkSize = 320_000
            val chunks = b64.chunked(chunkSize)
            if (chunks.size > 25) {
                return@withContext Result.failure(IllegalArgumentException("File melebihi batas chunk penyimpanan gratis."))
            }

            val assetId = "ma_${entityType}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = fs.collection("media_assets").document(assetId)
            docRef.set(
                mapOf(
                    "ownerUid" to uid,
                    "entityType" to entityType,
                    "mimeType" to mimeType,
                    "fileName" to safeSegment(displayName, if (isPdf) "denah.pdf" else "image.jpg").take(140),
                    "chunkCount" to chunks.size,
                    "totalBytes" to bytes.size,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            chunks.forEachIndexed { idx, data ->
                docRef.collection("chunks").document(idx.toString()).set(
                    mapOf("index" to idx, "data" to data)
                ).await()
            }

            Result.success(
                UploadedAsset(
                    storagePath = "media_assets/$assetId",
                    downloadUrl = "$MEDIA_SCHEME$assetId"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firestore media upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun uploadBlueprintFile(
        projectId: String,
        sheetId: String,
        localPath: String,
        displayName: String
    ): Result<UploadedAsset> = uploadToFirestoreChunks(
        file = File(localPath),
        entityType = "blueprint",
        displayName = displayName,
        maxDim = 1800,
        quality = 78
    )

    suspend fun uploadPhotoFile(
        ownerUid: String,
        entityType: String,
        entityId: String,
        photoId: String,
        localPath: String
    ): Result<UploadedAsset> {
        val safeType = when (entityType) {
            "report", "issue", "activity" -> entityType
            else -> "report"
        }
        return uploadToFirestoreChunks(
            file = File(localPath),
            entityType = safeType,
            displayName = "${entityId}_${photoId}.jpg",
            maxDim = 1280,
            quality = 72
        )
    }

    /**
     * Resolves a remote media URL (`firestore://media/<id>` or `https://...`) into a local cache file.
     */
    suspend fun ensureLocalCache(downloadUrl: String, folder: String, key: String, ext: String = "jpg"): String? =
        withContext(Dispatchers.IO) {
            if (downloadUrl.isBlank()) return@withContext null
            val dir = File(appContext.filesDir, folder).apply { mkdirs() }
            val safeKey = safeSegment(key, "asset")
            val outFile = File(dir, "cloud_${safeKey}.$ext")
            if (outFile.exists() && outFile.length() > 0L) {
                return@withContext outFile.absolutePath
            }

            if (downloadUrl.startsWith(MEDIA_SCHEME)) {
                val assetId = downloadUrl.removePrefix(MEDIA_SCHEME).trim()
                val fs = db ?: return@withContext null
                return@withContext try {
                    val chunksSnap = fs.collection("media_assets").document(assetId)
                        .collection("chunks").get().await()
                    if (chunksSnap.isEmpty) return@withContext null
                    val joined = chunksSnap.documents
                        .sortedBy { it.getLong("index") ?: it.id.toLongOrNull() ?: 0L }
                        .joinToString("") { it.getString("data").orEmpty() }
                    val bytes = Base64.decode(joined, Base64.DEFAULT)
                    FileOutputStream(outFile).use { it.write(bytes) }
                    outFile.absolutePath
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Firestore media download failed for $assetId: ${e.message}")
                    runCatching { outFile.delete() }
                    null
                }
            }

            if (!downloadUrl.startsWith("https://")) return@withContext null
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
        const val MEDIA_SCHEME = "firestore://media/"
        private const val TAG = "SIRO2703Media"

        fun isRemoteUrl(url: String): Boolean =
            url.startsWith("https://") || url.startsWith(MEDIA_SCHEME)
    }
}
