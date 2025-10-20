# 🔥 Firebase Console Setup - Skref fyrir Skref

Þessar leiðbeiningar sýna þér nákvæmlega hvernig á að setja upp Firebase Console til að virka með SkanniApp.

---

## 🎯 **Skref 1: Opna Firebase Console**

1. **Opnaðu vafra** og farðu á: https://console.firebase.google.com
2. **Skráðu þig inn** með Google Account
3. **Veldu project** `iceveflausnir` (eða búðu til nýtt ef þarf)

---

## 🔐 **Skref 2: Authentication Setup**

### 2.1 Virkja Authentication
1. **Í vinstri menu**, smelltu á **"Authentication"**
2. Ef þú sérð "Get started" takka, smelltu á hann
3. Þú færð að sjá "Sign-in method" tab

### 2.2 Setja upp Email/Password
1. **Smelltu á "Sign-in method" tab** (efst)
2. **Í listanum**, finndu **"Email/Password"**
3. **Smelltu á "Email/Password"** línuna
4. **Virkjaðu "Email/Password"** (fyrri valkosturinn)
5. **Láttu "Email link (passwordless sign-in)" vera óvirkt**
6. **Smelltu "Save"**

### 2.3 Setja upp Google Sign-In (valfrjálst)
1. **Í sama lista**, finndu **"Google"**
2. **Smelltu á "Google"** línuna
3. **Virkjaðu Google sign-in**
4. **Í "Project support email"**, veldu þinn email
5. **Smelltu "Save"**

### 2.4 Búa til Test User
1. **Farðu í "Users" tab**
2. **Smelltu "Add user"**
3. **Fylltu út:**
   ```
   Email: test@iceveflausnir.is
   Password: Test123456
   ```
4. **Smelltu "Add user"**

---

## 📊 **Skref 3: Firestore Database Setup**

### 3.1 Búa til Database
1. **Í vinstri menu**, smelltu á **"Firestore Database"**
2. **Smelltu "Create database"**
3. **Veldu "Start in test mode"** (í fyrstu)
4. **Veldu location: "europe-west1 (Belgium)"**
5. **Smelltu "Done"**

### 3.2 Búa til fyrstu Collection
1. **Í Firestore Console**, smelltu **"Start collection"**
2. **Collection ID:** Skrifaðu `users`
3. **Smelltu "Next"**

### 3.3 Búa til User Document
1. **Document ID:** Skrifaðu `test_user_123`
2. **Bættu við field:**
   - **Field:** `email`
   - **Type:** `string` 
   - **Value:** `test@iceveflausnir.is`
3. **Smelltu "Add field"**
4. **Bættu við field:**
   - **Field:** `createdAt`
   - **Type:** `timestamp`
   - **Value:** Smelltu á klukku ikonið og veldu "Now"
5. **Smelltu "Add field"**
6. **Bættu við field:**
   - **Field:** `lastSync`
   - **Type:** `timestamp` 
   - **Value:** Smelltu á klukku ikonið og veldu "Now"
7. **Smelltu "Save"**

---

## 📄 **Skref 4: Búa til Invoices Collection**

### 4.1 Bæta við Invoices Subcollection
1. **Smelltu á document** `test_user_123` sem þú bjóst til
2. **Smelltu á "Start collection"** (í document view)
3. **Collection ID:** Skrifaðu `invoices`
4. **Smelltu "Next"**

### 4.2 Búa til Test Invoice
1. **Document ID:** Skrifaðu `test_invoice_1`
2. **Bættu við þessi fields:**

   **Amount Field:**
   - **Field:** `amount`
   - **Type:** `number`
   - **Value:** `2500.50`

   **Category Field:**
   - **Field:** `category`
   - **Type:** `string`
   - **Value:** `Matur`

   **Date Field:**
   - **Field:** `date`
   - **Type:** `timestamp`
   - **Value:** Smelltu á klukku og veldu "Now"

   **Vendor Field:**
   - **Field:** `vendor`
   - **Type:** `string`
   - **Value:** `Bónus`

   **ImagePath Field:**
   - **Field:** `imagePath`
   - **Type:** `string`
   - **Value:** `gs://iceveflausnir.firebasestorage.app/test.jpg`

   **OCR Text Field:**
   - **Field:** `ocrText`
   - **Type:** `string`
   - **Value:** `Kvittun frá Bónus\nHeildarkostnaður: 2.500,50 kr`

### 4.3 Bæta við Timestamps Object
1. **Smelltu "Add field"**
2. **Field:** `timestamps`
3. **Type:** `map`
4. **Í timestamps map:**
   - **Field:** `createdAt`
   - **Type:** `timestamp`
   - **Value:** Núverandi tími
   
   - **Field:** `updatedAt` 
   - **Type:** `timestamp`
   - **Value:** Núverandi tími

5. **Smelltu "Save"**

---

## 🛡️ **Skref 5: Security Rules**

### 5.1 Opna Rules Editor
1. **Í Firestore**, farðu í **"Rules"** tab (efst)
2. **Þú sérð code editor með núverandi rules**

### 5.2 Production Security Rules (ÖRUGG ÚTGÁFA)
1. **Eyddu öllu** í editornum
2. **Afritaðu og límiðu þennan PRODUCTION kóða:**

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
    
    // Global app settings (read-only for authenticated users)
    match /settings/{document} {
      allow read: if request.auth != null;
      allow write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
    
    // Admin collection (admin only)
    match /admin/{document} {
      allow read, write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
    
    // Public data (read-only for all authenticated users)
    match /public/{document} {
      allow read: if request.auth != null;
      allow write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
    
    // Deny everything else explicitly
    match /{document=**} {
      allow read, write: if false;
    }
  }
}
```

### 5.3 Test Security Rules (KUN FYRIR DEVELOPMENT)
**AÐEINS ef þú þarft að testa á meðan þú ert að þróa:**

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // TEMPORARY TEST RULES - EKKI NOTA Í PRODUCTION!
    
    // Users can only access their own data
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
      
      // Users can access their own invoices
      match /invoices/{invoiceId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }
    }
    
    // Test access - FJARLÆGJA STRAX!
    match /{document=**} {
      allow read, write: if request.time < timestamp.date(2025, 10, 25) && 
        request.auth != null;
    }
  }
}
```

**⚠️ MIKILVÆGT: Notaðu TEST rules AÐEINS í 5 daga meðan þú ert að þróa!**

4. **Veldu PRODUCTION rules fyrir alvöru app**
5. **Smelltu "Publish"**
6. **Staðfestu með "Publish" aftur**

---

## 💾 **Skref 6: Firebase Storage Setup**

### 6.1 Virkja Storage
1. **Í vinstri menu**, smelltu á **"Storage"**
2. **Smelltu "Get started"**
3. **Veldu "Start in test mode"**
4. **Smelltu "Next"**
5. **Veldu location: "europe-west1"**
6. **Smelltu "Done"**

### 6.2 Production Storage Rules (ÖRUGG ÚTGÁFA)
1. **Farðu í "Rules" tab** í Storage
2. **Skiptu út fyrir þennan PRODUCTION kóða:**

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
    
    // Public files (read-only for authenticated users)
    match /public/{allPaths=**} {
      allow read: if request.auth != null;
      allow write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
    
    // Admin files (admin only)
    match /admin/{allPaths=**} {
      allow read, write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
    
    // Deny everything else
    match /{allPaths=**} {
      allow read, write: if false;
    }
  }
}
```

### 6.3 Test Storage Rules (KUN FYRIR DEVELOPMENT)
**AÐEINS ef þú þarft að testa:**

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    // Users can only access their own files
    match /users/{userId}/{allPaths=**} {
      allow read, write: if request.auth != null && 
        request.auth.uid == userId;
    }
    
    // Test access - FJARLÆGJA STRAX!
    match /{allPaths=**} {
      allow read, write: if request.auth != null && 
        request.time < timestamp.date(2025, 10, 25);
    }
  }
}
```

**⚠️ NOTAÐU PRODUCTION rules fyrir alvöru app!**

3. **Smelltu "Publish"**

---

## 🔍 **Skref 7: Verification Checklist**

### 7.1 Athugaðu Authentication
- [ ] **Authentication** er virkt
- [ ] **Email/Password** provider er virkur
- [ ] **Test user** er búinn til: `test@iceveflausnir.is`

### 7.2 Athugaðu Firestore
- [ ] **Firestore Database** er búin til
- [ ] **Collection** `users` er til
- [ ] **Document** `test_user_123` með email, createdAt, lastSync
- [ ] **Subcollection** `invoices` er til
- [ ] **Test invoice** með öllum réttum fields
- [ ] **Security rules** eru published

### 7.3 Athugaðu Storage
- [ ] **Firebase Storage** er virkt
- [ ] **Storage rules** eru published
- [ ] **Location** er `europe-west1`

---

## 📱 **Skref 8: Test í Firebase Console**

### 8.1 Test Authentication
1. **Farðu í Authentication → Users**
2. **Þú ættir að sjá:** `test@iceveflausnir.is`
3. **User ID** ætti að vera eins og `XyZ123AbC...`

### 8.2 Test Firestore Data
1. **Farðu í Firestore Database → Data**
2. **Navigation:** `users → test_user_123 → invoices → test_invoice_1`
3. **Þú ættir að sjá öll fields** með réttum gildum

### 8.3 Test Real-time Updates
1. **Í Firestore Console**, breyttu `amount` í test invoice
2. **Breytingin ætti að virka strax**
3. **Timestamps ætti að uppfærast**

---

## 🎯 **Skref 9: Næstu Skref**

### 9.1 Integration með App
1. **Staðfestu** að `google-services.json` sé rétt
2. **Build appið** til að testa connection
3. **Test authentication** í appinu
4. **Test cloud sync** functionality

### 9.2 Production Security Checklist
**ÁÐUR EN ÞÚ SENDIR Í PRODUCTION:**

#### 🔒 Firestore Rules
- [ ] **Fjarlægðu öll test mode rules**
- [ ] **Notaðu production security rules**
- [ ] **Test rules með Firebase emulator**
- [ ] **Confirm að aðeins authenticated users hafi aðgang**
- [ ] **Verify að users geti aðeins séð sín eigin gögn**

#### 🔐 Authentication
- [ ] **Disable test users í production**
- [ ] **Setup proper email verification**
- [ ] **Configure password requirements**
- [ ] **Setup account recovery**

#### 💾 Storage
- [ ] **Production storage rules active**
- [ ] **File size limits enforced (10MB)**
- [ ] **User isolation verified**
- [ ] **No public write access**

#### 📊 Monitoring
- [ ] **Setup Firebase alerts**
- [ ] **Configure billing limits**
- [ ] **Enable crash reporting**
- [ ] **Setup backup procedures**

```javascript
// PRODUCTION RULES EXAMPLE:
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && 
        request.auth.uid == userId;
      
      match /invoices/{invoiceId} {
        allow read, write: if request.auth != null && 
          request.auth.uid == userId;
      }
    }
    
    // NO TEST MODE RULES!
    // NO allow read, write: if true;
    // NO timestamp exceptions!
  }
}
```

---

## ⚠️ **ÖRYGGIS ATRIÐI - MIKILVÆGT!**

### 🔒 Production Security (VERÐU VISS!)
- **ALDREI nota test mode rules í production**
- **Firestore rules verða að takmarka aðgang við authenticated users**
- **Storage rules verða að takmarka file size og user access**
- **Aldrei hard-code secrets í app kóða**
- **Notaðu environment variables fyrir API keys**

### 🚨 ALGENG ÖRYGGISVANDAMÁL:
```javascript
// ❌ ALDREI GERA ÞETTA:
match /{document=**} {
  allow read, write: if true;  // MJÖG HÆTTULEGT!
}

// ❌ ALDREI GERA ÞETTA:
match /{document=**} {
  allow read, write: if request.time < timestamp.date(2026, 1, 1);  // HÆTTULEGT!
}

// ✅ GERA ÞETTA:
match /users/{userId} {
  allow read, write: if request.auth != null && request.auth.uid == userId;
}
```

### 💰 Billing & Quotas
- **Firestore free tier:** 50,000 document reads/dag, 20,000 writes/dag
- **Storage free tier:** 5GB geymsla, 1GB download/dag  
- **Authentication:** Ókeypis fyrir flesta notendur
- **Setup billing alerts** til að forðast óvænt gjöld

### 📊 Monitoring & Alerts
1. **Farðu í Firebase Console → Project Settings**
2. **Service usage** til að sjá quota usage
3. **Setup billing alerts** í Google Cloud Console
4. **Monitor authentication attempts** í Authentication logs

---

## 🆘 Troubleshooting

**"Permission denied" error:**
```
- Athugaðu security rules
- Staðfestu að user sé authenticated
- Gakktu úr skugga um að userId passi
```

**"Network error" í app:**
```
- Athugaðu google-services.json
- Staðfestu internet connection
- Athugaðu Firebase project settings
```

**Real-time ekki að virka:**
```
- Athugaðu Firestore listeners
- Staðfestu að security rules leyfi read
- Check Firebase console fyrir errors
```

---

## 🎉 **Þú ert tilbúinn!**

Þegar þú hefur lokið öllum þessum skrefum:
1. **Firebase Console** er rétt uppsett
2. **Authentication** virkar
3. **Firestore** er með rétt data structure
4. **Security rules** eru í lagi
5. **Storage** er tilbúið fyrir myndir

**Næsta skref:** Test appið með þessari Firebase uppsetningu!

---

**📧 Support:** support@iceveflausnir.is  
**🔗 Docs:** https://firebase.google.com/docs