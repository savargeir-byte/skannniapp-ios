# App ↔️ Dashboard Integration Greining

## 📱 APP SIDE (Android - Kotlin)

### Firebase Firestore Path Structure
```kotlin
// InvoiceRepository.kt - CURRENT IMPLEMENTATION
val userPath = "users/$userId"
val invoicesPath = "$userPath/invoices"

// Saving invoice:
firestore.collection("users")
    .document(userId)
    .collection("invoices")
    .document(invoiceId)
    .set(invoiceData)
```

### Data Model (App writes):
```kotlin
data class Invoice(
    val id: String,
    val invoiceNumber: String?,
    val vendor: String?,
    val amount: Double?,
    val vat24: Double?,
    val vat11: Double?,
    val date: String?,
    val imagePath: String,  // gs://bucket/invoices/{userId}/{filename}.jpg
    val companyId: String?,
    val timestamps: Map<String, Any>
)
```

### Key App Files:
- `InvoiceRepository.kt` - Firestore write operations
- `Invoice.kt` - Data model
- `MainActivity.kt` - OCR processing & save trigger
- `IcelandicInvoiceParser.kt` - OCR text parsing

---

## 🌐 DASHBOARD SIDE (React - JavaScript)

### Firebase Firestore Read Path
```javascript
// Dashboard.js - CURRENT IMPLEMENTATION
const q = query(
  collection(db, `users/${uid}/invoices`),
  orderBy('timestamps.createdAt', 'desc')
);

// Real-time listener:
onSnapshot(q, (snapshot) => {
  const invoiceData = [];
  snapshot.forEach((doc) => {
    invoiceData.push({
      id: doc.id,
      ...doc.data()
    });
  });
  setInvoices(invoiceData);
});
```

### Data Model (Dashboard reads):
```javascript
// Expected Invoice Structure:
{
  id: "290076a9-5ebd-4769-8c0d-8e7f070238bd",
  invoiceNumber: "S502100370",
  vendor: "Sýn",
  amount: 242581,
  vat24: 58219.44,
  date: "2024-10-22",
  imagePath: "gs://iceveflausnir.firebasestorage.app/invoices/{userId}/{filename}.jpg",
  companyId: "company-xyz",
  timestamps: {
    createdAt: Timestamp,
    uploadedAt: Timestamp
  },
  _hasErrors: false,
  _hasWarnings: false
}
```

### Key Dashboard Files:
- `Dashboard.js` - Main invoice list viewer
- `EditInvoiceDialog.js` - Edit invoice dialog
- `InvoiceReviewDialog.js` - AI validation review
- `exportUtils.js` - Excel/VSK export
- `CompanyManager.js` - Multi-company management

---

## 🔄 DATA FLOW

### 1️⃣ App Scans Invoice
```
User scans receipt
  ↓
ML Kit OCR extracts text
  ↓
IcelandicInvoiceParser parses fields
  ↓
Image uploads to Firebase Storage
  → Path: gs://bucket/invoices/{userId}/{uuid}.jpg
  ↓
InvoiceRepository.saveInvoice()
  ↓
Firestore: users/{userId}/invoices/{invoiceId}
```

### 2️⃣ Dashboard Shows Invoice
```
Dashboard.js loads
  ↓
onAuthStateChanged() detects user
  ↓
setupRealtimeListener(userId, companyId)
  ↓
query(collection(db, `users/${userId}/invoices`))
  ↓
onSnapshot() real-time updates
  ↓
Filters by companyId (if user has one)
  ↓
Displays in invoice table
```

### 3️⃣ User Edits Invoice (Dashboard)
```
User clicks "Edit" button
  ↓
EditInvoiceDialog opens
  ↓
User modifies fields
  ↓
updateDoc(doc(db, `users/${userId}/invoices`, invoiceId), changes)
  ↓
App sees updated data on next sync
```

---

## ✅ CURRENT WORKING STATE

### What's Working:
- ✅ App uploads images to `invoices/{userId}/` path
- ✅ App saves to Firestore `users/{userId}/invoices/`
- ✅ Dashboard reads from same path
- ✅ Real-time sync works
- ✅ Company filtering works
- ✅ Image path format matches: `gs://bucket/invoices/{userId}/{filename}.jpg`

### Recent Fixes (Oct 25, 2025):
1. ✅ Fixed OCR text.split("\n") bug - amounts parse correctly
2. ✅ Fixed Firebase Storage path - changed from `users/{userId}/invoices/` to `invoices/{userId}/`
3. ✅ Fixed sync queue - items no longer stuck
4. ✅ Improved SyncStatusIndicator - waits for actual completion

---

## 🔍 CODE REVIEW CHECKLIST

### App Side Review Points:

#### InvoiceRepository.kt
- [ ] Check `saveInvoice()` includes all required fields
- [ ] Verify timestamp format matches dashboard expectations
- [ ] Confirm `imagePath` uses gs:// format
- [ ] Check error handling for Firestore writes
- [ ] Verify offline-first sync queue works

#### IcelandicInvoiceParser.kt
- [ ] Verify invoice number regex patterns
- [ ] Check amount parsing (handles Icelandic number format)
- [ ] Confirm VAT calculation logic
- [ ] Verify date parsing handles multiple formats

#### Invoice.kt (Data Model)
- [ ] Check all fields match dashboard expectations
- [ ] Verify nullable fields are handled
- [ ] Confirm timestamps structure matches

### Dashboard Side Review Points:

#### Dashboard.js
- [ ] Verify query path matches app write path
- [ ] Check companyId filtering logic
- [ ] Confirm real-time listener cleanup
- [ ] Verify error handling for missing fields
- [ ] Check invoice table displays all fields correctly

#### EditInvoiceDialog.js
- [ ] Verify field validation
- [ ] Check update operation includes all modified fields
- [ ] Confirm changes sync back to app

#### InvoiceReviewDialog.js
- [ ] Check AI validation displays correctly
- [ ] Verify error/warning detection logic
- [ ] Confirm manual override capabilities

---

## 🐛 KNOWN ISSUES TO INVESTIGATE

### 1. AI OCR Parser Issue (App)
**Status:** ❌ Not working
**File:** `AiOcrProcessor.kt`
**Error:** `Could not find content or text field in response`
**Log:**
```
10-25 08:51:06 W AiOcrProcessor: Could not find content or text field in response
10-25 08:51:06 D AiOcrProcessor: OpenAI returned text length: 0
```

**Impact:** AI-enhanced OCR not providing results (ML Kit OCR works)

**Investigation needed:**
- Check OpenAI API response parsing
- Verify JSON field extraction
- Review API key validity
- Check quota/rate limits

### 2. App Check Token Warnings
**Status:** ⚠️ Warning (non-blocking)
**Log:**
```
W StorageUtil: Error getting App Check token; using placeholder token instead. 
Error: com.google.firebase.FirebaseException: Too many attempts.
```

**Impact:** Minor - uploads still work but security reduced

**Investigation needed:**
- Review Firebase App Check configuration
- Check token refresh logic
- Verify debug tokens setup

---

## 📊 FIELD MAPPING

| App Field (Kotlin) | Dashboard Field (JS) | Type | Required | Notes |
|-------------------|---------------------|------|----------|-------|
| `id` | `id` | String | ✅ | Document ID |
| `invoiceNumber` | `invoiceNumber` | String? | ⚠️ | Nullable |
| `vendor` | `vendor` | String? | ⚠️ | Also checks `Vendor`, `title` |
| `amount` | `amount` | Double? | ⚠️ | Total with VAT |
| `vat24` | `vat24` | Double? | ❌ | 24% VAT component |
| `vat11` | `vat11` | Double? | ❌ | 11% VAT component |
| `date` | `date` | String? | ⚠️ | ISO format or parseable |
| `imagePath` | `imagePath` | String | ✅ | gs:// format |
| `companyId` | `companyId` | String? | ❌ | For multi-company |
| `timestamps.createdAt` | `timestamps.createdAt` | Timestamp | ✅ | Firestore Timestamp |
| `timestamps.uploadedAt` | `timestamps.uploadedAt` | Timestamp | ⚠️ | May differ from createdAt |
| - | `_hasErrors` | Boolean | ❌ | Dashboard computed |
| - | `_hasWarnings` | Boolean | ❌ | Dashboard computed |

---

## 🔧 IMPROVEMENT OPPORTUNITIES

### App Improvements:
1. **Add field validation before Firestore write**
   - Ensure required fields not null
   - Validate amount > 0
   - Check date format

2. **Enhanced error reporting**
   - Add structured error logs
   - Report parsing confidence scores
   - Flag low-confidence fields

3. **Sync status improvements**
   - Show detailed sync progress
   - Report specific field sync errors
   - Allow manual field override

### Dashboard Improvements:
1. **Better null handling**
   - Display placeholders for missing fields
   - Allow editing null fields
   - Validate before save

2. **Image viewing**
   - Add Firebase Storage integration
   - Display invoice images in modal
   - Allow image zoom/rotation

3. **Batch operations**
   - Multi-select invoices
   - Bulk edit common fields
   - Batch export to Excel

---

## 🧪 TESTING CHECKLIST

### Integration Tests Needed:

#### App → Dashboard Flow:
- [ ] Scan invoice in app
- [ ] Verify appears in dashboard within 5 seconds
- [ ] Check all fields populated correctly
- [ ] Verify image accessible from dashboard

#### Dashboard → App Flow:
- [ ] Edit invoice in dashboard
- [ ] Check app reflects changes on next sync
- [ ] Verify image not corrupted
- [ ] Test null field handling

#### Error Scenarios:
- [ ] Network offline during scan
- [ ] Firestore permission denied
- [ ] Storage upload failure
- [ ] Invalid data format
- [ ] Missing required fields

---

## 📝 NEXT STEPS

### Immediate Actions:
1. ✅ Document current state (this file)
2. 🔲 Fix AI OCR parser issue in `AiOcrProcessor.kt`
3. 🔲 Review field validation in both app and dashboard
4. 🔲 Add integration tests
5. 🔲 Configure Firebase App Check properly

### Future Enhancements:
- Add webhook for accountant notifications
- Implement audit log for edits
- Add invoice duplication detection
- Create reconciliation report
- Build mobile dashboard view

---

## 🔗 Related Documentation

- [Firebase Setup Guide](../Skanni_dasboard/skanni-dashboard/FIREBASE_SETUP.md)
- [Firestore Structure](../Skanni_dasboard/skanni-dashboard/FIRESTORE_STRUCTURE.md)
- [Mobile App Integration](../Skanni_dasboard/skanni-dashboard/MOBILE_APP_INTEGRATION_GUIDE.md)
- [Storage Rules](../Skanni_dasboard/skanni-dashboard/storage.rules)
- [Firestore Rules](../Skanni_dasboard/skanni-dashboard/firestore.rules)

---

**Last Updated:** October 25, 2025  
**Status:** ✅ Basic integration working, ⚠️ AI OCR needs fix, 🔧 Improvements identified
