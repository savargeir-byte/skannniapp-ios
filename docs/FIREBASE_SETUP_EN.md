# 🔥 Firebase Setup Guide (English)

These instructions show how to set up Firebase for SkanniApp with authentication and cloud sync.

## Overview

SkanniApp uses Firebase for:
- 🔐 Authentication – User sign-in
- 📊 Firestore – Cloud database for receipts
- 📈 Analytics – Usage metrics
- 💾 Storage – Images and attachments

---

## Step 1: Firebase Console Setup

### 1.1 Open Firebase Console
1. Go to https://console.firebase.google.com
2. Sign in with your Google Account
3. Select the `iceveflausnir` project (or create a new one)

### 1.2 Confirm Project Settings
```
Project ID: iceveflausnir
Project Name: IceVeflausnir
```

---

## Step 2: Authentication Setup

### 2.1 Enable Authentication
1. In Firebase Console, open **Authentication** 
2. Click **Get started**
3. Go to the **Sign-in method** tab

### 2.2 Email/Password
1. Click **Email/Password**
2. Enable **Email/Password** (the first option)
3. Click **Save**

### 2.3 Google Sign-In (optional)
1. Click **Google**
2. Enable Google sign-in
3. Select **Project support email**
4. Click **Save**

### 2.4 Test Users
1. Open the **Users** tab
2. Click **Add user**
3. Add a test user:
   ```
   Email: test@iceveflausnir.is
   Password: Test123456
   ```

---

## Step 3: Firestore Database Setup

### 3.1 Create Firestore Database
1. Go to **Firestore Database**
2. Click **Create database**
3. Choose **Start in test mode** (initially)
4. Location: **europe-west1**

### 3.2 Collections Structure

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

### 3.3 First Collection (manual)
1. Click **Start collection**
2. Collection ID: `users`
3. Document ID: `test_user_123`
4. Add field:
   ```
   email: test@iceveflausnir.is (string)
   createdAt: [current timestamp]
   ```

---

## Step 4: Security Rules

### 4.1 Firestore Rules
Replace your rules with:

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
    
    // Admin only (optional)
    match /admin/{document} {
      allow read, write: if request.auth != null && 
        request.auth.token.email in ['admin@iceveflausnir.is'];
    }
  }
}
```

### 4.2 Storage Rules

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

## Step 5: Test Data

Create a test invoice at `users/test_user_123/invoices/test_invoice_1`:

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

## Step 6: App Configuration

### 6.1 google-services.json
Ensure correct `google-services.json` in `app/`:

```json
{
  "project_info": {
    "project_id": "iceveflausnir",
    "project_number": "368139082393"
  }
}
```

### 6.2 build.gradle Dependencies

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

## Step 7: Testing Checklist

### 7.1 In Firebase Console
- [ ] Authentication enabled
- [ ] Test user created
- [ ] Firestore database created
- [ ] Security rules published
- [ ] Test invoice data present

### 7.2 In App (after implementation)
- [ ] App can sign in test user
- [ ] App can read from Firestore
- [ ] App can write invoice to Firestore
- [ ] Offline mode works
- [ ] Real-time sync works

---

## Troubleshooting

Authentication not working:
```
- Check google-services.json
- Verify SHA-1 fingerprint
- Ensure package name matches
```

Firestore permission denied:
```
- Check security rules
- Ensure user is authenticated
- Verify userId path matches
```

Real-time updates not working:
```
- Check network connection
- Verify listeners are set up
- Check Firebase console for errors
```

---

## Next Steps

1. Implement code (FirebaseDataService and Auth)
2. Integrate into the app (Repository)
3. Test end-to-end
4. Prepare for production (switch out of test mode)

---

## Support

If you run into issues:
- Check Firebase Console logs
- https://firebase.google.com/docs
- support@iceveflausnir.is

**🎉 After these steps, you're ready for Firebase integration!**
