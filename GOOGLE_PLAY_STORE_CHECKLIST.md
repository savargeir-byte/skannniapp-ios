# 🏪 Google Play Store Checklist - SkanniApp

Yfirferð á því hvað vantar til að publish-a á Google Play Store.

---

## ❌ **VANDAMÁL SEM ÞARF AÐ LAGA**

### 1. **🏗️ BUILD CONFIGURATION**

#### **Problem: Release Build Configuration**
```gradle
buildTypes {
    release {
        minifyEnabled false  // ❌ SLÆMT fyrir production
        proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
    }
}
```

**Þarf að laga:**
- ✅ Kveikja á `minifyEnabled true`
- ✅ Bæta við signing configuration
- ✅ Kveikja á `shrinkResources true`

#### **Problem: Package Names í AndroidManifest**
```xml
<!-- ❌ RANGT package name -->
<activity android:name="io.github.saeargeir.skanniapp.SplashActivity" />
<activity android:name="io.github.saeargeir.skanniapp.MainActivity" />
```

**Þarf að laga:**
- ✅ Breyta í `is.iceveflausnir.skanniapp`

### 2. **🔐 SIGNING & KEYSTORE**

✅ **Hvað er komið:**
- Upload keystore: `upload-keystore.jks`
- Keystore properties: `keystore.properties`
- Passwords og alias

❌ **Hvað vantar:**
- Signing configuration í `build.gradle`

### **3. 🎨 APP ICONS & BRANDING**

✅ **Hvað er komið:**
- Custom app icon design (grænn + hvítt "S")
- Adaptive icons fyrir Android 8+
- All density versions (mdpi → xxxhdpi)
- High-res version extracted: `store-assets/ic_launcher_high_res.webp`

❌ **Hvað vantar:**
- Convert til 512x512 PNG fyrir Play Store
- Feature graphic (1024x500)

**Quick fix:**
```
Upload store-assets/ic_launcher_high_res.webp til https://appicon.co
Generate 512x512 PNG version
```

### 4. **📄 PRIVACY & COMPLIANCE**

❌ **Missing Requirements:**

**Data Safety Declaration (Play Console):**
- ✅ Lýsa því hvað app-ið safnar
- ✅ Lýsa data sharing policies
- ✅ Lýsa data retention policies

**Privacy Policy:**
- ✅ Privacy policy er til: `docs/privacy-policy.html`
- ❌ Þarf að host-a á public URL (ekki í app bundle)

### 5. **🎯 TARGET SDK & PERMISSIONS**

✅ **API Level Requirements:**
- `targetSdk 34` ✅ (Android 14)
- `compileSdk 34` ✅

❌ **Permission Issues:**
```xml
<!-- ❌ Deprecated permissions -->
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
```

**Fyrir Android 13+ þarf:**
- ✅ `android.permission.READ_MEDIA_IMAGES`
- ✅ Fjarlægja gamla storage permissions

---

## ✅ **HVAÐ ER KOMIÐ**

### **Firebase Integration ✅**
- Firebase Authentication
- Firestore Database  
- Firebase Storage
- Firebase App Check (Play Integrity)

### **App Functionality ✅**
- OCR með ML Kit
- Camera integration
- Local data storage
- Export functionality (CSV, JSON, PDF)

### **Security ✅**
- ProGuard rules fyrir ML Kit
- Firebase App Check
- Encrypted local storage

---

## 🚀 **ACTION PLAN**

### **Phase 1: Critical Fixes**

1. **Fix build.gradle release configuration**
2. **Fix package names í AndroidManifest**
3. **Create proper app icons**
4. **Host privacy policy online**

### **Phase 2: Store Listing**

1. **App Store screenshots**
2. **App description (Icelandic + English)**
3. **Feature graphic**
4. **Data safety declaration**

### **Phase 3: Testing**

1. **Internal testing track**
2. **Alpha/Beta testing**
3. **Final production release**

---

## 📋 **STORE LISTING REQUIREMENTS**

### **Required Assets:**
- ✅ App icon (512x512)
- ❌ Feature graphic (1024x500)
- ❌ Screenshots (at least 2, up to 8)
- ❌ Short description (80 chars)
- ❌ Full description (4000 chars)

### **App Category:**
- **Productivity** (Afköst)
- **Business** (Viðskipti)

### **Content Rating:**
- Everyone (Allir aldurshópar)

---

## 🎯 **NEXT STEPS**

1. **Laga build.gradle** ← Byrja hér
2. **Laga AndroidManifest package names**  
3. **Búa til app icons**
4. **Host privacy policy**
5. **Test release build**

**Estimated time: 2-3 klukkustundir**