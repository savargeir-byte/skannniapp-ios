# 🚀 Firebase Central Learning Setup - Step by Step

## 🎯 **MARKMIÐ:**
Setja upp Firebase Firestore collections fyrir miðlægt AI learning þar sem öll devices geta deilt learning patterns og batað saman.

---

## 📋 **SKREF 1: OPNA FIREBASE CONSOLE**

1. **Farðu á:** https://console.firebase.google.com
2. **Veldu:** `iceveflausnir` project (þitt project)
3. **Farðu í:** **Firestore Database** (í vinstri menu)

---

## 📁 **SKREF 2: BÚA TIL LEARNING COLLECTIONS**

### **2.1 Learning Data Root Collection**
1. **Smelltu á:** "Start collection"
2. **Collection ID:** `learningData` 
3. **Document ID:** `metadata`
4. **Add fields:**
   ```json
   version: "1.0"
   lastUpdated: [current timestamp]
   totalCorrections: 0
   activeUsers: 0
   ```
5. **Smelltu:** "Save"

### **2.2 Vendor Corrections Subcollection**
1. **Í `learningData` collection, smelltu á `metadata` document**
2. **Farðu í "Subcollections" tab**
3. **Smelltu:** "Start collection"
4. **Collection ID:** `vendorCorrections`
5. **Document ID:** `bonus_corrections` (example)
6. **Add fields:**
   ```json
   originalOcr: "B6NUS"
   correctedVendor: "Bónus"
   confidenceScore: 0.95
   correctionCount: 23
   lastSeen: [current timestamp]
   isVerified: true
   pattern: "b[06]nus"
   ```

### **2.3 Amount Pattern Corrections**
1. **Sama process, búa til subcollection:**
2. **Collection ID:** `amountPatterns`
3. **Document ID:** `icelandic_totals`
4. **Add fields:**
   ```json
   patternRegex: "samtals\\s*([0-9., ]+)\\s*kr"
   successRate: 0.89
   totalUsages: 456
   lastUpdated: [current timestamp]
   priority: 1
   isActive: true
   description: "Icelandic total amount pattern"
   ```

### **2.4 OCR Error Corrections**
1. **Búa til subcollection:**
2. **Collection ID:** `ocrCorrections`
3. **Document ID:** `character_substitutions`
4. **Add fields:**
   ```json
   errorChar: "6"
   correctChar: "ó"
   context: "vendor_names"
   frequency: 78
   confidence: 0.92
   examples: ["B6NUS->Bónus", "Kr6nan->Krónan"]
   ```

### **2.5 Performance Metrics**
1. **Búa til subcollection:**
2. **Collection ID:** `performanceMetrics`
3. **Document ID:** `daily_stats`
4. **Add fields:**
   ```json
   date: [current date]
   totalScans: 234
   successfulParses: 198
   userCorrections: 36
   averageConfidence: 0.847
   topVendors: ["Bónus", "Nettó", "Krónan"]
   ```

---

## 🔐 **SKREF 3: SETJA UPP FIRESTORE RULES**

1. **Farðu í:** **Firestore Database** → **Rules** tab
2. **Bættu við learning rules við existing rules:**

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    
    // Existing user rules (keep these)
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
      
      match /invoices/{invoiceId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }
    }
    
    // NEW: Learning data rules
    match /learningData/{document} {
      // Anyone authenticated can read learning data
      allow read: if request.auth != null;
      
      // Only authenticated users can contribute corrections
      allow write: if request.auth != null && 
        request.resource.data.keys().hasAll(['correctionCount', 'lastSeen']) &&
        request.resource.data.correctionCount is number &&
        request.resource.data.correctionCount >= 0;
    }
    
    // Learning subcollections
    match /learningData/{document}/{subcollection}/{subdoc} {
      // Read access for all authenticated users
      allow read: if request.auth != null;
      
      // Write access with validation
      allow create: if request.auth != null && 
        validateLearningData(request.resource.data);
      
      allow update: if request.auth != null && 
        validateLearningData(request.resource.data) &&
        // Only allow incrementing counters
        request.resource.data.correctionCount >= resource.data.correctionCount;
    }
  }
  
  // Validation function
  function validateLearningData(data) {
    return data.keys().hasAny(['originalOcr', 'patternRegex', 'errorChar']) &&
           data.confidenceScore is number &&
           data.confidenceScore >= 0.0 &&
           data.confidenceScore <= 1.0;
  }
}
```

3. **Smelltu:** "Publish"

---

## 📊 **SKREF 4: BÚA TIL INDEXES**

1. **Farðu í:** **Firestore Database** → **Indexes** tab
2. **Smelltu:** "Create Index"

### **Index 1: Vendor Corrections**
- **Collection:** `learningData/metadata/vendorCorrections`
- **Fields:**
  - `confidenceScore` - Descending
  - `correctionCount` - Descending
- **Smelltu:** "Create"

### **Index 2: Pattern Performance**
- **Collection:** `learningData/metadata/amountPatterns`
- **Fields:**
  - `successRate` - Descending
  - `priority` - Ascending
- **Smelltu:** "Create"

### **Index 3: OCR Corrections**
- **Collection:** `learningData/metadata/ocrCorrections`
- **Fields:**
  - `frequency` - Descending
  - `confidence` - Descending
- **Smelltu:** "Create"

---

## 🔄 **SKREF 5: TEST DATA SETUP**

### **5.1 Add Sample Learning Data**

**Búa til test vendor corrections:**

1. **Document:** `learningData/metadata/vendorCorrections/bonus_variants`
   ```json
   originalOcr: "B6NUS"
   correctedVendor: "Bónus"
   confidenceScore: 0.95
   correctionCount: 47
   lastSeen: [now]
   variants: ["BONUS", "B0NUS", "BOINUS"]
   ```

2. **Document:** `learningData/metadata/vendorCorrections/netto_variants`
   ```json
   originalOcr: "NETT0"
   correctedVendor: "Nettó"
   confidenceScore: 0.91
   correctionCount: 23
   lastSeen: [now]
   variants: ["NETTO", "NET70", "NEITO"]
   ```

**Add amount patterns:**

3. **Document:** `learningData/metadata/amountPatterns/icelandic_samtals`
   ```json
   patternRegex: "samtals\\s*([0-9., ]+)\\s*kr"
   successRate: 0.89
   totalUsages: 234
   priority: 1
   isActive: true
   ```

---

## ✅ **SKREF 6: VERIFY SETUP**

### **6.1 Test Read Access**
1. **Farðu í Firestore Console**
2. **Navigate til:** `learningData/metadata/vendorCorrections`
3. **Verify:** Þú sérð test data
4. **Check:** Rules leyfa read access

### **6.2 Test Write Access (via code later)**
```kotlin
// Test write í app-inu seinna
firestore.collection("learningData")
    .document("metadata")
    .collection("vendorCorrections")
    .document("test_correction")
    .set(correctionData)
```

---

## 🎯 **NÆSTU SKREF:**

Eftir að þú hefur setup-að Firebase structure:

1. ✅ **Firebase Console setup** (þessi guide)
2. 🔄 **Implement UserFeedbackManager.kt**
3. 🔄 **Create FirebaseLearningService.kt** 
4. 🔄 **Update IcelandicInvoiceParser fyrir dynamic patterns**
5. 🔄 **Add UI fyrir user corrections**

---

## 📝 **VERIFICATION CHECKLIST:**

- [ ] `learningData` collection exists
- [ ] All subcollections created:
  - [ ] `vendorCorrections`
  - [ ] `amountPatterns`
  - [ ] `ocrCorrections`
  - [ ] `performanceMetrics`
- [ ] Firestore rules updated og published
- [ ] Indexes created og active
- [ ] Test data added
- [ ] Read/write access verified

**Þegar þetta er búið eru Firebase foundations tilbúin fyrir intelligent central learning! 🧠🚀**

**Næst:** Implement UserFeedbackManager í app-inu til að nota þessi data!