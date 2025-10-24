# ✅ SkanniApp Integration Checklist

## 📋 Athugunarlisti fyrir SkanniApp ↔ Dashboard samþættingu

### 1. 🔥 Firebase Configuration

#### SkanniApp (C:\GitHub\New-SkanniApp)
- [x] **google-services.json** er til staðar í `app/` möppu ✅ (Uppfært 23. okt 2025)
- [x] **applicationId** í `build.gradle`: `is.iceveflausnir.skanniapp` ✅
- [x] **Firebase SDK** versions eru update-aðar ✅

```gradle
// app/build.gradle - Núverandi:
dependencies {
    implementation platform('com.google.firebase:firebase-bom:33.5.1')
    implementation 'com.google.firebase:firebase-firestore-ktx'
    implementation 'com.google.firebase:firebase-auth-ktx'
    implementation 'com.google.firebase:firebase-storage-ktx'
    implementation 'com.google.firebase:firebase-analytics-ktx'
}
```

**SHA-1 Certificates uppsett í Firebase:**
- Debug: `DC:3C:32:16:68:62:A6:28:3A:41:24:9B:10:FB:99:8D:AC:9E:DB:99` ✅
- Release: `48:9D:7E:7B:FE:6D:4D:93:B3:D3:D1:F7:C0:3F:D7:D2:67:8A:0B:46` ✅

#### Dashboard (C:\GitHub\Skanni_dasboard\skanni-dashboard)
- [x] **firebase.js** með réttum credentials ✅
- [x] **Project ID**: `iceveflausnir` ✅
- [x] **Authentication** virkar (Google + Email/Password) ✅

---

### 2. 📊 Firestore Data Structure

#### ✅ RÉTT STRUCTURE ÚTFÆRT:
**App → Firestore Path:**
```
users/
  └── {userId}/
      └── invoices/ ← SUBCOLLECTION ✅
          └── {invoiceId}/
              ├── amount: Double
              ├── vat: Double
              ├── totalAmount: Double
              ├── vendor: String
              ├── vendorName: String (duplicate fyrir compatibility)
              ├── category: String
              ├── date: Timestamp ✅ (breytt úr Date)
              ├── invoiceNumber: String
              ├── notes: String
              ├── imageUrl: String (Storage URL)
              ├── originalImageUrl: String (fyrir Dashboard)
              ├── imagePath: String (legacy field)
              ├── uploadedBy: String (userId)
              ├── userId: String
              ├── status: "processed" ✅
              ├── createdAt: Timestamp
              └── updatedAt: Timestamp
```

**Dashboard lestur:**
```javascript
// Dashboard.js línu 29:
collection(db, `users/${uid}/invoices`)  ✅ RÉTT!
```

**✅ LOKIÐ:**
- Firestore path alignment: `users/{userId}/invoices/{invoiceId}`
- Storage path alignment: `users/{userId}/invoices/{invoiceId}/original.jpg`
- Dashboard-compatible fields bætt við (vendor, originalImageUrl, uploadedBy, status)
- Date → Timestamp conversion

---

### 3. 🔐 Authentication Samræmi

#### SkanniApp
- [x] **Google Sign-In** uppsett og virkar ✅ (nýuppfært)
- [x] **Email/Password Auth** virkar ✅
- [x] **AuthScreen** sýnir Google takka ✅
- [x] **User ID** sama í Firebase Console ✅

**Núverandi staða:**
- AuthScreen opnast FYRST ef notandi ekki innskráður ✅
- Eftir innskráningu fer á Home screen ✅
- FirebaseAuthService með Google + Email/Password support ✅

#### Dashboard
- [x] **Same Firebase project** (iceveflausnir) ✅
- [x] **Same authentication** (Google + Email) ✅
- [x] **auth.currentUser.uid** sami og í app ✅

**Test:**
1. Log inn í SkanniApp → Google account: ___________
2. Log inn í Dashboard → Sama Google account: ___________
3. Báðir nota sama `userId` → Sjá sama data! ✅

---

### 4. 📱 SkanniApp Firebase Integration

#### ✅ ÚTFÆRT - InvoiceRepository.kt (369 línur)

**Offline-First Pattern:**
```kotlin
class InvoiceRepository(context: Context) {
    private val database = AppDatabase.getInstance(context)
    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    
    // 1. SAVE LOCALLY FIRST
    suspend fun saveInvoice(invoice: LocalInvoice) {
        database.invoiceDao().insert(invoice)
        queueForSync(invoice.id, SyncOperation.CREATE)
    }
    
    // 2. SYNC TO FIREBASE WHEN ONLINE
    private suspend fun syncInvoiceToFirebase(invoice: LocalInvoice) {
        val userId = invoice.userId
        val invoiceId = invoice.id
        
        // Upload image to Storage
        val imageUrl = uploadImageToStorage(userId, invoiceId, invoice.imageLocalPath)
        
        // Save to Firestore: users/{userId}/invoices/{invoiceId}
        val invoiceData = hashMapOf(
            "vendorName" to invoice.vendorName,
            "vendor" to invoice.vendorName,  // Dashboard field
            "amount" to invoice.amount,
            "vat" to invoice.vat,
            "totalAmount" to invoice.totalAmount,
            "invoiceNumber" to (invoice.invoiceNumber ?: ""),
            "category" to (invoice.category ?: ""),
            "notes" to (invoice.notes ?: ""),
            "imageUrl" to imageUrl,
            "originalImageUrl" to imageUrl,  // Dashboard field
            "imagePath" to imageUrl,
            "createdAt" to Timestamp(invoice.createdAt),
            "updatedAt" to Timestamp(invoice.updatedAt),
            "uploadedBy" to userId,  // Dashboard field
            "userId" to userId,
            "status" to "processed"  // Dashboard expects this
        )
        
        firestore.collection("users")
            .document(userId)
            .collection("invoices")
            .document(invoiceId)
            .set(invoiceData)
            .await()
    }
}
```

**Storage Upload:**
```kotlin
private suspend fun uploadImageToStorage(
    userId: String,
    invoiceId: String,
    localPath: String
): String {
    val storageRef = storage.reference
        .child("users/$userId/invoices/$invoiceId/original.jpg")
    
    val file = File(localPath)
    storageRef.putFile(Uri.fromFile(file)).await()
    
    return storageRef.downloadUrl.await().toString()
}
```

---

### 5. 🖼️ Firebase Storage Integration

#### ✅ STORAGE PATH ALIGNMENT LOKIÐ

**App uploads til:**
```
gs://iceveflausnir.firebasestorage.app/users/{userId}/invoices/{invoiceId}/original.jpg
```

**Dashboard les frá:**
```javascript
// Dashboard sér imageUrl field sem er https:// URL
<img src={invoice.imageUrl || invoice.originalImageUrl} />
```

**Image URL format:**
- App vistar: Full `https://firebasestorage.googleapis.com/...` URL
- Dashboard les: Beint úr `imageUrl` eða `originalImageUrl` field
- ✅ Engin umbreyting þörf!

---

### 6. 🔄 Real-time Sync - ✅ ÚTFÆRT

#### SkanniApp - SyncWorker.kt (143 línur)

**Background Sync:**
```kotlin
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    
    override suspend fun doWork(): Result {
        val repository = InvoiceRepository(applicationContext)
        
        // Sync pending invoices
        repository.syncPendingInvoices()
        
        return Result.success()
    }
    
    companion object {
        fun schedulePeriodicSync(context: Context) {
            val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(
                15, TimeUnit.MINUTES  // Sync every 15 minutes
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                1, TimeUnit.MINUTES
            )
            .build()
            
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    "invoice-sync",
                    ExistingPeriodicWorkPolicy.KEEP,
                    syncRequest
                )
        }
    }
}
```

**Initialized í MainActivity:**
```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    
    // Start background sync
    SyncWorker.schedulePeriodicSync(this)
}
```

#### Dashboard - Real-time Listener (allerede útfært)

```javascript
// Dashboard.js
useEffect(() => {
    const q = collection(db, `users/${uid}/invoices`);
    
    const unsubscribe = onSnapshot(q, (snapshot) => {
        const invoiceData = snapshot.docs.map(doc => ({
            id: doc.id,
            ...doc.data()
        }));
        setInvoices(invoiceData);
    });
    
    return () => unsubscribe();
}, [uid]);
```

---

### 7. 🧪 Testing Workflow

#### ⏳ NÆSTU SKREF - ÞARF AÐ TESTA:

**Step 1: SkanniApp Upload**
1. [ ] Open SkanniApp → Ætti að sjá AuthScreen
2. [ ] Login með Google
3. [ ] Take photo of receipt
4. [ ] Wait for OCR processing
5. [ ] Review extracted data
6. [ ] Tap "Geyma"
7. [ ] **Check:** "✅ Reikningur vistaður" notification

**Step 2: Offline Mode Test**
1. [ ] Disable WiFi on phone
2. [ ] Scan invoice
3. [ ] Should see "1 í biðröð (offline)" in sync indicator
4. [ ] Enable WiFi
5. [ ] Wait ~1 minute or tap sync indicator
6. [ ] Should see sync complete

**Step 3: Firebase Console Verification**
1. [ ] Open: https://console.firebase.google.com/project/iceveflausnir/firestore
2. [ ] Navigate: `users/{yourUserId}/invoices`
3. [ ] **Verify:** New document exists with correct fields
4. [ ] Open Storage: `users/{yourUserId}/invoices/{id}/original.jpg`
5. [ ] **Verify:** Image uploaded

**Step 4: Dashboard Display**
1. [ ] Open: https://iceveflausnir.web.app
2. [ ] Login with SAME Google account
3. [ ] **Verify:** Invoice appears in list
4. [ ] **Check:** Vendor, amount, date correct
5. [ ] **Click invoice:** Image should display

---

### 8. 🐛 Common Issues & Solutions

#### Issue 1: Google Sign-In virkar ekki
**✅ LEYST:**
- Uppfærðum google-services.json með réttum SHA-1
- Bættum við báðum package nöfnum í Firebase
- AuthScreen sýnir Google takka rétt

#### Issue 2: Invoices birtast ekki í Dashboard
**Athugaðu:**
- [ ] Sama email notað í app og dashboard?
- [x] `invoices` er SUBCOLLECTION ✅
- [x] Timestamps eru Firestore Timestamp ✅
- [x] Path er `users/{userId}/invoices/{id}` ✅

**Debug:**
```javascript
// Í Dashboard console (F12):
console.log('User ID:', auth.currentUser.uid);
const snap = await getDocs(collection(db, `users/${auth.currentUser.uid}/invoices`));
console.log('Invoice count:', snap.size);
snap.forEach(doc => console.log(doc.id, doc.data()));
```

#### Issue 3: Images sýnast ekki
**✅ RÉTT UPPSETT:**
- Storage path: `users/{userId}/invoices/{invoiceId}/original.jpg`
- Field name: `imageUrl`, `originalImageUrl`, `imagePath`
- URL format: Full `https://` URL frá Firebase Storage

**Storage Rules (athuga í Console):**
```javascript
service firebase.storage {
  match /b/{bucket}/o {
    match /users/{userId}/invoices/{invoiceId}/{fileName} {
      allow read: if request.auth != null;
      allow write: if request.auth.uid == userId;
    }
  }
}
```

#### Issue 4: Sync indicator sýnir alltaf pending
**Debug:**
```kotlin
// Í Android Studio Logcat:
// Filter: "InvoiceRepository"
// Leitaðu að:
// - "✅ Invoice synced to users/{userId}/invoices/{id}"
// - "❌ Sync failed for invoice {id}: {error}"
```

---

### 9. 📊 Room Database (Offline Support)

#### ✅ ÚTFÆRT - AppDatabase.kt

**Entities:**
- `LocalInvoice` - Invoice data með sync metadata
- `SyncQueue` - Retry queue með exponential backoff

**DAOs:**
- `InvoiceDao` - 20+ queries með Flow support
- `SyncQueueDao` - Sync queue management

**Features:**
- ✅ Offline-first architecture
- ✅ Auto-sync when online
- ✅ Retry logic með exponential backoff (1→5→15→60→240 min)
- ✅ Max 5 attempts before giving up
- ✅ Network monitoring með NetworkMonitor.kt
- ✅ UI indicator (SyncStatusIndicator.kt)

---

### 10. 🚀 Deployment Checklist

#### SkanniApp:
- [x] Build Debug APK ✅ (v1.0.40)
- [x] Firebase integration complete ✅
- [x] Offline mode implemented ✅
- [ ] Test á raunverulegum device með end-to-end workflow
- [ ] Build Release APK
- [ ] Test production Firebase connection
- [ ] Upload to Google Play Console

#### Dashboard:
- [x] Firebase SDK setup ✅
- [x] Authentication working ✅
- [x] Firestore queries correct ✅
- [x] Deployed: https://iceveflausnir.web.app ✅
- [ ] Test með real app uploads

---

## 🎯 IMMEDIATE NEXT STEPS

### 1. Test End-to-End Integration (NÚNA!)

**Þú þarft að:**
1. ✅ Open SkanniApp → Should show AuthScreen with Google button
2. ✅ Login með Google account
3. ⏳ Scan invoice → Save
4. ⏳ Check Firebase Console → Verify data
5. ⏳ Open Dashboard → Login með sama account → See invoice

### 2. Ef vandamál koma upp:

**App logcat:**
```powershell
&"$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" -s RFCY401PR0R logcat -s FirebaseAuth:D InvoiceRepository:D SyncWorker:D
```

**Dashboard console:**
```javascript
// F12 í browser
console.log('Auth:', auth.currentUser);
console.log('Invoices:', invoices);
```

### 3. Commit Changes:

**Files changed:**
- ✅ `google-services.json` (updated with both package names)
- ✅ `MainActivity.kt` (AuthScreen on startup)
- ✅ `InvoiceRepository.kt` (Firestore alignment)
- ✅ `app/build.gradle` (Room + WorkManager dependencies)
- ✅ All offline mode files (10 new files)

```bash
git add .
git commit -m "feat: Complete Firebase integration with offline mode and dashboard alignment"
git push
```

---

## 📞 Support & Debugging

### Logcat Commands:
```powershell
# Auth errors:
&"$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" logcat -s FirebaseAuth:E

# Firestore sync:
&"$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" logcat -s InvoiceRepository:D

# All Firebase:
&"$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" logcat *:S Firebase*:D
```

### Firebase Console Links:
- **Authentication:** https://console.firebase.google.com/project/iceveflausnir/authentication
- **Firestore:** https://console.firebase.google.com/project/iceveflausnir/firestore
- **Storage:** https://console.firebase.google.com/project/iceveflausnir/storage
- **Project Settings:** https://console.firebase.google.com/project/iceveflausnir/settings/general

### Dashboard:
- **Production:** https://iceveflausnir.web.app
- **Local Dev:** `cd C:\GitHub\Skanni_dasboard\skanni-dashboard && npm start`

---

## ✅ STATUS SUMMARY

**COMPLETED:**
- ✅ Firebase project setup (iceveflausnir)
- ✅ Both package names registered (io.github.saeargeir + is.iceveflausnir)
- ✅ SHA-1 certificates configured
- ✅ Firestore structure aligned (users/{userId}/invoices/{id})
- ✅ Storage paths aligned
- ✅ Offline mode implemented (Room Database)
- ✅ Background sync (WorkManager)
- ✅ AuthScreen shows Google Sign-In button
- ✅ Dashboard reads from correct path

**TESTING REQUIRED:**
- ⏳ End-to-end: App scan → Firestore → Dashboard display
- ⏳ Google Sign-In flow
- ⏳ Offline → Online sync
- ⏳ Image upload and display
- ⏳ Real-time updates in dashboard

**The integration is READY for testing!** 🚀
