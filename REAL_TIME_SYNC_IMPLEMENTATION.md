# 📱 Real-time Sync Implementation - Aðlagað fyrir SkanniApp

**Markmið:** App og Dashboard vinna saman í rauntíma með offline-first architecture

---

## 🎯 Núverandi Staða

### ✅ Hvað er nú þegar tilbúið:
- **StateFlow** í NotificationViewModel (gott dæmi!)
- **Offline-first** með Room Database + SyncQueue
- **Firebase Storage** path: `users/{userId}/invoices/{filename}.jpg`
- **Firestore** path: `users/{userId}/invoices/{invoiceId}`
- **Background sync** með WorkManager

### ⚠️ Hvað vantar:
- Real-time Firestore listener fyrir invoices
- OCR status fields í LocalInvoice
- Processing indicator í UI
- Cloud Functions call með invoiceId

---

## 📋 Implementation Plan

### Hluti 1: Bæta við OCR Status í LocalInvoice

#### 1.1 Uppfæra LocalInvoice.kt

```kotlin
package `is`.iceveflausnir.skanniapp.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import `is`.iceveflausnir.skanniapp.database.converters.DateConverter
import java.util.Date

@Entity(tableName = "invoices")
@TypeConverters(DateConverter::class)
data class LocalInvoice(
    @PrimaryKey
    val id: String,
    
    // Invoice data
    val vendorName: String,
    val date: Date,
    val amount: Double,
    val vat: Double,
    val vat24: Double = 0.0,  // ← Þegar til
    val vat11: Double = 0.0,  // ← Þegar til
    val totalAmount: Double,
    val invoiceNumber: String? = null,
    val category: String? = null,
    val notes: String? = null,
    
    // Image data
    val imageUri: String,
    val imageLocalPath: String? = null,
    
    // 🔥 NÝTT: OCR Status
    val ocrStatus: String? = null,  // "pending", "processing", "completed", "failed"
    val ocrError: String? = null,   // Error message if failed
    
    // Duplicate detection hashes
    val imageHash: String? = null,
    val metadataHash: String? = null,
    
    // Sync metadata
    val synced: Boolean = false,
    val syncAttempts: Int = 0,
    val lastSyncAttempt: Date? = null,
    val syncError: String? = null,
    
    // Timestamps
    val createdAt: Date = Date(),
    val updatedAt: Date = Date(),
    
    // User
    val userId: String
)
```

#### 1.2 Database Migration

Bæta við í `AppDatabase.kt`:

```kotlin
@Database(
    entities = [LocalInvoice::class, SyncQueue::class],
    version = 3,  // ← Hækka version
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    // ...
    
    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add OCR status columns
                database.execSQL("ALTER TABLE invoices ADD COLUMN ocrStatus TEXT")
                database.execSQL("ALTER TABLE invoices ADD COLUMN ocrError TEXT")
                database.execSQL("ALTER TABLE invoices ADD COLUMN vat24 REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE invoices ADD COLUMN vat11 REAL NOT NULL DEFAULT 0.0")
            }
        }
        
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "skanni_database"
                )
                    .addMigrations(MIGRATION_2_3)  // ← Bæta við migration
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
```

---

### Hluti 2: Real-time Firestore Listener

#### 2.1 Bæta við observeInvoices() í InvoiceRepository.kt

```kotlin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query

/**
 * 🔥 NÝTT: Real-time stream of invoices from Firestore
 * Updates automatically when Dashboard makes changes
 */
fun observeInvoicesFromFirestore(userId: String): Flow<List<LocalInvoice>> = callbackFlow {
    Log.d(TAG, "📡 Starting real-time listener for user: $userId")
    
    val listener = firestore
        .collection(COLLECTION_USERS)
        .document(userId)
        .collection(SUBCOLLECTION_INVOICES)
        .orderBy("date", Query.Direction.DESCENDING)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "❌ Listener error: ${error.message}")
                close(error)
                return@addSnapshotListener
            }
            
            val invoices = snapshot?.documents?.mapNotNull { doc ->
                try {
                    // Convert Firestore document to LocalInvoice
                    LocalInvoice(
                        id = doc.id,
                        vendorName = doc.getString("vendor") ?: "",
                        date = doc.getTimestamp("date")?.toDate() ?: Date(),
                        amount = doc.getDouble("amount") ?: 0.0,
                        vat = doc.getDouble("vat") ?: 0.0,
                        vat24 = doc.getDouble("vat24") ?: 0.0,
                        vat11 = doc.getDouble("vat11") ?: 0.0,
                        totalAmount = doc.getDouble("amount") ?: 0.0,
                        invoiceNumber = doc.getString("invoiceNumber"),
                        category = doc.getString("category"),
                        notes = doc.getString("notes"),
                        imageUri = doc.getString("imagePath") ?: "",
                        imageLocalPath = null,
                        
                        // 🔥 OCR Status
                        ocrStatus = doc.getString("ocrStatus"),
                        ocrError = doc.getString("ocrError"),
                        
                        // Sync status
                        synced = true,  // From Firestore = already synced
                        syncAttempts = 0,
                        lastSyncAttempt = null,
                        syncError = null,
                        
                        // Timestamps
                        createdAt = doc.getTimestamp("timestamps.createdAt")?.toDate() ?: Date(),
                        updatedAt = doc.getTimestamp("timestamps.updatedAt")?.toDate() ?: Date(),
                        
                        userId = userId
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "⚠️ Error parsing invoice ${doc.id}: ${e.message}")
                    null
                }
            } ?: emptyList()
            
            Log.d(TAG, "📊 Invoices updated from Firestore: ${invoices.size}")
            
            // Check for processing invoices
            val processing = invoices.filter { it.ocrStatus == "processing" }
            if (processing.isNotEmpty()) {
                Log.d(TAG, "⏳ Processing: ${processing.size} invoices")
            }
            
            trySend(invoices)
        }
    
    awaitClose { 
        Log.d(TAG, "🔌 Stopping Firestore listener")
        listener.remove() 
    }
}

/**
 * 🔥 NÝTT: Merge local and remote invoices
 * Returns combined list prioritizing Firestore data
 */
fun observeAllInvoices(userId: String): Flow<List<LocalInvoice>> = callbackFlow {
    // Get local invoices
    val localFlow = invoiceDao.getAllInvoices()
    
    // Get remote invoices
    val remoteFlow = observeInvoicesFromFirestore(userId)
    
    // Combine both flows
    combine(localFlow, remoteFlow) { local, remote ->
        val remoteIds = remote.map { it.id }.toSet()
        
        // Priority: Remote data (synced) + Local-only (not synced yet)
        val localOnly = local.filter { it.id !in remoteIds }
        
        Log.d(TAG, "📦 Merged invoices - Remote: ${remote.size}, Local-only: ${localOnly.size}")
        
        remote + localOnly
    }.collect { merged ->
        trySend(merged)
    }
    
    awaitClose { 
        Log.d(TAG, "🔌 Stopping merged listener")
    }
}
```

---

### Hluti 3: Uppfæra Upload til að kalla OCR

#### 3.1 Bæta við Firebase Functions dependency

Í `app/build.gradle.kts`:

```kotlin
dependencies {
    // ... existing dependencies
    
    // 🔥 NÝTT: Firebase Functions fyrir OCR
    implementation("com.google.firebase:firebase-functions-ktx:20.4.0")
}
```

#### 3.2 Uppfæra saveInvoice() í InvoiceRepository.kt

```kotlin
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase

/**
 * Save invoice offline-first + trigger OCR
 */
suspend fun saveInvoice(invoice: LocalInvoice): Result<String> {
    return try {
        Log.d(TAG, "Saving invoice offline-first: ${invoice.id}")
        
        // 🔥 UPDATED: Set initial OCR status
        val invoiceWithStatus = invoice.copy(
            ocrStatus = "pending"
        )
        
        // 1. Save locally first
        invoiceDao.insert(invoiceWithStatus)
        Log.d(TAG, "Invoice saved to local database: ${invoice.id}")
        
        // 2. Check network and sync or queue
        if (networkMonitor.isCurrentlyOnline()) {
            Log.d(TAG, "Online - attempting immediate sync")
            syncInvoiceToFirebase(invoiceWithStatus)
            
            // 🔥 NÝTT: Trigger OCR processing
            triggerOcrProcessing(invoice.id, invoice.userId, invoice.imageUri)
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
 * 🔥 NÝTT: Trigger Cloud Function OCR processing
 */
private suspend fun triggerOcrProcessing(
    invoiceId: String,
    userId: String,
    imagePath: String
) {
    try {
        Log.d(TAG, "🚀 Triggering OCR for invoice: $invoiceId")
        
        val functions = Firebase.functions
        val result = functions
            .getHttpsCallable("processReceiptOCR")
            .call(hashMapOf(
                "imagePath" to imagePath,
                "invoiceId" to invoiceId,
                "userId" to userId
            ))
            .await()
        
        Log.d(TAG, "✅ OCR triggered successfully: ${result.data}")
    } catch (e: Exception) {
        Log.w(TAG, "⚠️ OCR trigger failed (invoice still saved): ${e.message}")
        // Don't fail the whole upload if OCR fails - invoice is already saved
        
        // Optionally update local status to "failed"
        invoiceDao.updateOcrStatus(invoiceId, "failed", e.message)
    }
}
```

#### 3.3 Bæta við updateOcrStatus() í InvoiceDao.kt

```kotlin
@Dao
interface InvoiceDao {
    // ... existing methods
    
    /**
     * 🔥 NÝTT: Update OCR status
     */
    @Query("UPDATE invoices SET ocrStatus = :status, ocrError = :error WHERE id = :id")
    suspend fun updateOcrStatus(id: String, status: String, error: String?)
    
    /**
     * 🔥 NÝTT: Update VAT breakdown
     */
    @Query("UPDATE invoices SET vat24 = :vat24, vat11 = :vat11, vat = :vat WHERE id = :id")
    suspend fun updateVatBreakdown(id: String, vat24: Double, vat11: Double, vat: Double)
}
```

---

### Hluti 4: UI með Processing Indicator

#### 4.1 Uppfæra InvoiceRecord.kt

```kotlin
package `is`.iceveflausnir.skanniapp.model

data class InvoiceRecord(
    val id: Long,
    val date: String,
    val monthKey: String,
    val vendor: String,
    val amount: Double,
    val vat: Double = 0.0,
    val vat24: Double = 0.0,
    val vat11: Double = 0.0,
    val imagePath: String? = null,
    val invoiceNumber: String? = null,
    val categoryId: String? = null,
    val description: String? = null,
    val ocrText: String? = null,
    val isManuallyClassified: Boolean = false,
    val classificationConfidence: Double = 0.0,
    val cloudImageUrl: String? = null,
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.NOT_SYNCED,
    
    // 🔥 NÝTT: OCR Status
    val ocrStatus: String? = null,
    val ocrError: String? = null
)
```

#### 4.2 Bæta við Processing Indicator í OverviewScreen.kt

Í invoice card (around line 400-500):

```kotlin
// Existing card content
Card(
    modifier = Modifier
        .fillMaxWidth()
        .clickable { expandedInvoice = invoice; showSheet = true },
    colors = CardDefaults.cardColors(
        // 🔥 NÝTT: Highlight processing invoices
        containerColor = when (invoice.ocrStatus) {
            "processing" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            "failed" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
            else -> Color.White.copy(alpha = 0.95f)
        }
    ),
    shape = RoundedCornerShape(16.dp)
) {
    Column(modifier = Modifier.padding(16.dp)) {
        // ... existing vendor, amount, etc.
        
        // 🔥 NÝTT: VAT Breakdown (if available)
        if (invoice.vat24 > 0 || invoice.vat11 > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                if (invoice.vat24 > 0) {
                    Text(
                        text = "VSK 24%: ${invoice.vat24.toInt()} kr",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF4CAF50),
                        fontWeight = FontWeight.Medium
                    )
                }
                
                if (invoice.vat11 > 0) {
                    if (invoice.vat24 > 0) {
                        Spacer(modifier = Modifier.width(16.dp))
                    }
                    Text(
                        text = "VSK 11%: ${invoice.vat11.toInt()} kr",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2196F3),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        
        // 🔥 NÝTT: OCR Processing Status
        when (invoice.ocrStatus) {
            "processing" -> {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF4CAF50)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Vinnur úr OCR...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF4CAF50)
                    )
                }
            }
            
            "failed" -> {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OCR villa: ${invoice.ocrError ?: "Óþekkt"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
```

---

## 🧪 Testing Checklist

### 1. Database Migration
- [ ] Uninstall app
- [ ] Reinstall
- [ ] Verify no crash
- [ ] Check database schema contains `ocrStatus`, `ocrError`

### 2. OCR Trigger
- [ ] Scan new invoice
- [ ] Check logcat: "🚀 Triggering OCR for invoice: xxx"
- [ ] Check logcat: "✅ OCR triggered successfully"
- [ ] Verify Firestore: `ocrStatus = "pending"`

### 3. Real-time Updates
- [ ] Open Dashboard
- [ ] Edit invoice (change vendor)
- [ ] App should update automatically (no refresh)
- [ ] Verify logcat: "📊 Invoices updated from Firestore: X"

### 4. Processing Indicator
- [ ] After scan, verify card shows spinner
- [ ] Wait for OCR to complete
- [ ] Verify spinner disappears
- [ ] Verify VAT breakdown appears

### 5. Error Handling
- [ ] Trigger OCR error (invalid image)
- [ ] Verify error icon appears
- [ ] Verify error message shown

---

## 📊 Expected Flow

```
User scans invoice
  ↓
App saves to Room with ocrStatus="pending"
  ↓
App syncs to Firestore
  ↓
App calls processReceiptOCR(invoiceId, userId, imagePath)
  ↓
Cloud Function sets ocrStatus="processing"
  ↓
Firestore listener updates app instantly
  ↓
UI shows spinner: "Vinnur úr OCR..."
  ↓
OCR completes, updates vat24, vat11, vendor
  ↓
Cloud Function sets ocrStatus="completed"
  ↓
App updates instantly
  ↓
Spinner disappears, VAT breakdown shown ✅
```

---

## ⚠️ Important Notes

1. **Migration er critical** - Don't skip database migration!
2. **Test offline mode** - App should work without network
3. **OCR can fail** - Always save invoice first, OCR is secondary
4. **Firestore listener costs** - Monitor usage (should be ~1 read/invoice update)
5. **Merge strategy** - Remote data always wins over local

---

## 🚀 Next Steps

1. Add database migration (version 2 → 3)
2. Add observeInvoicesFromFirestore()
3. Add triggerOcrProcessing()
4. Update UI with processing indicator
5. Test thoroughly!

**Þegar þetta er tilbúið: App og Dashboard vinna saman í rauntíma! 🎉**
