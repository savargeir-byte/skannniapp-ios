package `is`.iceveflausnir.skanniapp.repository

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import `is`.iceveflausnir.skanniapp.database.AppDatabase
import `is`.iceveflausnir.skanniapp.database.dao.InvoiceDao
import `is`.iceveflausnir.skanniapp.database.dao.SyncQueueDao
import `is`.iceveflausnir.skanniapp.database.entities.LocalInvoice
import `is`.iceveflausnir.skanniapp.database.entities.SyncOperation
import `is`.iceveflausnir.skanniapp.database.entities.SyncQueue
import `is`.iceveflausnir.skanniapp.utils.NetworkMonitor
import kotlinx.coroutines.flow.Flow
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
     * Upload image to Firebase Storage with correct path: users/{userId}/invoices/{invoiceId}/original.jpg
     */
    private suspend fun uploadImageToStorage(userId: String, invoiceId: String, localPath: String): String {
        val storageRef = storage.reference
            .child("$STORAGE_PATH/$userId/invoices/$invoiceId/original.jpg")
        
        val file = java.io.File(localPath)
        val uploadTask = storageRef.putFile(android.net.Uri.fromFile(file)).await()
        
        val downloadUrl = storageRef.downloadUrl.await().toString()
        Log.d(TAG, "✅ Image uploaded to: users/$userId/invoices/$invoiceId/original.jpg")
        
        return downloadUrl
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
}
