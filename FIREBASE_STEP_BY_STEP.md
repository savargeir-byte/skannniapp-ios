# 📋 Firebase Setup - Nákvæmar Skref-fyrir-Skref Leiðbeiningar

Þessar leiðbeiningar leiða þig í gegnum **HVERT EITT SKREF** til að setja upp Firebase fyrir SkanniApp.

---

## 🎯 **HLUTI 1: FIREBASE CONSOLE AÐGANGUR**

### Skref 1.1: Opna Firebase Console
1. **Opnaðu vafra** (Chrome, Firefox, Safari, Edge)
2. **Sláðu inn:** `https://console.firebase.google.com`
3. **Ýttu á Enter**
4. **Ef þú ert ekki innskráður:** Smelltu "Sign in" og skráðu þig inn með Google Account

### Skref 1.2: Veldu eða Búðu til Project
1. **Þú sérð lista af projects** (eða "Create a project" ef þú ert nýr)
2. **Ef þú sérð `iceveflausnir` project:** Smelltu á það
3. **Ef ekki:** Smelltu "Create a project" og fylgdu leiðbeiningum

### Skref 1.3: Staðfestu Project Settings
1. **Efst til vinstri** ættir þú að sjá "iceveflausnir" eða þitt project nafn
2. **Ef rétt:** Haltu áfram
3. **Ef ekki:** Smelltu á project nafnið og veldu rétt project

---

## 🔐 **HLUTI 2: AUTHENTICATION UPPSETNING**

### Skref 2.1: Fara í Authentication
1. **Í vinstri hlið** (sidebar), leitaðu að **"Authentication"**
2. **Smelltu á "Authentication"**
3. **Ef þú sérð "Get started" takka:** Smelltu á hann
4. **Ef þú sérð tabs efst:** Þú ert kominn rétt

### Skref 2.2: Opna Sign-in Methods
1. **Efst á síðunni** eru tabs: "Users", "Sign-in method", "Settings", etc.
2. **Smelltu á "Sign-in method" tab**
3. **Þú ættir að sjá lista af sign-in providers**

### Skref 2.3: Virkja Email/Password
1. **Í listanum**, finndu **"Email/Password"** (ætti að vera efst)
2. **Smelltu á "Email/Password" línuna** (ekki bara checkbox)
3. **Popup gluggi opnast**
4. **Í popup:** Smelltu á toggle switch við **"Email/Password"** (efri valkosturinn)
5. **Gakktu úr skugga um að "Email link (passwordless sign-in)" SÉ ÓVIRKUR**
6. **Smelltu "Save"**
7. **Popup lokar og þú sérð "Email/Password" með græna check**

### Skref 2.4: Virkja Google Sign-In (valfrjálst)
1. **Í sama lista**, finndu **"Google"**
2. **Smelltu á "Google" línuna**
3. **Popup opnast**
4. **Smelltu á toggle switch** til að virkja Google sign-in
5. **Í "Project support email" dropdown:** Veldu þinn email
6. **Smelltu "Save"**

### Skref 2.5: Búa til Test User
1. **Smelltu á "Users" tab** (efst á síðunni)
2. **Smelltu "Add user" takka** (blár takki)
3. **Popup opnast með tveimur fields:**
   - **Email:** Skrifaðu `test@iceveflausnir.is`
   - **Password:** Skrifaðu `Test123456`
4. **Smelltu "Add user"**
5. **Þú ættir að sjá nýjan user í listanum**

---

## 📊 **HLUTI 3: FIRESTORE DATABASE UPPSETNING**

### Skref 3.1: Fara í Firestore
1. **Í vinstri sidebar**, finndu **"Firestore Database"**
2. **Smelltu á "Firestore Database"**
3. **Ef þú sérð "Create database" takka:** Smelltu á hann
4. **Ef þú sérð database þegar:** Skiptu að skref 3.3

### Skref 3.2: Búa til Database
1. **Popup spyr "Secure rules for Cloud Firestore"**
2. **Veldu "Start in test mode"** (við munum breyta þessu síðar)
3. **Smelltu "Next"**
4. **Popup spyr um location**
5. **Veldu "europe-west1 (Belgium)"** úr dropdown
6. **Smelltu "Done"**
7. **Bíddu á meðan database er búin til (30-60 sekúndur)**

### Skref 3.3: Staðfesta Database Ready
1. **Þú ættir að sjá Firestore console með "Start collection" takka**
2. **Efst ættir þú að sjá tabs:** "Data", "Rules", "Indexes", etc.
3. **Gakktu úr skugga um að þú sért í "Data" tab**

---

## 👤 **HLUTI 4: BÚA TIL USERS COLLECTION**

### Skref 4.1: Byrja Collection
1. **Í Firestore Data view**, smelltu **"Start collection"**
2. **Popup spyr um "Collection ID"**
3. **Skrifaðu nákvæmlega:** `users`
4. **Smelltu "Next"**

### Skref 4.2: Búa til Test User Document
1. **Popup spyr um "Document ID"**
2. **Skrifaðu:** `test_user_123`
3. **Smelltu ekki "Next" ennþá!**

### Skref 4.3: Bæta við Email Field
1. **Í "Field" box:** Skrifaðu `email`
2. **Í "Type" dropdown:** Veldu `string`
3. **Í "Value" box:** Skrifaðu `test@iceveflausnir.is`
4. **Smelltu "Add field" (græni + takki)**

### Skref 4.4: Bæta við CreatedAt Field
1. **Nýtt field set birtist**
2. **Field:** Skrifaðu `createdAt`
3. **Type:** Veldu `timestamp`
4. **Value:** Smelltu á **klukku ikonið** og veldu **"Now"**
5. **Smelltu "Add field"**

### Skref 4.5: Bæta við LastSync Field
1. **Field:** Skrifaðu `lastSync`
2. **Type:** Veldu `timestamp`
3. **Value:** Smelltu á **klukku ikonið** og veldu **"Now"**
4. **EKKI smella "Add field" aftur**

### Skref 4.6: Vista User Document
1. **Smelltu "Save"** (blár takki)
2. **Popup lokar**
3. **Þú ættir að sjá "users" collection með einu document**

---

## 📄 **HLUTI 5: BÚA TIL INVOICES SUBCOLLECTION**

### Skref 5.1: Opna User Document
1. **Smelltu á "test_user_123" document** sem þú bjóst til
2. **Document detail view opnast**
3. **Þú sérð field-in sem þú bjóst til**

### Skref 5.2: Byrja Subcollection
1. **Í document view**, smelltu **"Start collection"**
2. **Collection ID:** Skrifaðu `invoices`
3. **Smelltu "Next"**

### Skref 5.3: Búa til Test Invoice Document
1. **Document ID:** Skrifaðu `test_invoice_1`
2. **Ekki smella "Next" ennþá!**

### Skref 5.4: Bæta við Amount Field
1. **Field:** `amount`
2. **Type:** `number`
3. **Value:** `2500.50`
4. **Smelltu "Add field"**

### Skref 5.5: Bæta við Category Field
1. **Field:** `category`
2. **Type:** `string`
3. **Value:** `Matur`
4. **Smelltu "Add field"**

### Skref 5.6: Bæta við Date Field
1. **Field:** `date`
2. **Type:** `timestamp`
3. **Value:** Smelltu á klukku og veldu **"Now"**
4. **Smelltu "Add field"**

### Skref 5.7: Bæta við Vendor Field
1. **Field:** `vendor`
2. **Type:** `string`
3. **Value:** `Bónus`
4. **Smelltu "Add field"**

### Skref 5.8: Bæta við ImagePath Field
1. **Field:** `imagePath`
2. **Type:** `string`
3. **Value:** `gs://iceveflausnir.firebasestorage.app/test.jpg`
4. **Smelltu "Add field"**

### Skref 5.9: Bæta við OCR Text Field
1. **Field:** `ocrText`
2. **Type:** `string`
3. **Value:** `Kvittun frá Bónus - Heildarkostnaður: 2.500,50 kr`
4. **Smelltu "Add field"**

### Skref 5.10: Búa til Timestamps Map
1. **Field:** `timestamps`
2. **Type:** `map`
3. **Smelltu á "map" type**
4. **Map editor opnast**

### Skref 5.11: Bæta við CreatedAt í Map
1. **Í map editor:**
2. **Field:** `createdAt`
3. **Type:** `timestamp`
4. **Value:** Smelltu á klukku og veldu **"Now"**
5. **Smelltu "Add" í map editor**

### Skref 5.12: Bæta við UpdatedAt í Map
1. **Ennþá í map editor:**
2. **Field:** `updatedAt`
3. **Type:** `timestamp`
4. **Value:** Smelltu á klukku og veldu **"Now"**
5. **Smelltu "Add"**
6. **Smelltu "Done" til að loka map editor**

### Skref 5.13: Vista Invoice Document
1. **Smelltu "Save"**
2. **Þú ættir að sjá test invoice í invoices subcollection**

---

## 🛡️ **HLUTI 6: SECURITY RULES UPPSETNING**

### Skref 6.1: Fara í Rules
1. **Í Firestore**, smelltu á **"Rules" tab** (efst)
2. **Þú sérð code editor með núverandi rules**

### Skref 6.2: Skipta út Rules
1. **Veldu allan textann** í editor (Ctrl+A eða Cmd+A)
2. **Eyddu honum** (Delete key)
3. **Copy þennan kóða og paste-aðu:**

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // Users can only access their own data
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
      
      // Users can access their own invoices
      match /invoices/{invoiceId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }
    }
    
    // Deny everything else explicitly
    match /{document=**} {
      allow read, write: if false;
    }
  }
}
```

### Skref 6.3: Publish Rules
1. **Smelltu "Publish" takka** (blár takki)
2. **Popup spyr um staðfestingu**
3. **Smelltu "Publish" aftur**
4. **Þú sérð "Rules published successfully" message**

---

## 💾 **HLUTI 7: FIREBASE STORAGE UPPSETNING**

### Skref 7.1: Fara í Storage
1. **Í vinstri sidebar**, finndu **"Storage"**
2. **Smelltu á "Storage"**
3. **Ef þú sérð "Get started":** Smelltu á hann

### Skref 7.2: Byrja Storage Setup
1. **Popup spyr um security rules**
2. **Veldu "Start in test mode"**
3. **Smelltu "Next"**

### Skref 7.3: Veldu Location
1. **Í location dropdown:** Veldu **"europe-west1"**
2. **Smelltu "Done"**
3. **Bíddu á meðan Storage er sett upp**

### Skref 7.4: Uppfæra Storage Rules
1. **Þegar Storage er tilbúið**, smelltu á **"Rules" tab**
2. **Veldu allan textann** í editor
3. **Eyddu honum**
4. **Copy og paste þennan kóða:**

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    // Users can only access their own files
    match /users/{userId}/{allPaths=**} {
      allow read, write: if request.auth != null && 
        request.auth.uid == userId &&
        request.resource.size < 10 * 1024 * 1024; // Max 10MB
    }
    
    // Deny everything else
    match /{allPaths=**} {
      allow read, write: if false;
    }
  }
}
```

### Skref 7.5: Publish Storage Rules
1. **Smelltu "Publish"**
2. **Staðfestu með "Publish" aftur**

---

## ✅ **HLUTI 8: VERIFICATION - ATHUGA AÐ ALLT VIRKI**

### Skref 8.1: Athuga Authentication
1. **Farðu í Authentication → Users**
2. **Staðfestu að þú sjáir:** `test@iceveflausnir.is`
3. **Athugaðu User ID** (ætti að vera eins og `XyZ123AbC456...`)

### Skref 8.2: Athuga Firestore Data
1. **Farðu í Firestore Database → Data**
2. **Smelltu á "users" collection**
3. **Smelltu á "test_user_123" document**
4. **Smelltu á "invoices" subcollection**
5. **Smelltu á "test_invoice_1" document**
6. **Staðfestu að öll fields séu til staðar**

### Skref 8.3: Test Real-time Functionality
1. **Í test_invoice_1 document**, smelltu á **"amount" field**
2. **Breyttu gildinu í** `3000.75`
3. **Smelltu "Update"**
4. **Staðfestu að breytingin virki**

### Skref 8.4: Athuga Storage
1. **Farðu í Storage**
2. **Þú ættir að sjá tóma möppu** (það er eðlilegt)
3. **Storage er tilbúið fyrir myndir**

---

## 🎯 **HLUTI 9: NÆSTU SKREF**

### Skref 9.1: App Integration Preparation
1. **Staðfestu að `google-services.json` sé í `app/` möppunni**
2. **Opnaðu Android Studio eða VS Code**
3. **Tilbúinn til að testa app með Firebase**

### Skref 9.2: Ready Checklist
- [x] **Firebase project** uppsett
- [x] **Authentication** með Email/Password
- [x] **Test user** búinn til
- [x] **Firestore database** með réttri structure
- [x] **Security rules** published
- [x] **Firebase Storage** uppsett
- [x] **Data verification** lokið

---

## 🆘 **EF EITTHVAÐ FER ÚRSKEIÐIS**

### Ef þú sérð rauða errors:
1. **Athugaðu að þú sért í réttu project**
2. **Reload síðuna** (F5 eða Ctrl+R)
3. **Athugaðu internet connection**

### Ef Security Rules virka ekki:
1. **Farðu í Rules tab**
2. **Athugaðu að engar syntax errors séu**
3. **Publish aftur**

### Ef þú getur ekki búið til collection:
1. **Athugaðu að þú sért í "Data" tab**
2. **Reload síðuna**
3. **Prófaðu í öðrum vafra**

---

## 🎉 **ÞÚ ERT BÚINN!**

Ef þú hefur lokið öllum skrefum:
1. **Firebase Console** er rétt uppsett
2. **Authentication** virkar með test user
3. **Firestore** hefur rétta data structure
4. **Security rules** eru öruggar
5. **Storage** er tilbúið

**🚀 Næsta skref:** Keyra SkanniApp og testa Firebase integration!

---

**📞 Hjálp:** Ef þú lendir í vandræðum, sendu email á `support@iceveflausnir.is` með screenshot af vandamálinu.