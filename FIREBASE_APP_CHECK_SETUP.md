gerðu skref# 🛡️ Firebase App Check Setup - Play Integrity

Firebase App Check verndar API calls með því að staðfesta að requests komi frá þínu raunverulega app-i.

---

## 🎯 **SKREF 1: Fá SHA-256 Certificate Fingerprint**

### Fyrir Debug Build:
```powershell
# Windows - í SkanniApp möppu
.\gradlew.bat signingReport
```

### Fyrir Release Build:
```powershell
# Ef þú ert með keystore
keytool -list -v -keystore "þín-keystore-skrá.jks" -alias "þitt-alias"
```

### Úr Android Studio:
1. **Gradle** panel → **app** → **Tasks** → **android** → **signingReport**
2. **Copy SHA-256 fingerprint**

---

## 🎯 **SKREF 2: Bæta við Fingerprint í Firebase**

1. **Í Firebase Console** → **Project Settings** → **Your apps**
2. **Finndu** `SkanniApp_NEW` (`is.iceveflausnir.skanniapp`)
3. **Smelltu á** app-ið til að opna
4. **Smelltu** "Add fingerprint"
5. **Paste-aðu** SHA-256 fingerprint
6. **Smelltu** "Save"

---

## 🎯 **SKREF 3: Play Integrity Setup**

### Í Firebase Console (þar sem þú ert núna):
1. **Í SHA-256 certificate fingerprint field:**
   ```
   71:5F:24:9B:BE:5D:D1:D2:DB:D0:F4:FA:00:7A:FA:8F:53:90:0C:F8:08:C2:94:30:59:8E:58:97:7E:37:8C:D3
   ```
   (Þetta er nýja debug fingerprint-ið sem var búið til)

2. **Token time to live:** Láttu vera `1 hours`

3. **Smelltu checkbox** fyrir:
   - ✅ Google APIs Terms of Service  
   - ✅ Play Integrity API Terms of Service

4. **Smelltu "Save"** til að klára setup

---

## 🎯 **SKREF 4: App Code Integration**

### Bæta við App Check dependency:
```gradle
// Í app/build.gradle
implementation 'com.google.firebase:firebase-appcheck-playintegrity:17.1.1'
```

### Initialize App Check í Application class:
```kotlin
// Í MainActivity eða Application class
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
    PlayIntegrityAppCheckProviderFactory.getInstance()
)
```

---

## 🎯 **SKREF 5: Testing**

### Debug Mode (fyrir development):
```kotlin
// Aðeins fyrir debug builds
if (BuildConfig.DEBUG) {
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        DebugAppCheckProviderFactory.getInstance()
    )
}
```

---

## 🔍 **Hvað gerist:**

1. **Play Integrity** staðfestir að app-ið sé frá Google Play
2. **Firebase** gefur út App Check token
3. **Öll API calls** eru vernduð
4. **Óheimil apps** geta ekki kallað á þín Firebase APIs

---

## 🆘 **Ef þú ferð fast:**

### Fá SHA-256 Fingerprint:
```powershell
# Í project root
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
```

### Eða notaðu þessa debug fingerprint:
```
SHA256: A0:A3:8E:49:3F:0E:82:33:C2:F0:A8:6E:35:9E:9A:69:F0:3C:40:7D:73:EE:7D:68:5C:90:2B:18:B5:F8:89:F1
```

---

## ✅ **Þegar þú ert búinn:**

- ✅ SHA-256 fingerprint bætt við Firebase
- ✅ Play Integrity configured 
- ✅ App Check dependency bætt við
- ✅ App Check initialized í kóða
- ✅ Testing með debug mode

**Firebase APIs eru núna vernduð! 🛡️**