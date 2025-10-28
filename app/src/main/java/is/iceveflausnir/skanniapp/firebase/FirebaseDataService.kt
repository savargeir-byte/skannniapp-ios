package `is`.iceveflausnir.skanniapp.firebase

import android.util.Log
import `is`.iceveflausnir.skanniapp.BuildConfig
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import `is`.iceveflausnir.skanniapp.model.CloudSyncStatus
import `is`.iceveflausnir.skanniapp.model.InvoiceRecord
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.*
import `is`.iceveflausnir.skanniapp.utils.ImageCompressor

/**
 * Firebase Cloud Data Service
 * 
 * Handles real-time sync between local Room database and Firebase Firestore.
 * Matches the exact Firestore structure you have set up:
 * 
 * users/{userId}/
 * ├── email, createdAt, lastSync
 * └── invoices/{invoiceId}/
 *     ├── amount, category, date, vendor
 *     ├── imagePath, ocrText
 *     └── timestamps/createdAt, updatedAt
 */
class FirebaseDataService(private val appContext: Context) {
    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()
    
    private val _lastSyncTime = MutableStateFlow<Date?>(null)
    val lastSyncTime: StateFlow<Date?> = _lastSyncTime.asStateFlow()
    
    companion object {
        private const val TAG = "FirebaseDataService"
        private const val USERS_COLLECTION = "users"
        private const val INVOICES_COLLECTION = "invoices"
        private const val TIMESTAMPS_FIELD = "timestamps"
    }

    /**
     * Backfill fix: some documents may have imagePath stored as gs:// while the dashboard expects
     * an HTTPS URL in imagePath. If imageUrl/originalImageUrl exists, copy it into imagePath.
     * Returns the number of documents updated.
     */
    suspend fun backfillImagePathCompatibility(): Result<Int> {
        return try {
            val invoicesCollection = getUserInvoicesCollection()
                ?: return Result.failure(Exception("User not authenticated"))

            val snap = invoicesCollection.get().await()
            var updates = 0
            for (doc in snap.documents) {
                val imagePath = doc.getString("imagePath") ?: ""
                val imageUrl = (doc.getString("imageUrl") ?: doc.getString("originalImageUrl") ?: "").trim()
                if ((imagePath.isBlank() || imagePath.startsWith("gs://")) && imageUrl.isNotBlank()) {
                    try {
                        invoicesCollection.document(doc.id)
                            .update(mapOf(
                                "imagePath" to imageUrl
                            ))
                            .await()
                        updates++
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to backfill imagePath for ${doc.id}", e)
                    }
                }
            }
            Log.i(TAG, "Backfill complete. Updated $updates documents with HTTPS imagePath")
            Result.success(updates)
        } catch (e: Exception) {
            Log.e(TAG, "Backfill failure", e)
            Result.failure(e)
        }
    }

    /**
     * Debug-only probe write to verify Firestore permissions and path
     * Creates a tiny document under users/{uid}/invoices/ with kind="probe".
     */
    suspend fun debugProbeWrite(): Result<Unit> {
        return try {
            val invoicesCollection = getUserInvoicesCollection()
                ?: return Result.failure(Exception("User not authenticated"))

            val now = com.google.firebase.Timestamp.now()
            val doc = mapOf(
                "kind" to "probe",
                "message" to "Firestore write OK",
                "createdAt" to now,
                "appVersion" to (try { BuildConfig.VERSION_NAME } catch (_: Exception) { "unknown" })
            )

            val id = "probe_" + now.seconds + "_" + now.nanoseconds
            invoicesCollection.document(id).set(doc).await()
            Log.i(TAG, "Debug probe written: $id")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Debug probe write failed", e)
            Result.failure(e)
        }
    }

    /**
     * Compatibility helper used by UI: sync local list and return downloaded items
     */
    suspend fun syncData(local: List<InvoiceRecord>): Result<SyncResult> {
        return try {
            val remote = performFullSync(local).getOrThrow()
            Result.success(
                SyncResult(
                    uploaded = 0, // not tracked per-item here
                    downloaded = remote.map { it.toInvoiceRecord() }
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Compatibility helper to create a backup (no-op placeholder)
     */
    suspend fun createBackup(): Result<Unit> {
        return try {
            // Future: export to Storage or Firestore
            updateLastSyncTime()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Sync status for UI feedback
     */
    sealed class SyncStatus {
        object Idle : SyncStatus()
        object Syncing : SyncStatus()
        object Success : SyncStatus()
        data class Error(val message: String) : SyncStatus()
    }
    
    /**
     * Get current authenticated user ID
     */
    private fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }
    
    /**
     * Get user document reference
     */
    private fun getUserDocRef() = getCurrentUserId()?.let { userId ->
        firestore.collection(USERS_COLLECTION).document(userId)
    }
    
    /**
     * Get user's invoices collection reference
     */
    private fun getUserInvoicesCollection() = getCurrentUserId()?.let { userId ->
        firestore.collection(USERS_COLLECTION)
            .document(userId)
            .collection(INVOICES_COLLECTION)
    }
    
    /**
     * Initialize user document if it doesn't exist
     */
    suspend fun initializeUserDocument(): Result<Unit> {
        return try {
            val userId = getCurrentUserId() 
                ?: return Result.failure(Exception("User not authenticated"))
            
            val userEmail = auth.currentUser?.email 
                ?: return Result.failure(Exception("User email not available"))
            
            val userDocRef = firestore.collection(USERS_COLLECTION).document(userId)
            val userDoc = userDocRef.get().await()
            
            if (!userDoc.exists()) {
                val userData = mapOf(
                    "email" to userEmail,
                    "createdAt" to com.google.firebase.Timestamp.now(),
                    "lastSync" to com.google.firebase.Timestamp.now()
                )
                
                userDocRef.set(userData).await()
                Log.i(TAG, "User document created for: $userEmail")
            } else {
                Log.d(TAG, "User document already exists")
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize user document", e)
            Result.failure(e)
        }
    }
    
    /**
     * Upload invoice to Firestore
     */
    suspend fun uploadInvoice(invoice: InvoiceRecord): Result<String> {
        return try {
            _syncStatus.value = SyncStatus.Syncing
            
            val invoicesCollection = getUserInvoicesCollection()
                ?: return Result.failure(Exception("User not authenticated"))
            
            // Upload image first if we have a local imagePath and no cloudImageUrl
            var finalImageUrl = invoice.cloudImageUrl
            if (finalImageUrl.isNullOrBlank() && !invoice.imagePath.isNullOrBlank()) {
                Log.i(TAG, "Uploading local image to Firebase Storage...")
                // uploadImage requires invoiceId, use existing or create temporary one
                val invoiceIdForUpload = invoice.id
                val uploadResult = uploadImage(invoice.imagePath, invoiceIdForUpload)
                if (uploadResult.isSuccess) {
                    finalImageUrl = uploadResult.getOrNull()
                    Log.i(TAG, "Image uploaded successfully: $finalImageUrl")
                } else {
                    Log.w(TAG, "Failed to upload image, continuing without it: ${uploadResult.exceptionOrNull()?.message}")
                }
            }
            
            // Convert InvoiceRecord to Firestore document format
            val invoiceData = mapOf(
                "amount" to invoice.amount,
                "category" to (invoice.categoryId ?: "Óflokkaður"),
                "date" to com.google.firebase.Timestamp(
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        .parse(invoice.date) ?: Date()
                ),
                "vendor" to invoice.vendor,
                // Image fields: write HTTPS URL in imagePath for dashboard compatibility
                // and also provide imageUrl/originalImageUrl
                "imagePath" to (finalImageUrl ?: ""),
                "imageUrl" to (finalImageUrl ?: ""),
                "originalImageUrl" to (finalImageUrl ?: ""),
                "ocrText" to (invoice.ocrText ?: ""),
                TIMESTAMPS_FIELD to mapOf(
                    "createdAt" to com.google.firebase.Timestamp.now(),
                    "updatedAt" to com.google.firebase.Timestamp.now()
                ),
                // Additional fields for sync tracking
                "localId" to invoice.id,
                "invoiceNumber" to invoice.invoiceNumber,
                "vat" to invoice.vat,
                "vat24" to invoice.vat24,
                "vat11" to invoice.vat11,
                "classificationConfidence" to invoice.classificationConfidence,
                "isManuallyClassified" to invoice.isManuallyClassified,
                
                // Validation tracking fields
                "validationStatus" to "auto",
                "needsReview" to (invoice.classificationConfidence < 0.65),  // Auto-flag if low confidence
                "validatedBy" to "",
                "validationNotes" to ""
            )
            
            // Add document to Firestore
            val docRef = invoicesCollection.add(invoiceData).await()
            val documentId = docRef.id
            
            Log.i(TAG, "Invoice uploaded successfully: $documentId")
            _syncStatus.value = SyncStatus.Success
            updateLastSyncTime()
            
            Result.success(documentId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to upload invoice", e)
            _syncStatus.value = SyncStatus.Error(e.message ?: "Upload failed")
            Result.failure(e)
        }
    }
    
    /**
     * Download all user's invoices from Firestore
     */
    suspend fun downloadAllInvoices(): Result<List<FirebaseInvoice>> {
        return try {
            _syncStatus.value = SyncStatus.Syncing
            
            val invoicesCollection = getUserInvoicesCollection()
                ?: return Result.failure(Exception("User not authenticated"))
            
            val snapshot = invoicesCollection
                .orderBy("${TIMESTAMPS_FIELD}.createdAt", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val invoices = snapshot.documents.mapNotNull { doc ->
                parseFirebaseInvoice(doc)
            }
            
            Log.i(TAG, "Downloaded ${invoices.size} invoices from Firestore")
            _syncStatus.value = SyncStatus.Success
            updateLastSyncTime()
            
            Result.success(invoices)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download invoices", e)
            _syncStatus.value = SyncStatus.Error(e.message ?: "Download failed")
            Result.failure(e)
        }
    }
    
    /**
     * Get real-time invoices stream
     */
    fun getInvoicesStream(): Flow<List<FirebaseInvoice>> = callbackFlow {
        val invoicesCollection = getUserInvoicesCollection()
        if (invoicesCollection == null) {
            Log.e(TAG, "User not authenticated for real-time stream")
            close(Exception("User not authenticated"))
            return@callbackFlow
        }
        
        val listener = invoicesCollection
            .orderBy("${TIMESTAMPS_FIELD}.createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Real-time listener error", error)
                    close(error)
                    return@addSnapshotListener
                }
                
                if (snapshot != null) {
                    val invoices = snapshot.documents.mapNotNull { doc ->
                        parseFirebaseInvoice(doc)
                    }
                    Log.d(TAG, "Real-time update: ${invoices.size} invoices")
                    trySend(invoices)
                }
            }
        
        awaitClose {
            Log.d(TAG, "Removing real-time listener")
            listener.remove()
        }
    }
    
    /**
     * Update existing invoice in Firestore
     */
    suspend fun updateInvoice(documentId: String, invoice: InvoiceRecord): Result<Unit> {
        return try {
            val invoicesCollection = getUserInvoicesCollection()
                ?: return Result.failure(Exception("User not authenticated"))
            
            val updateData = mapOf(
                "amount" to invoice.amount,
                "category" to (invoice.categoryId ?: "Óflokkaður"),
                "vendor" to invoice.vendor,
                "ocrText" to (invoice.ocrText ?: ""),
                "${TIMESTAMPS_FIELD}.updatedAt" to com.google.firebase.Timestamp.now(),
                "vat" to invoice.vat,
                "classificationConfidence" to invoice.classificationConfidence,
                "isManuallyClassified" to invoice.isManuallyClassified
            )
            
            invoicesCollection.document(documentId)
                .update(updateData)
                .await()
            
            Log.i(TAG, "Invoice updated successfully: $documentId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update invoice", e)
            Result.failure(e)
        }
    }
    
    /**
     * Delete invoice from Firestore
     */
    suspend fun deleteInvoice(documentId: String): Result<Unit> {
        return try {
            val invoicesCollection = getUserInvoicesCollection()
                ?: return Result.failure(Exception("User not authenticated"))
            
            invoicesCollection.document(documentId).delete().await()
            Log.i(TAG, "Invoice deleted successfully: $documentId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete invoice", e)
            Result.failure(e)
        }
    }
    
    /**
     * Upload image to Firebase Storage and return download URL
     */
    suspend fun uploadImage(localImagePath: String, invoiceId: Long): Result<String> {
        return try {
            val userId = getCurrentUserId()
                ?: return Result.failure(Exception("User not authenticated"))

            // Upload under top-level 'receipts' for compatibility with management web
            val storageRef = storage.reference
                .child("receipts")
                .child("receipt_${invoiceId}_${System.currentTimeMillis()}.jpg")

            // Support both file:// and content:// URIs captured by CameraX / system pickers
            val srcUri = try { Uri.parse(localImagePath) } catch (e: Exception) { null }

            val effectiveUri: Uri? = when {
                srcUri == null -> null
                srcUri.scheme.equals("content", ignoreCase = true) -> srcUri
                srcUri.scheme.equals("file", ignoreCase = true) -> srcUri
                localImagePath.startsWith("/") -> Uri.fromFile(File(localImagePath))
                else -> srcUri // attempt as-is
            }

            if (effectiveUri == null) {
                return Result.failure(Exception("Invalid image URI: $localImagePath"))
            }

            // Compress image before upload (smaller storage + faster download)
            val compressed = ImageCompressor.compressFromUri(appContext, effectiveUri, maxDim = 1600, quality = 80)
            val uploadTask = storageRef.putBytes(compressed).await()
            val downloadUrl = uploadTask.storage.downloadUrl.await()

            Log.i(TAG, "Image uploaded successfully: ${downloadUrl}")
            Result.success(downloadUrl.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to upload image", e)
            Result.failure(e)
        }
    }
    
    /**
     * Perform full sync: upload local changes and download remote changes
     */
    suspend fun performFullSync(localInvoices: List<InvoiceRecord>): Result<List<FirebaseInvoice>> {
        return try {
            _syncStatus.value = SyncStatus.Syncing
            
            // Initialize user document if needed
            initializeUserDocument()
            
            // Upload invoices that need syncing
            val unsyncedInvoices = localInvoices.filter { 
                it.cloudSyncStatus == CloudSyncStatus.NOT_SYNCED ||
                it.cloudSyncStatus == CloudSyncStatus.SYNC_FAILED
            }
            
            Log.i(TAG, "Starting full sync - ${unsyncedInvoices.size} local invoices to upload")
            
            for (invoice in unsyncedInvoices) {
                uploadInvoice(invoice)
            }
            
            // Download all remote invoices
            val remoteInvoices = downloadAllInvoices().getOrThrow()
            
            Log.i(TAG, "Full sync completed - ${remoteInvoices.size} remote invoices downloaded")
            _syncStatus.value = SyncStatus.Success
            updateLastSyncTime()
            
            Result.success(remoteInvoices)
        } catch (e: Exception) {
            Log.e(TAG, "Full sync failed", e)
            _syncStatus.value = SyncStatus.Error(e.message ?: "Sync failed")
            Result.failure(e)
        }
    }
    
    /**
     * Parse Firestore document to FirebaseInvoice
     */
    private fun parseFirebaseInvoice(doc: DocumentSnapshot): FirebaseInvoice? {
        return try {
            val timestampsRaw = doc.get(TIMESTAMPS_FIELD) as? Map<*, *>
            val createdAtTs = timestampsRaw?.get("createdAt") as? com.google.firebase.Timestamp
            val updatedAtTs = timestampsRaw?.get("updatedAt") as? com.google.firebase.Timestamp
            
            FirebaseInvoice(
                documentId = doc.id,
                amount = doc.getDouble("amount") ?: 0.0,
                category = doc.getString("category") ?: "Óflokkaður",
                date = doc.getTimestamp("date") ?: com.google.firebase.Timestamp.now(),
                vendor = doc.getString("vendor") ?: "",
                imagePath = doc.getString("imagePath") ?: "",
                ocrText = doc.getString("ocrText") ?: "",
                createdAt = createdAtTs ?: com.google.firebase.Timestamp.now(),
                updatedAt = updatedAtTs ?: com.google.firebase.Timestamp.now(),
                localId = doc.getLong("localId"),
                invoiceNumber = doc.getString("invoiceNumber"),
                vat = doc.getDouble("vat") ?: 0.0,
                vat24 = doc.getDouble("vat24") ?: 0.0,
                vat11 = doc.getDouble("vat11") ?: 0.0,
                classificationConfidence = doc.getDouble("classificationConfidence") ?: 0.0,
                isManuallyClassified = doc.getBoolean("isManuallyClassified") ?: false
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse Firebase invoice: ${doc.id}", e)
            null
        }
    }
    
    /**
     * Update last sync time
     */
    private suspend fun updateLastSyncTime() {
        try {
            val userDocRef = getUserDocRef()
            if (userDocRef != null) {
                val now = com.google.firebase.Timestamp.now()
                userDocRef.update("lastSync", now).await()
                _lastSyncTime.value = now.toDate()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update last sync time", e)
        }
    }
}

/**
 * Data class representing an invoice from Firestore
 */
data class FirebaseInvoice(
    val documentId: String,
    val amount: Double,
    val category: String,
    val date: com.google.firebase.Timestamp,
    val vendor: String,
    val imagePath: String,
    val ocrText: String,
    val createdAt: com.google.firebase.Timestamp,
    val updatedAt: com.google.firebase.Timestamp,
    val localId: Long? = null,
    val invoiceNumber: String? = null,
    val vat: Double = 0.0,
    val vat24: Double = 0.0,
    val vat11: Double = 0.0,
    val classificationConfidence: Double = 0.0,
    val isManuallyClassified: Boolean = false
) {
    /**
     * Convert to InvoiceRecord for local database
     */
    fun toInvoiceRecord(): InvoiceRecord {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dateString = dateFormat.format(date.toDate())
        val monthKey = dateString.substring(0, 7) // yyyy-MM
        
        return InvoiceRecord(
            id = localId ?: 0L, // Will be assigned by Room
            date = dateString,
            monthKey = monthKey,
            vendor = vendor,
            amount = amount,
            vat = vat,
            vat24 = vat24,
            vat11 = vat11,
            imagePath = imagePath,
            invoiceNumber = invoiceNumber,
            categoryId = category,
            ocrText = ocrText,
            isManuallyClassified = isManuallyClassified,
            classificationConfidence = classificationConfidence,
            cloudImageUrl = imagePath,
            cloudSyncStatus = CloudSyncStatus.SYNCED
        )
    }
}

/** Simple sync result for UI consumption */
data class SyncResult(
    val uploaded: Int,
    val downloaded: List<InvoiceRecord>
)
