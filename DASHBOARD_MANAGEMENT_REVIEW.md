# Dashboard Management Code Review Guide

## 🎯 ÁÆTLUN

Þetta skjal hjálpar þér að skoða og bæta Dashboard management kóðann með því að nota App integration knowledge.

---

## 📋 MANAGEMENT SÍÐUR Í DASHBOARD

### 1. Dashboard.js - Aðal invoice list
**Path:** `C:\GitHub\Skanni_dasboard\skanni-dashboard\src\Dashboard.js`

**Key Functions:**
```javascript
// Real-time data sync
setupRealtimeListener(uid, userCompanyId)

// Data processing
cleanInvoiceData(data)
validateInvoiceData(data)
suggestVATCorrection(data)

// UI state management
useState hooks:
  - invoices
  - selectedMonth
  - sortByDate
  - showErrorsOnly
  - companyName
```

**Code Review Points:**
- [ ] Real-time listener cleanup (memory leaks?)
- [ ] Error handling in snapshot processing
- [ ] VAT calculation accuracy
- [ ] Month filtering performance
- [ ] Company ID filtering logic

---

### 2. EditInvoiceDialog.js - Edit modal
**Path:** `C:\GitHub\Skanni_dasboard\skanni-dashboard\src\EditInvoiceDialog.js`

**Review Checklist:**
- [ ] Field validation before save
- [ ] Handles null/undefined values
- [ ] Updates Firestore correctly
- [ ] Shows save success/error messages
- [ ] Preserves image path on edit

---

### 3. CompanyManager.js - Multi-company admin
**Path:** `C:\GitHub\Skanni_dasboard\skanni-dashboard\src\CompanyManager.js`

**Review Checklist:**
- [ ] Company creation flow
- [ ] User assignment to companies
- [ ] Company ID propagation to invoices
- [ ] Permission checks (admin only?)

---

### 4. InvoiceReviewDialog.js - AI validation
**Path:** `C:\GitHub\Skanni_dasboard\skanni-dashboard\src\InvoiceReviewDialog.js`

**Review Checklist:**
- [ ] Error/warning detection logic
- [ ] Manual override capabilities
- [ ] AI suggestions display
- [ ] Confidence score handling

---

## 🔍 ATRIÐI SEM ÞARF AÐ SKOÐA

### A. Data Consistency

#### App writes these fields:
```kotlin
// From InvoiceRepository.kt
mapOf(
    "id" to invoice.id,
    "invoiceNumber" to invoice.invoiceNumber,
    "vendor" to invoice.vendor,
    "amount" to invoice.amount,
    "vat24" to invoice.vat24,
    "vat11" to invoice.vat11,
    "date" to invoice.date,
    "imagePath" to imagePath,
    "companyId" to invoice.companyId,
    "timestamps" to mapOf(
        "createdAt" to FieldValue.serverTimestamp(),
        "uploadedAt" to FieldValue.serverTimestamp()
    )
)
```

#### Dashboard expects:
```javascript
// From Dashboard.js processedData
{
  id,
  invoiceNumber,
  vendor,        // Also checks: Vendor, title
  amount,
  vat24,
  vat11,
  date,
  imagePath,
  companyId,
  timestamps: {
    createdAt: Timestamp,
    uploadedAt: Timestamp
  },
  // Dashboard computes:
  _hasErrors: boolean,
  _hasWarnings: boolean
}
```

**✅ Action Items:**
1. Verify all app fields exist in dashboard
2. Check null handling for optional fields
3. Ensure timestamp conversion works
4. Test with real scanned invoices

---

### B. Firestore Query Performance

#### Current Dashboard Query:
```javascript
// Dashboard.js line ~42
const q = query(
  collection(db, `users/${uid}/invoices`),
  orderBy('timestamps.createdAt', 'desc')
);
```

**🔍 Performance Review:**
- [ ] Is index created for `timestamps.createdAt`?
- [ ] Does query limit results (pagination)?
- [ ] Filter happens client-side - can we move to server?
- [ ] Company filtering could be in query?

**💡 Optimization Suggestion:**
```javascript
// If user has companyId, filter in query:
const q = query(
  collection(db, `users/${uid}/invoices`),
  where('companyId', '==', userCompanyId),
  orderBy('timestamps.createdAt', 'desc'),
  limit(100)  // Add pagination
);
```

---

### C. VAT Calculation Logic

#### Dashboard VAT Calculation:
```javascript
// Dashboard.js - auto-calculates if missing
if (processedData.vat24 === undefined || processedData.vat24 === null) {
  const amount = processedData.amount || 0;
  const vatRate = processedData.vatRate || processedData.Vat || 0.24;
  
  if (amount > 0) {
    const amountWithoutVAT = amount / (1 + vatRate);
    const vatAmount = amount - amountWithoutVAT;
    
    if (vatRate >= 0.23 && vatRate <= 0.25) {
      processedData.vat24 = vatAmount;
    } else if (vatRate >= 0.10 && vatRate <= 0.12) {
      processedData.vat11 = vatAmount;
    }
  }
}
```

#### App VAT Calculation:
```kotlin
// IcelandicInvoiceParser.kt
// Extracts VAT from OCR text
val vatAmount = extractVATAmount(text)
val vat24 = if (vatRate == 0.24) vatAmount else 0.0
val vat11 = if (vatRate == 0.11) vatAmount else 0.0
```

**⚠️ POTENTIAL MISMATCH:**
- App extracts actual VAT from receipt text
- Dashboard recalculates if missing
- **Risk:** Dashboard overwrites correct app values

**✅ Action:** 
1. Check if dashboard preserves app VAT values
2. Only auto-calculate if BOTH vat24 AND vat11 are null
3. Add flag to indicate "calculated" vs "OCR extracted"

---

### D. Image Path Handling

#### App saves:
```kotlin
val imagePath = "gs://$bucketName/invoices/$userId/$filename"
// Example: gs://iceveflausnir.firebasestorage.app/invoices/{userId}/{uuid}.jpg
```

#### Dashboard should display:
```javascript
// Need to convert gs:// to https:// for display
const imageUrl = await getDownloadURL(ref(storage, invoice.imagePath));
```

**📝 Review Checklist:**
- [ ] Does EditInvoiceDialog preserve imagePath on save?
- [ ] Can users view invoice image in modal?
- [ ] Image loading error handling?
- [ ] Thumbnail vs full image?

---

## 🛠️ CODE REVIEW WORKFLOW

### Step 1: Check Data Flow
```bash
# In app directory:
cd "C:\GitHub\New-SkanniApp - Copy"
grep -r "saveInvoice" app/src/main/java/

# In dashboard directory:
cd "C:\GitHub\Skanni_dasboard\skanni-dashboard"
grep -r "updateDoc" src/
```

### Step 2: Compare Field Names
```bash
# App field names:
cat app/src/main/java/is/iceveflausnir/skanniapp/data/model/Invoice.kt

# Dashboard field usage:
grep -A 5 "invoice\." src/Dashboard.js | head -50
```

### Step 3: Test Integration
1. Scan invoice in app
2. Open dashboard
3. Find scanned invoice
4. Edit fields
5. Check app sees changes

---

## 🔧 SUGGESTED IMPROVEMENTS

### 1. Add Field Validation Helper
**File:** `src/utils/invoiceValidation.js` (NEW)

```javascript
export const validateInvoice = (invoice) => {
  const errors = [];
  const warnings = [];
  
  // Required fields
  if (!invoice.amount || invoice.amount <= 0) {
    errors.push('Amount missing or invalid');
  }
  
  // VAT consistency
  if (invoice.amount && invoice.vat24 && invoice.vat11) {
    const totalVAT = (invoice.vat24 || 0) + (invoice.vat11 || 0);
    const expectedTotal = invoice.amount;
    const amountWithoutVAT = expectedTotal - totalVAT;
    
    if (Math.abs(expectedTotal - (amountWithoutVAT + totalVAT)) > 1) {
      warnings.push('VAT calculation may be incorrect');
    }
  }
  
  // Date validation
  if (invoice.date) {
    const invoiceDate = new Date(invoice.date);
    if (invoiceDate > new Date()) {
      warnings.push('Invoice date is in the future');
    }
  }
  
  return { errors, warnings, isValid: errors.length === 0 };
};
```

### 2. Add Sync Status Indicator
**File:** `src/components/SyncStatus.js` (NEW)

```javascript
import { useEffect, useState } from 'react';
import { doc, onSnapshot } from 'firebase/firestore';
import { db } from '../firebase';

export default function SyncStatus({ invoiceId, userId }) {
  const [lastSync, setLastSync] = useState(null);
  const [isSyncing, setIsSyncing] = useState(false);
  
  useEffect(() => {
    if (!invoiceId || !userId) return;
    
    const unsubscribe = onSnapshot(
      doc(db, `users/${userId}/invoices`, invoiceId),
      (doc) => {
        const data = doc.data();
        if (data?.timestamps?.uploadedAt) {
          setLastSync(data.timestamps.uploadedAt.toDate());
          setIsSyncing(false);
        }
      }
    );
    
    return () => unsubscribe();
  }, [invoiceId, userId]);
  
  return (
    <div style={{ fontSize: '12px', color: '#666' }}>
      {isSyncing ? (
        '🔄 Syncing...'
      ) : lastSync ? (
        `✅ Synced ${formatTimeAgo(lastSync)}`
      ) : (
        '⏳ Waiting for sync'
      )}
    </div>
  );
}
```

### 3. Add Image Viewer Component
**File:** `src/components/InvoiceImageViewer.js` (NEW)

```javascript
import { useState, useEffect } from 'react';
import { getDownloadURL, ref } from 'firebase/storage';
import { storage } from '../firebase';

export default function InvoiceImageViewer({ imagePath }) {
  const [imageUrl, setImageUrl] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  
  useEffect(() => {
    if (!imagePath) return;
    
    const loadImage = async () => {
      try {
        setLoading(true);
        const url = await getDownloadURL(ref(storage, imagePath));
        setImageUrl(url);
        setError(null);
      } catch (err) {
        console.error('Error loading image:', err);
        setError('Failed to load invoice image');
      } finally {
        setLoading(false);
      }
    };
    
    loadImage();
  }, [imagePath]);
  
  if (loading) return <div>Loading image...</div>;
  if (error) return <div style={{ color: 'red' }}>{error}</div>;
  
  return (
    <img 
      src={imageUrl} 
      alt="Invoice" 
      style={{ 
        maxWidth: '100%', 
        height: 'auto',
        border: '1px solid #ddd',
        borderRadius: '8px'
      }} 
    />
  );
}
```

---

## 🧪 TESTING CHECKLIST

### Integration Tests:

#### Test 1: App → Dashboard Data Flow
```
1. ✅ Scan receipt in app (Sýn 242,581 kr)
2. ✅ Check dashboard shows invoice
3. ✅ Verify all fields populated:
   - invoiceNumber: S502100370
   - vendor: Sýn
   - amount: 242581
   - vat24: 58219.44
   - date: 2024-10-22
   - imagePath: gs://...
4. ✅ Image loads in dashboard
5. ✅ Edit vendor name → "Sýn hf."
6. ✅ Save and verify in app
```

#### Test 2: Null Field Handling
```
1. Create invoice with minimal data:
   - amount: 10000
   - imagePath: gs://...
   - (no vendor, no invoice number)
2. Check dashboard handles nulls
3. Edit and add missing fields
4. Verify saves correctly
```

#### Test 3: VAT Calculation
```
1. Invoice with amount but no VAT
2. Dashboard auto-calculates VAT
3. Verify calculation correct
4. Check doesn't overwrite app VAT
```

#### Test 4: Company Filtering
```
1. User with companyId = "company-xyz"
2. Create invoice without companyId
3. Create invoice with companyId = "company-xyz"
4. Create invoice with companyId = "other-company"
5. Verify user only sees:
   - Invoices with matching companyId
   - Invoices without companyId (legacy)
```

---

## 📊 DASHBOARD ARCHITECTURE REVIEW

### Current Structure:
```
Dashboard.js (Main)
  ├─ useState hooks (20+ state variables)
  ├─ useEffect (real-time listener)
  ├─ Helper functions (inline)
  │   ├─ setupRealtimeListener()
  │   ├─ cleanInvoiceData()
  │   ├─ validateInvoiceData()
  │   └─ suggestVATCorrection()
  ├─ Event handlers (inline)
  │   ├─ handleDelete()
  │   ├─ handleSave()
  │   └─ handleSort()
  └─ JSX Render (500+ lines)
```

**🚨 Code Smell Issues:**
1. **Too many useState hooks** - Consider useReducer
2. **Inline helper functions** - Move to utils/
3. **Large render function** - Extract components
4. **Mixed concerns** - Separate data, logic, UI

### Suggested Refactor:
```
src/
  ├─ pages/
  │   └─ Dashboard.js (Main - 150 lines)
  ├─ components/
  │   ├─ InvoiceList.js
  │   ├─ InvoiceCard.js
  │   ├─ MonthSelector.js
  │   ├─ FilterControls.js
  │   └─ InvoiceImageViewer.js
  ├─ hooks/
  │   ├─ useInvoices.js (Real-time data)
  │   ├─ useInvoiceFilters.js (Month/company filters)
  │   └─ useInvoiceActions.js (CRUD operations)
  └─ utils/
      ├─ invoiceValidation.js
      ├─ vatCalculations.js
      └─ dateFormatting.js
```

---

## 🎯 ACTION PLAN

### Priority 1: Fix Data Consistency
- [ ] Review VAT calculation logic
- [ ] Ensure app fields preserved on edit
- [ ] Test with real scanned invoices
- [ ] Add field validation

### Priority 2: Performance
- [ ] Add pagination to invoice list
- [ ] Optimize Firestore queries
- [ ] Add loading states
- [ ] Implement virtual scrolling for large lists

### Priority 3: Code Quality
- [ ] Extract helper functions to utils/
- [ ] Create reusable components
- [ ] Add PropTypes/TypeScript
- [ ] Write unit tests

### Priority 4: User Experience
- [ ] Add image viewer
- [ ] Show sync status
- [ ] Improve error messages
- [ ] Add undo/redo for edits

---

**Next:** Viltu að ég hjálpi þér með eitthvað specific? T.d.:
1. Review EditInvoiceDialog.js kóðann
2. Fix VAT calculation issues
3. Add image viewer component
4. Refactor Dashboard.js
5. Eitthvað annað?
