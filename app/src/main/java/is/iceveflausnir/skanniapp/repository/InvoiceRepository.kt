package `is`.iceveflausnir.skanniapp.repository

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import `is`.iceveflausnir.skanniapp.database.AppDatabase
import `is`.iceveflausnir.skanniapp.database.dao.InvoiceDao
import `is`.iceveflausnir.skanniapp.database.dao.SyncQueueDao
import `is`.iceveflausnir.skanniapp.database.entities.LocalInvoice
import `is`.iceveflausnir.skanniapp.database.entities.SyncOperation
import `is`.iceveflausnir.skanniapp.database.entities.SyncQueue
import `is`.iceveflausnir.skanniapp.utils.NetworkMonitor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.util.*

/**
 * Repository that implements offline-first pattern for invoices.
 * - Save locally first (Room Database)
 * - Queue for sync if online
 * - Background sync via WorkManager
 * - Merge local and remote data
 */
class InvoiceRepository(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.getDatabase(appContext)
    val invoiceDao: InvoiceDao = database.invoiceDao()
    private val syncQueueDao: SyncQueueDao = database.syncQueueDao()
    private val networkMonitor = NetworkMonitor(context)
    
    companion object {
        private const val TAG = "InvoiceRepository"
        private const val COLLECTION_USERS = "users"
        private const val SUBCOLLECTION_INVOICES = "invoices"
        private const val STORAGE_PATH = "users"  // users/{userId}/invoices/{invoiceId}/
    }
    
    /**
     * Save invoice offline-first.
     * 1. Save to Room Database immediately
     * 2. If online, attempt sync
     * 3. If offline, queue for later sync
     */
    suspend fun saveInvoice(invoice: LocalInvoice): Result<String> {
        return try {
            Log.d(TAG, "Saving invoice offline-first: ${invoice.id}")
            
            // 1. Save locally first
            invoiceDao.insert(invoice)
            Log.d(TAG, "Invoice saved to local database: ${invoice.id}")
            
            // 2. Check network and sync or queue
            if (networkMonitor.isCurrentlyOnline()) {
                Log.d(TAG, "Online - attempting immediate sync")
                syncInvoiceToFirebase(invoice)
            } else {
                Log.d(TAG, "Offline - queuing for later sync")
                queueForSync(invoice.id, SyncOperation.CREATE)
            }
            
            Result.success(invoice.id)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save invoice", e)
            Result.failure(e)
        }
    }
    
    /**
     * Update existing invoice.
     */
    suspend fun updateInvoice(invoice: LocalInvoice): Result<Unit> {
        return try {
            Log.d(TAG, "Updating invoice: ${invoice.id}")
            
            val updated = invoice.copy(
                updatedAt = Date(),
                synced = false
            )
            
            invoiceDao.update(updated)
            
            if (networkMonitor.isCurrentlyOnline()) {
                syncInvoiceToFirebase(updated)
            } else {
                queueForSync(updated.id, SyncOperation.UPDATE)
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update invoice", e)
            Result.failure(e)
        }
    }
    
    /**
     * Delete invoice.
     */
    suspend fun deleteInvoice(invoiceId: String, userId: String): Result<Unit> {
        return try {
            Log.d(TAG, "Deleting invoice: $invoiceId")
            
            invoiceDao.deleteById(invoiceId)
            
            if (networkMonitor.isCurrentlyOnline()) {
                // Delete from Firestore: users/{userId}/invoices/{invoiceId}
                firestore.collection(COLLECTION_USERS)
                    .document(userId)
                    .collection(SUBCOLLECTION_INVOICES)
                    .document(invoiceId)
                    .delete()
                    .await()
                Log.d(TAG, "Invoice deleted from Firebase: users/$userId/invoices/$invoiceId")
            } else {
                queueForSync(invoiceId, SyncOperation.DELETE)
            }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete invoice", e)
            Result.failure(e)
        }
    }
    
    /**
     * Get all invoices for a user (from local database).
     * Returns Flow for reactive updates.
     */
    fun getInvoices(userId: String): Flow<List<LocalInvoice>> {
        return invoiceDao.getAllByUser(userId)
    }
    
    /**
     * Get single invoice by ID.
     */
    suspend fun getInvoiceById(invoiceId: String): LocalInvoice? {
        return invoiceDao.getById(invoiceId)
    }
    
    /**
     * Get count of unsynced invoices.
     */
    suspend fun getUnsyncedCount(userId: String): Int {
        return invoiceDao.getUnsyncedCount().first()
    }
    
    /**
     * Get pending sync items count.
     */
    suspend fun getPendingSyncCount(): Int {
        return syncQueueDao.getPendingCount().first()
    }
    
    /**
     * Sync single invoice to Firebase with correct structure: users/{userId}/invoices/{invoiceId}
     */
    private suspend fun syncInvoiceToFirebase(invoice: LocalInvoice) {
        try {
            Log.d(TAG, "Syncing invoice to Firebase: ${invoice.id}")
            
            // Upload image to Firebase Storage (get both gs:// path and HTTPS url)
            // If we already have a gs:// storage URI, resolve its HTTPS download URL.
            val (imageGsPath, imageHttpsUrl) = if (invoice.imageLocalPath != null) {
                val up = uploadImageToStorage(invoice.userId, invoice.id, invoice.imageLocalPath)
                Pair(up.gsPath, up.httpsUrl)
            } else {
                val uri = invoice.imageUri
                when {
                    uri.isNullOrBlank() -> Pair("", "")
                    uri.startsWith("gs://", ignoreCase = true) -> {
                        try {
                            val ref = storage.getReferenceFromUrl(uri)
                            val https = ref.downloadUrl.await().toString()
                            Log.d(TAG, "Resolved HTTPS from gs://: $https")
                            Pair(uri, https)
                        } catch (e: Exception) {
                            Log.w(TAG, "Could not resolve HTTPS for gs URI, keeping gs only", e)
                            Pair(uri, "")
                        }
                    }
                    uri.startsWith("http://", ignoreCase = true) || uri.startsWith("https://", ignoreCase = true) -> Pair("", uri)
                    else -> Pair("", uri)
                }
            }
            
            // Build user metadata
            val authUser = try { FirebaseAuth.getInstance().currentUser } catch (_: Exception) { null }
            val userEmail = authUser?.email ?: ""
            val userName = authUser?.displayName ?: ""

            // Prepare Firestore document to match the provided integration spec
            val isoDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(invoice.date)
            val includesVat = (invoice.vat24 > 0.0) || (invoice.vat11 > 0.0) || (invoice.vat > 0.0)
            val inferredVatRate = when {
                invoice.vat24 > 0.0 -> 0.24
                invoice.vat11 > 0.0 -> 0.11
                else -> 0.0
            }

            val normalizedVendor = (invoice.vendorName ?: "").trim().let { v ->
                // Uppercase for common chains per spec hint; fallback to original if empty
                if (v.isNotBlank()) v.uppercase() else v
            }

            val invoiceData = hashMapOf(
                // Core image fields (HTTPS for web, gs:// kept separately)
                "imagePath" to (imageHttpsUrl ?: ""),
                "imageUrl" to (imageHttpsUrl ?: ""),
                "originalImageUrl" to (imageHttpsUrl ?: ""),
                "storagePath" to (imageGsPath ?: ""),

                // User info
                "userId" to invoice.userId,
                "userName" to userName,
                "userEmail" to userEmail,
                // optional companyId can be added later from profile

                // Amounts
                "amount" to invoice.totalAmount, // Heildarupphæð með VSK
                "totalAmount" to invoice.totalAmount,
                "vat24" to invoice.vat24,
                "vat11" to invoice.vat11,

                // Invoice metadata
                "vendor" to normalizedVendor,
                "vendorName" to invoice.vendorName,
                "invoiceNumber" to (invoice.invoiceNumber ?: ""),
                "date" to isoDate, // ISO yyyy-MM-dd per spec
                "category" to (invoice.category ?: ""),
                "notes" to (invoice.notes ?: ""),
                "itemsSummary" to (invoice.itemsSummary ?: ""),

                // Timestamps
                "createdAt" to com.google.firebase.Timestamp(invoice.createdAt),
                "updatedAt" to com.google.firebase.Timestamp(invoice.updatedAt),

                // Status and VAT flags
                "status" to "pending",
                "includesVAT" to includesVat,
                "vatRate" to inferredVatRate,
                "currency" to "ISK",

                // For compatibility and search
                "uploadedBy" to invoice.userId,
                "vat" to invoice.vat,
                "metadataHash" to (invoice.metadataHash ?: "")
            )
            
            // Save to Firestore: users/{userId}/invoices/{invoiceId}
            firestore.collection(COLLECTION_USERS)
                .document(invoice.userId)
                .collection(SUBCOLLECTION_INVOICES)
                .document(invoice.id)
                .set(invoiceData)
                .await()
            
            Log.d(TAG, "✅ Invoice synced to users/${invoice.userId}/invoices/${invoice.id}")
            
            // Mark as synced in local database
            invoiceDao.updateSyncStatus(
                id = invoice.id,
                synced = true,
                attempts = 0,
                lastAttempt = Date(),
                error = null
            )

            // Remove from sync queue if exists
            syncQueueDao.deleteByInvoiceId(invoice.id)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync invoice to Firebase: ${invoice.id}", e)
            
            // Update sync status with error
            invoiceDao.updateSyncStatus(
                id = invoice.id,
                synced = false,
                attempts = invoice.syncAttempts + 1,
                lastAttempt = Date(),
                error = e.message
            )
            
            // Queue for retry
            queueForSync(invoice.id, SyncOperation.CREATE, e.message)
            
            throw e
        }
    }

    private data class UploadedPaths(val gsPath: String, val httpsUrl: String)

    /**
     * Upload image to Firebase Storage in legacy-compatible location.
     * Path: receipts/receipt_{invoiceId}_{timestamp}.jpg
     * Returns: both gs:// path and HTTPS download URL
     */
    private suspend fun uploadImageToStorage(userId: String, invoiceId: String, localPath: String): UploadedPaths {
        // Legacy-compatible filename & folder (used by management site)
        val filename = "receipt_${invoiceId}_${System.currentTimeMillis()}.jpg"

        // Upload under top-level 'receipts' for compatibility
        val storageRef = storage.reference
            .child("receipts")
            .child(filename)

        Log.d(TAG, "📤 Uploading (compressed) to path: ${storageRef.path}")

        // Compress local image before upload
        val compressed = `is`.iceveflausnir.skanniapp.utils.ImageCompressor.compressFromFilePath(
            appContext,
            localPath,
            maxDim = 1600,
            quality = 80
        )

        storageRef.putBytes(compressed).await()

        // Build both gs:// path and HTTPS download URL
        val bucketName = storage.reference.bucket
        val gsPath = "gs://$bucketName/receipts/$filename"
        val httpsUrl = storageRef.downloadUrl.await().toString()

        Log.d(TAG, "✅ Image uploaded successfully")
        Log.d(TAG, "🔗 gsPath: $gsPath")
        Log.d(TAG, "🔗 httpsUrl: $httpsUrl")

        return UploadedPaths(gsPath = gsPath, httpsUrl = httpsUrl)
    }

    /**
     * Queue invoice for sync.
     */
    private suspend fun queueForSync(
        invoiceId: String,
        operation: SyncOperation,
        error: String? = null
    ) {
        val syncItem = SyncQueue(
            invoiceId = invoiceId,
            operation = operation,
            attempts = 0,
            error = error,
            createdAt = Date(),
            updatedAt = Date()
        )
        
        syncQueueDao.insert(syncItem)
        Log.d(TAG, "Invoice queued for sync: $invoiceId, operation: $operation")
    }
    
    /**
     * Sync all pending invoices.
     * Called by SyncWorker.
     */
    suspend fun syncPendingInvoices(): Result<Int> {
        return try {
            Log.d(TAG, "Starting sync of pending invoices")
            
            val pendingItems = syncQueueDao.getPending()
            Log.d(TAG, "Found ${pendingItems.size} pending sync items")
            
            var successCount = 0
            var failCount = 0
            
            for (item in pendingItems) {
                try {
                    when (item.operation) {
                        SyncOperation.CREATE, SyncOperation.UPDATE -> {
                            val invoice = invoiceDao.getById(item.invoiceId)
                            if (invoice != null) {
                                syncInvoiceToFirebase(invoice)
                                successCount++
                            } else {
                                Log.w(TAG, "Invoice not found for sync: ${item.invoiceId}")
                                syncQueueDao.deleteById(item.id)
                            }
                        }
                        SyncOperation.DELETE -> {
                            val invoice = invoiceDao.getById(item.invoiceId)
                            if (invoice != null) {
                                // Delete from Firestore: users/{userId}/invoices/{invoiceId}
                                firestore.collection(COLLECTION_USERS)
                                    .document(invoice.userId)
                                    .collection(SUBCOLLECTION_INVOICES)
                                    .document(item.invoiceId)
                                    .delete()
                                    .await()
                                syncQueueDao.deleteById(item.id)
                                successCount++
                            } else {
                                Log.w(TAG, "Invoice not found for delete: ${item.invoiceId}")
                                syncQueueDao.deleteById(item.id)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to sync item: ${item.invoiceId}", e)
                    
                    // Update attempts and schedule retry
                    val nextRetry = calculateNextRetry(item.attempts + 1)
                    syncQueueDao.updateAttempt(
                        id = item.id,
                        attempts = item.attempts + 1,
                        lastAttempt = Date(),
                        nextRetry = nextRetry,
                        error = e.message
                    )
                    
                    failCount++
                }
            }
            
            Log.d(TAG, "Sync completed: $successCount success, $failCount failed")
            Result.success(successCount)
            
        } catch (e: Exception) {
            Log.e(TAG, "Sync process failed", e)
            Result.failure(e)
        }
    }
    
    /**
     * Calculate next retry time with exponential backoff.
     * - Attempt 1: 1 minute
     * - Attempt 2: 5 minutes
     * - Attempt 3: 15 minutes
     * - Attempt 4: 1 hour
     * - Attempt 5+: 4 hours
     */
    private fun calculateNextRetry(attempts: Int): Date {
        val delayMinutes = when (attempts) {
            1 -> 1L
            2 -> 5L
            3 -> 15L
            4 -> 60L
            else -> 240L
        }
        
        return Date(System.currentTimeMillis() + delayMinutes * 60 * 1000)
    }
    
    /**
     * Force sync now (called from UI).
     */
    suspend fun forceSyncNow(): Result<Int> {
        return if (networkMonitor.isCurrentlyOnline()) {
            syncPendingInvoices()
        } else {
            Result.failure(Exception("No internet connection"))
        }
    }
    
    /**
     * Check if online.
     */
    fun isOnline(): Flow<Boolean> {
        return networkMonitor.isOnline
    }

    /**
     * Observe invoices from Firestore (users/{userId}/invoices) in real-time.
     */
    fun observeInvoicesFromFirestore(userId: String): Flow<List<LocalInvoice>> = callbackFlow {
        Log.d(TAG, "📡 Starting real-time Firestore listener for user: $userId")
        
        val listener = firestore
            .collection(COLLECTION_USERS)
            .document(userId)
            .collection(SUBCOLLECTION_INVOICES)
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "❌ Firestore listener error", error)
                    close(error)
                    return@addSnapshotListener
                }
                
                val invoices = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val parsedDate: Date = when (val dv = doc.get("date")) {
                            is Timestamp -> dv.toDate()
                            is String -> try {
                                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).parse(dv) ?: Date()
                            } catch (_: Exception) { Date() }
                            else -> Date()
                        }
                        LocalInvoice(
                            id = doc.id,
                            vendorName = doc.getString("vendorName") ?: "",
                            date = parsedDate,
                            amount = doc.getDouble("amount") ?: 0.0,
                            vat = doc.getDouble("vat") ?: 0.0,
                            vat24 = doc.getDouble("vat24") ?: 0.0,
                            vat11 = doc.getDouble("vat11") ?: 0.0,
                            totalAmount = doc.getDouble("totalAmount") ?: 0.0,
                            invoiceNumber = doc.getString("invoiceNumber"),
                            category = doc.getString("category"),
                            notes = doc.getString("notes"),
                            itemsSummary = doc.getString("itemsSummary"),
                            imageUri = doc.getString("imageUrl")
                                ?: doc.getString("originalImageUrl")
                                ?: doc.getString("imageUri")
                                ?: doc.getString("imagePath")
                                ?: "",
                            imageLocalPath = doc.getString("imageLocalPath"),
                            ocrStatus = doc.getString("ocrStatus"),
                            ocrError = doc.getString("ocrError"),
                            imageHash = doc.getString("imageHash"),
                            metadataHash = doc.getString("metadataHash"),
                            synced = true, // From Firestore = already synced
                            syncAttempts = 0,
                            lastSyncAttempt = null,
                            syncError = null,
                            createdAt = (doc.get("createdAt") as? Timestamp)?.toDate() ?: Date(),
                            updatedAt = (doc.get("updatedAt") as? Timestamp)?.toDate() ?: Date(),
                            userId = userId
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing invoice doc: ${doc.id}", e)
                        null
                    }
                } ?: emptyList()
                
                Log.d(TAG, "📊 Received ${invoices.size} invoices from Firestore")
                trySend(invoices)
            }
        
        awaitClose { 
            Log.d(TAG, "🔌 Closing Firestore listener")
            listener.remove() 
        }
    }

    /**
     * Observe legacy invoices from top-level collection "invoices" where uploadedBy == userId.
     * Some older data may have been stored outside users/{userId}/invoices. We read those too
     * (client-side filter to last 12 months to avoid loading everything and to avoid index needs).
     */
    fun observeLegacyInvoicesFromTopLevel(userId: String): Flow<List<LocalInvoice>> = callbackFlow {
        Log.d(TAG, "📡 Starting legacy top-level invoices listener for user: $userId")

        val twelveMonthsAgo = Date(System.currentTimeMillis() - 365L * 24L * 60L * 60L * 1000L)

        val listener = firestore
            .collection("invoices")
            .whereEqualTo("uploadedBy", userId)
            // No orderBy here to avoid composite index requirement; sort client-side
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "❌ Legacy invoices listener error", error)
                    close(error)
                    return@addSnapshotListener
                }

                val invoices = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val date = when (val dv = doc.get("date")) {
                            is Timestamp -> dv.toDate()
                            is String -> try {
                                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).parse(dv) ?: Date()
                            } catch (_: Exception) { Date() }
                            else -> Date()
                        }
                        if (date.before(twelveMonthsAgo)) {
                            return@mapNotNull null // Only last 12 months
                        }
                        LocalInvoice(
                            id = doc.id,
                            vendorName = doc.getString("vendor") ?: doc.getString("vendorName") ?: "",
                            date = date,
                            amount = doc.getDouble("amount") ?: 0.0,
                            vat = doc.getDouble("vat") ?: 0.0,
                            vat24 = doc.getDouble("vat24") ?: 0.0,
                            vat11 = doc.getDouble("vat11") ?: 0.0,
                            totalAmount = doc.getDouble("totalAmount") ?: (doc.getDouble("amount") ?: 0.0),
                            invoiceNumber = doc.getString("invoiceNumber"),
                            category = doc.getString("category"),
                            notes = doc.getString("notes"),
                            itemsSummary = doc.getString("itemsSummary"),
                            imageUri = doc.getString("imageUrl")
                                ?: doc.getString("originalImageUrl")
                                ?: doc.getString("imageUri")
                                ?: doc.getString("imagePath")
                                ?: "",
                            imageLocalPath = null,
                            ocrStatus = doc.getString("ocrStatus"),
                            ocrError = doc.getString("ocrError"),
                            imageHash = doc.getString("imageHash"),
                            metadataHash = doc.getString("metadataHash"),
                            synced = true,
                            syncAttempts = 0,
                            lastSyncAttempt = null,
                            syncError = null,
                            createdAt = (doc.get("createdAt") as? Timestamp)?.toDate() ?: date,
                            updatedAt = (doc.get("updatedAt") as? Timestamp)?.toDate() ?: date,
                            userId = (doc.getString("userId") ?: doc.getString("uploadedBy") ?: userId)
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing legacy invoice doc: ${doc.id}", e)
                        null
                    }
                }?.sortedByDescending { it.date } ?: emptyList()

                Log.d(TAG, "📊 Received ${invoices.size} legacy invoices (last 12 months)")
                trySend(invoices)
            }

        awaitClose {
            Log.d(TAG, "🔌 Closing legacy invoices listener")
            listener.remove()
        }
    }

    /**
     * Observe all invoices (merged from local Room + Firestore real-time).
     */
    fun observeAllInvoices(userId: String): Flow<List<LocalInvoice>> {
        val localFlow = invoiceDao.getAllByUser(userId)
        val remoteUserFlow = observeInvoicesFromFirestore(userId)
        val legacyFlow = observeLegacyInvoicesFromTopLevel(userId)

        return combine(localFlow, remoteUserFlow, legacyFlow) { localInvoices, remoteUserInvoices, legacyInvoices ->
            Log.d(TAG, "🔄 Merging local (${localInvoices.size}) + remoteUser (${remoteUserInvoices.size}) + legacy (${legacyInvoices.size})")

            // Build map from user subcollection invoices (source of truth for cloud)
            val mergedById = remoteUserInvoices.associateBy { it.id }.toMutableMap()

            // Bring in legacy invoices not present in user subcollection, using metadataHash or strong heuristics to avoid duplicates
            legacyInvoices.forEach { legacy ->
                val duplicateExists = remoteUserInvoices.any { userInv ->
                    val mhMatch = !legacy.metadataHash.isNullOrBlank() && legacy.metadataHash == userInv.metadataHash
                    val nrMatch = !legacy.invoiceNumber.isNullOrBlank() && legacy.invoiceNumber == userInv.invoiceNumber
                    val amtMatch = kotlin.math.abs(legacy.totalAmount - userInv.totalAmount) < 0.5
                    val dateMatch = kotlin.math.abs(legacy.date.time - userInv.date.time) < (48L * 60L * 60L * 1000L) // within 2 days
                    mhMatch || (nrMatch && amtMatch && dateMatch)
                }
                if (!duplicateExists) {
                    mergedById["legacy_${legacy.id}"] = legacy // distinct key to avoid collision
                }
            }

            // Add local unsynced invoices (not yet in cloud by ID)
            localInvoices.filter { !it.synced }.forEach { local ->
                if (!mergedById.containsKey(local.id)) {
                    mergedById[local.id] = local
                }
            }

            val result = mergedById.values.sortedByDescending { it.date }
            Log.d(TAG, "✅ Merged result: ${result.size} invoices (including legacy last 12 months)")
            result
        }
    }
}

