# 🔥 FIREBASE CONSOLE - NÁKVÆMAR LEIÐBEININGAR

## 🚨 **ÁÐUR EN ÞÚ BYRJAR:**
- Gakktu úr skugga um að þú sért með **admin aðgang** að Firebase project
- Hafðu **Chrome eða Firefox** opinn
- Settu 30-45 mínútur til hliðar

---

## 📱 **SKREF 1: OPNA FIREBASE CONSOLE**

1. **Opnaðu vafra** og farðu á: https://console.firebase.google.com
2. **Skráðu þig inn** með Google account (sama og appið þitt)
3. **Veldu project:** `iceveflausnir` 
   - Ef þú sérð ekki project-ið, athugaðu hvort þú sért með rétta Google account
4. **Þú ættir að sjá project dashboard** með app icons

---

## 🗄️ **SKREF 2: OPNA FIRESTORE DATABASE**

1. **Í vinstri sidebar,** smelltu á **"Firestore Database"**
2. **Ef þú sérð "Get started" takka:**
   - Smelltu á hann
   - Veldu **"Start in production mode"**
   - Veldu **region:** `europe-west1` (eða næsta við Ísland)
   - Smelltu **"Enable"**
3. **Ef þú sérð nú þegar database,** þá er þetta tilbúið

---

## 📁 **SKREF 3: BÚA TIL ROOT COLLECTION**

### **3.1 Byrja nýja collection:**
1. **Smelltu á:** **"Start collection"** (stór takki efst)
2. **Collection ID:** Skrifaðu nákvæmlega: `learningData`
3. **Smelltu:** **"Next"**

### **3.2 Búa til fyrsta document:**
1. **Document ID:** Skrifaðu: `metadata`
2. **Bættu við field:** Smelltu **"Add field"**
   - **Field name:** `version`
   - **Field type:** Veldu **"string"**
   - **Field value:** Skrifaðu: `1.0`

3. **Bættu við öðru field:** Smelltu **"Add field"** aftur
   - **Field name:** `lastUpdated`
   - **Field type:** Veldu **"timestamp"**
   - **Field value:** Smelltu á **klukku íkonið** og veldu núverandi tíma

4. **Bættu við þriðja field:**
   - **Field name:** `totalCorrections`
   - **Field type:** Veldu **"number"**
   - **Field value:** Skrifaðu: `0`

5. **Smelltu:** **"Save"**

---

## 🧠 **SKREF 4: BÚA TIL OCR LEARNING PATTERNS**

### **4.1 Opna metadata document:**
1. **Smelltu á `metadata` document** sem þú varst að búa til
2. **Þú ættir að sjá document details**

### **4.2 Búa til subcollection:**
1. **Smelltu á:** **"Start collection"** (undir document content)
2. **Collection ID:** Skrifaðu: `ocrLearningPatterns`
3. **Smelltu:** **"Next"**

### **4.3 General OCR Learning Patterns:**

**DÆMI 1: Character Substitution Learning**
1. **Document ID:** `character_substitutions`
2. **Bættu við fields:**
   - `errorPattern` (string): `6` 
   - `correctPattern` (string): `ó`
   - `context` (string): `icelandic_text`
   - `examples` (array): `["B6NUS->Bónus", "Kr6nan->Krónan", "Nett6->Nettó"]`
   - `confidence` (number): `0.94`
   - `frequency` (number): `127`
   - `lastSeen` (timestamp): [núverandi tími]
3. **Smelltu:** **"Save"**

**DÆMI 2: Number Pattern Learning**
1. **Document ID:** `number_patterns`
2. **Bæta við fields:**
   - `errorPattern` (string): `0`
   - `correctPattern` (string): `O`
   - `context` (string): `text_in_numbers`
   - `examples` (array): `["B0NUS->BONUS", "G0SSI->GOSSI", "PR0FI->PROFI"]`
   - `confidence` (number): `0.88`
   - `frequency` (number): `89`
   - `lastSeen` (timestamp): [núverandi tími]

**DÆMI 3: Space Pattern Learning**
1. **Document ID:** `space_patterns`
2. **Bæta við fields:**
   - `errorPattern` (string): `space_separation`
   - `correctPattern` (string): `combined_words`
   - `context` (string): `company_names`
   - `examples` (array): `["HAG KAUP->Hagkaup", "ICE LAND->Iceland", "KR O NAN->Krónan"]`
   - `confidence` (number): `0.91`
   - `frequency` (number): `67`

---

## 🔢 **SKREF 5: BÚA TIL AMOUNT READING PATTERNS**

### **5.1 Fara til baka í metadata:**
1. **Smelltu á:** **"learningData"** í breadcrumb efst
2. **Smelltu á:** **"metadata"** document

### **5.2 Búa til nýja subcollection:**
1. **Smelltu:** **"Start collection"**
2. **Collection ID:** `amountPatterns`
3. **Document ID:** `total_amount_patterns`
4. **Bættu við fields:**
   - `pattern` (string): `total_detection`
   - `keywords` (array): `["samtals", "alls", "total", "sum", "heildar", "til greiðslu"]`
   - `numberFormats` (array): `["1.234", "1,234", "1234", "1.234,56"]`
   - `successRate` (number): `0.89`
   - `improvements` (array): `["detect_thousands_separator", "ignore_discount_lines", "context_validation"]`
   - `lastUpdated` (timestamp): [núverandi tími]
5. **Smelltu:** **"Save"**

**BÆTA VIÐ FLEIRI AMOUNT PATTERNS:**

**Document ID:** `currency_detection`
- `pattern` (string): `currency_symbols`
- `keywords` (array): `["kr", "ISK", "DKK", "EUR", "USD"]`
- `successRate` (number): `0.96`

**Document ID:** `decimal_patterns`  
- `pattern` (string): `decimal_handling`
- `formats` (array): `["1234.56", "1234,56", "1.234,56", "1,234.56"]`
- `rules` (array): `["last_separator_is_decimal", "thousands_before_decimal"]`

---

## � **SKREF 6: BÚA TIL TEXT STRUCTURE LEARNING**

### **6.1 Þriðja subcollection:**
1. **Í metadata document, smelltu:** **"Start collection"**
2. **Collection ID:** `textStructureLearning`
3. **Document ID:** `receipt_layout_patterns`
4. **Bættu við fields:**
   - `layoutType` (string): `icelandic_receipt`
   - `headerPatterns` (array): `["company_name_first_line", "address_second_line", "phone_third_line"]`
   - `amountLocation` (string): `bottom_section`
   - `dateFormats` (array): `["dd.mm.yyyy", "dd/mm/yyyy", "dd-mm-yyyy"]`
   - `confidence` (number): `0.87`
   - `improvements` (array): `["skip_header_for_amounts", "focus_bottom_for_totals", "validate_date_context"]`
5. **Smelltu:** **"Save"**

**BÆTA VIÐ FLEIRI STRUCTURE PATTERNS:**

**Document ID:** `line_classification`
- `lineTypes` (array): `["header", "item", "total", "payment", "footer"]`
- `patterns` (object): `{"total": ["samtals", "alls"], "item": ["x[number]", "stk"]}`

**Document ID:** `context_validation`
- `validationRules` (array): `["amount_near_total_keyword", "reasonable_amount_range", "currency_symbol_present"]`

---

## 📊 **SKREF 7: PERFORMANCE METRICS**

### **7.1 Fjórða subcollection:**
1. **Í metadata document, smelltu:** **"Start collection"**
2. **Collection ID:** `performanceMetrics`
3. **Document ID:** `daily_stats`
4. **Bættu við fields:**
   - `date` (string): `2025-10-20`
   - `totalScans` (number): `234`
   - `successfulParses` (number): `198`
   - `userCorrections` (number): `36`
   - `averageConfidence` (number): `0.847`
5. **Smelltu:** **"Save"**

---

## 🔐 **SKREF 8: UPPFÆRA FIRESTORE RULES**

### **8.1 Opna Rules:**
1. **Í vinstri sidebar, smelltu:** **"Firestore Database"**
2. **Smelltu á:** **"Rules" tab** (efst við hliðina á "Data")

### **8.2 Finna núverandi rules:**
Þú ættir að sjá eitthvað svipað og:
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
      // ... fleiri rules
    }
  }
}
```

### **8.3 Bæta við learning rules:**
1. **FYRIR ÞANN `}` sem lokar `match /databases/{database}/documents {`**
2. **Bættu við þessum línum NÁKVÆMLEGA:**

```javascript
   // Learning data rules - ADD THIS BEFORE THE FINAL }
    match /learningData/{document} {
      allow read: if request.auth != null;
      allow write: if request.auth != null && 
        request.resource.data.keys().hasAll(['lastSeen']) &&
        request.resource.data.lastSeen is timestamp;
    }
    
    match /learningData/{document}/{subcollection}/{subdoc} {
      allow read: if request.auth != null;
      allow create, update: if request.auth != null; 
    }
```

### **8.4 Publish rules:**
1. **Smelltu:** **"Publish"** (takki efst til hægri)
2. **Bíddu eftir confirmation** "Rules published successfully"

---

## 📈 **SKREF 9: INDEXES (SKIP ÞETTA - EKKI NAUÐSYNLEGT!)**

🚫 **SKIP ÞETTA SKREF** - Indexes eru bara fyrir performance optimization þegar þú ert með þúsundir users. 

**Þú getur bætt við indexes síðar ef þörf er á.**

---

## ✅ **SKREF 10: VERIFY SETUP**

### **10.1 Athuga structure:**
1. **Farðu í Data tab í Firestore**
2. **Þú ættir að sjá:**
   ```
   📁 learningData
     📄 metadata
       📁 ocrLearningPatterns
         📄 character_substitutions
         📄 number_patterns
         📄 space_patterns
       📁 amountPatterns  
         📄 total_amount_patterns
         📄 currency_detection
         📄 decimal_patterns
       📁 textStructureLearning
         📄 receipt_layout_patterns
         � line_classification
         📄 context_validation
       📁 performanceMetrics
         📄 daily_stats
   ```

### **10.2 Test read access:**
1. **Smelltu á einhvern document**
2. **Þú ættir að geta opnað og séð data**

---

## 🎯 **ÞEGAR ÞÚ ERT BÚINN:**

**Þú hefur núna Firebase structure tilbúið fyrir intelligent learning!**

**Næstu skref:**
1. ✅ **Firebase setup complete** (þessi guide)
2. 🔄 **App code implementation** (UserFeedbackManager)
3. 🔄 **Connect app to learning data**
4. 🔄 **Test central learning**

---

## 🆘 **EF EITTHVAÐ FER ÚRSKEIÐIS:**

### **Algeng vandamál:**
- **"Permission denied"** → Athugaðu að þú sért með admin aðgang
- **"Collection not found"** → Gakktu úr skugga um að þú hafir spelled collection names rétt
- **Rules error** → Copy-paste-aðu rules nákvæmlega eins og sýnt

### **Hvar á að leita hjálpar:**
1. **Firebase Console error messages** (oftast mjög góðar)
2. **Rules simulator** (í Rules tab)
3. **Spyrðu mig ef eitthvað virkar ekki!**

**TILBÚINN! 🚀 Segðu mér þegar þú ert búinn með Firebase setup!**