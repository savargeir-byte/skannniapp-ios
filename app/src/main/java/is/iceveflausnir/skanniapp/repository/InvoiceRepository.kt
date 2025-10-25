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
    private val database = AppDatabase.getDatabase(context)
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
            
            // Upload image to Firebase Storage
            val imageUrl = if (invoice.imageLocalPath != null) {
                uploadImageToStorage(invoice.userId, invoice.id, invoice.imageLocalPath)
            } else {
                invoice.imageUri
            }
            
            // Prepare Firestore document (matching dashboard structure)
            val invoiceData = hashMapOf(
                "vendorName" to invoice.vendorName,
                "vendor" to invoice.vendorName,  // Dashboard uses "vendor"
                "date" to com.google.firebase.Timestamp(invoice.date),
                "amount" to invoice.amount,
                "vat" to invoice.vat,
                "totalAmount" to invoice.totalAmount,
                "invoiceNumber" to (invoice.invoiceNumber ?: ""),
                "category" to (invoice.category ?: ""),
                "notes" to (invoice.notes ?: ""),
                "itemsSummary" to (invoice.itemsSummary ?: ""),
                "imageUrl" to imageUrl,
                "originalImageUrl" to imageUrl,  // Dashboard uses this
                "imagePath" to imageUrl,  // Legacy field
                "createdAt" to com.google.firebase.Timestamp(invoice.createdAt),
                "updatedAt" to com.google.firebase.Timestamp(invoice.updatedAt),
                "uploadedBy" to invoice.userId,  // Dashboard uses this
                "userId" to invoice.userId,
                "status" to "processed"  // Dashboard expects this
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
    
    /**
     * Upload image to Firebase Storage matching Firestore structure.
     * Path: users/{userId}/invoices/{filename}.jpg (matches Firestore collection structure)
     * Returns: gs://bucket/users/{userId}/invoices/{filename}.jpg
     */
    private suspend fun uploadImageToStorage(userId: String, @Suppress("UNUSED_PARAMETER") invoiceId: String, localPath: String): String {
        // Generate unique filename
        val filename = "${UUID.randomUUID()}.jpg"

        // Create Storage reference: users/{userId}/invoices/{filename}.jpg (matches Firestore structure)
        val storageRef = storage.reference
            .child("users")
            .child(userId)
            .child("invoices")
            .child(filename)

        Log.d(TAG, "📤 Uploading to path: ${storageRef.path}")

        val file = java.io.File(localPath)
        storageRef.putFile(android.net.Uri.fromFile(file)).await()

        // CRITICAL: Build gs:// URL to match Firestore structure
        // Format: gs://{bucket}/users/{userId}/invoices/{filename}
        val bucketName = storage.reference.bucket
        Log.d(TAG, "🪣 Bucket name: $bucketName")
        
        val imagePath = "gs://$bucketName/users/$userId/invoices/$filename"

        Log.d(TAG, "✅ Image uploaded successfully")
        Log.d(TAG, "🔗 Image path: $imagePath")

        return imagePath
    }    /**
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
     * Observe invoices from Firestore in real-time.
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
                        LocalInvoice(
                            id = doc.id,
                            vendorName = doc.getString("vendorName") ?: "",
                            date = (doc.get("date") as? Timestamp)?.toDate() ?: Date(),
                            amount = doc.getDouble("amount") ?: 0.0,
                            vat = doc.getDouble("vat") ?: 0.0,
                            vat24 = doc.getDouble("vat24") ?: 0.0,
                            vat11 = doc.getDouble("vat11") ?: 0.0,
                            totalAmount = doc.getDouble("totalAmount") ?: 0.0,
                            invoiceNumber = doc.getString("invoiceNumber"),
                            category = doc.getString("category"),
                            notes = doc.getString("notes"),
                            itemsSummary = doc.getString("itemsSummary"),
                            imageUri = doc.getString("imageUri") ?: doc.getString("imagePath") ?: "",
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
     * Observe all invoices (merged from local Room + Firestore real-time).
     */
    fun observeAllInvoices(userId: String): Flow<List<LocalInvoice>> {
        return combine(
            invoiceDao.getAllByUser(userId),
            observeInvoicesFromFirestore(userId)
        ) { localInvoices, remoteInvoices ->
            Log.d(TAG, "🔄 Merging local (${localInvoices.size}) + remote (${remoteInvoices.size})")
            
            // Create map of remote invoices by ID
            val remoteMap = remoteInvoices.associateBy { it.id }
            
            // Get local unsynced invoices
            val localUnsyncedMap = localInvoices
                .filter { !it.synced }
                .associateBy { it.id }
            
            // Merge: Remote wins for conflicts, keep local-only unsynced
            val mergedMap = mutableMapOf<String, LocalInvoice>()
            
            // Add all remote (they are source of truth for synced data)
            mergedMap.putAll(remoteMap)
            
            // Add local unsynced that aren't in remote
            localUnsyncedMap.forEach { (id, invoice) ->
                if (!mergedMap.containsKey(id)) {
                    mergedMap[id] = invoice
                }
            }
            
            val result = mergedMap.values
                .sortedByDescending { it.date }
            
            Log.d(TAG, "✅ Merged result: ${result.size} invoices")
            result
        }
    }
}

