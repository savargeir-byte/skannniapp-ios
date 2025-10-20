# 🔧 Firebase Debug Build Fix

## ❌ **PROBLEM:**
```
No matching client found for package name 'is.iceveflausnir.skanniapp.debug'
```

## 🎯 **SOLUTION OPTIONS:**

### **Option A: Add Debug Variant to Firebase (RECOMMENDED)**

1. **Go to Firebase Console:**
   - https://console.firebase.google.com
   - Select `iceveflausnir` project

2. **Add Debug App:**
   - Project Settings → General
   - Under "Your apps" click "Add app" → Android
   - Package name: `is.iceveflausnir.skanniapp.debug`
   - Nickname: `SkanniApp Debug`
   - Debug SHA-1: `D9:6D:36:A1:AE:8E:D5:D6:D2:26:A7:F5:8D:09:61:65:FC:57:1A:4D`

3. **Download New google-services.json:**
   - Download the updated config file
   - Replace `app/google-services.json`

---

### **Option B: Disable Debug Suffix (QUICK FIX)**

**Edit `app/build.gradle`:**

```gradle
android {
    buildTypes {
        debug {
            applicationIdSuffix "" // Remove .debug suffix
            debuggable true
            // other debug settings...
        }
    }
}
```

---

### **Option C: Use Release Build Type**

```bash
# Instead of assembleDebug
./gradlew assembleRelease

# Or for specific build
./gradlew bundleRelease
```

---

## 🔍 **CURRENT FIREBASE CONFIG:**

Your `google-services.json` has:
- ✅ `io.github.saeargeir.skanniapp` (old)
- ✅ `is.iceveflausnir.skanniapp` (release)
- ❌ `is.iceveflausnir.skanniapp.debug` (missing!)

## 💡 **RECOMMENDATION:**

**Use Option B (Quick Fix)** for now:

1. Remove `.debug` suffix from build.gradle
2. This allows debug builds to use release Firebase config
3. Simpler and works immediately

**Then later** add proper debug variant if needed for different environments.

---

## 🚀 **IMPLEMENTATION:**

I'll implement Option B (remove debug suffix) right now!