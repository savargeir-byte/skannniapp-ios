# 🔥 Firebase Setup Guide fyrir SkanniApp

Þessi leiðbeiningar sýna þér nákvæmlega hvernig á að setja upp Firebase fyrir SkanniApp með authentication og cloud sync.

## 📋 Yfirlit

SkanniApp notar Firebase fyrir:
- 🔐 **Authentication** - Notendainnskráning
- 📊 **Firestore** - Cloud gagnagrunn fyrir reikninga
- 📈 **Analytics** - Notkunartölfræði
- 💾 **Storage** - Myndir og viðhengi

---

## 🚀 Skref 1: Firebase Console Setup

### 1.1 Opna Firebase Console
1. Farðu á https://console.firebase.google.com
2. Skráðu þig inn með Google Account
3. Veldu projektið `iceveflausnir` (eða búðu til nýtt)

### 1.2 Staðfesta Project Settings
```
Project ID: iceveflausnir
Project Name: IceVeflausnir
```

---

## 🔐 Skref 2: Authentication Setup

### 2.1 Virkja Authentication
1. Í Firebase Console, farðu í **Authentication** 
2. Smelltu á **Get started**
3. Farðu í **Sign-in method** tab

### 2.2 Setja upp Email/Password
1. Smelltu á **Email/Password**
2. Virkjaðu **Email/Password** (fyrri valkosturinn)
3. Smelltu **Save**

### 2.3 Setja upp Google Sign-In (valfrjálst)
1. Smelltu á **Google**
2. Virkjaðu Google sign-in
3. Veldu **Project support email**
4. Smelltu **Save**

### 2.4 Bæta við Test Users
1. Farðu í **Users** tab
2. Smelltu **Add user**
3. Bættu við test email og password:
   ```
   Email: test@iceveflausnir.is
   Password: Test123456
   ```

---

## 📊 Skref 3: Firestore Database Setup

### 3.1 Búa til Firestore Database
1. Farðu í **Firestore Database**
2. Smelltu **Create database**
3. Veldu **Start in test mode** (í fyrstu)
4. Veldu location: **europe-west1** (Holland)

### 3.2 Búa til Collections Structure
Í Firestore, búðu til þessa structure:

```
users/
  {userId}/
    email: string
    createdAt: timestamp
    lastSync: timestamp
    
    invoices/
      {invoiceId}/
        amount: number
        vendor: string
        date: timestamp
        category: string
        ocrText: string
        imagePath: string
        createdAt: timestamp
        updatedAt: timestamp
        
settings/
  app_config/
    version: string
    minSupportedVersion: string
    maintenanceMode: boolean
```

### 3.3 Búa til fyrstu collection handvirkt
1. Smelltu **Start collection**
2. Collection ID: `users`
3. Document ID: `test_user_123`
4. Bættu við field:
   ```
   email: test@iceveflausnir.is (string)
   createdAt: [current timestamp]
   ```

---

## 🛡️ Skref 4: Security Rules

### 4.1 Setja upp Firestore Rules
1. Farðu í **Firestore Database** → **Rules**
2. Skiptu út núverandi rules fyrir þetta:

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
    }
    
    // Admin only rules (optional - for future admin panel)
    match /admin/{document} {
      allow read, write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
  }
}
```

3. Smelltu **Publish**

### 4.2 Storage Rules (fyrir myndir)
1. Farðu í **Storage** → **Rules**
2. Settu inn:

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /users/{userId}/{allPaths=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

---

## 🎯 Skref 5: Test Data í Firestore

### 5.1 Búa til test invoice
1. Farðu í Firestore Console
2. Farðu í collection `users/test_user_123/invoices`
3. Bættu við document með ID `test_invoice_1`:

```json
{
  "amount": 2500.50,
  "vendor": "Bónus",
  "date": "2025-10-20T10:30:00Z",
  "category": "Matvörur", 
  "ocrText": "BÓNUS\nKvittun\nHeildarkostnaður: 2.500,50 kr",
  "imagePath": "users/test_user_123/invoices/test_invoice_1.jpg",
  "createdAt": "2025-10-20T10:30:00Z",
  "updatedAt": "2025-10-20T10:30:00Z"
}
```

---

## ⚙️ Skref 6: App Configuration

### 6.1 Athuga google-services.json
Staðfestu að þú hafir rétt `google-services.json` í `app/` möppunni:

```json
{
  "project_info": {
    "project_id": "iceveflausnir",
    "project_number": "368139082393"
  }
}
```

### 6.2 Build.gradle Dependencies
Staðfestu að þú hafir þessar dependencies í `app/build.gradle`:

```gradle
// Firebase BOM
implementation platform('com.google.firebase:firebase-bom:32.7.4')

// Firebase services
implementation 'com.google.firebase:firebase-auth-ktx'
implementation 'com.google.firebase:firebase-firestore-ktx'
implementation 'com.google.firebase:firebase-analytics-ktx'
implementation 'com.google.firebase:firebase-storage-ktx'

// Google Play Services
implementation 'com.google.android.gms:play-services-auth:20.7.0'
```

---

## 🧪 Skref 7: Testing Checklist

### 7.1 Í Firebase Console
- [ ] Authentication er virkt
- [ ] Test user er búinn til
- [ ] Firestore database er búin til
- [ ] Security rules eru published
- [ ] Test invoice data er í Firestore

### 7.2 Í App (eftir implementation)
- [ ] App getur skráð inn test user
- [ ] App getur lesið gögn úr Firestore  
- [ ] App getur vistað ný invoice í Firestore
- [ ] Offline mode virkar
- [ ] Real-time sync virkar

---

## 🔧 Troubleshooting

### Algeng vandamál:

**Authentication virkar ekki:**
```
- Athugaðu google-services.json
- Staðfestu að SHA-1 fingerprint sé rétt
- Gakktu úr skugga um að package name passi
```

**Firestore permission denied:**
```
- Athugaðu security rules
- Staðfestu að user sé authenticated
- Athugaðu að userId passi í path
```

**Real-time updates virka ekki:**
```
- Athugaðu network connection
- Staðfestu að listeners séu rétt uppsettir
- Athugaðu Firebase console fyrir errors
```

---

## 📱 Næstu skref

Eftir að þú hefur lokið þessum skrefum:

1. **Implementa kóða** - FirebaseDataService og Auth
2. **Tengja við núverandi app** - Repository integration  
3. **Testa allt saman** - E2E testing
4. **Deploy production** - Skipta úr test mode

---

## 🆘 Support

Ef þú lendir í vandræðum:
- Athugaðu Firebase Console logs
- Farðu á https://firebase.google.com/docs
- Sendu email á: support@iceveflausnir.is

**🎉 Þegar þú ert búinn með þessi skref, þá ertu tilbúinn fyrir Firebase integration!**