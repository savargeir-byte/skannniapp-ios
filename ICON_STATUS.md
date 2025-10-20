# 🎨 SkanniApp Icons - Status & Export

## ✅ **HVAÐ ER TIL**

### **App Icons (í app-inu)**
- ✅ **Adaptive icons** - ic_launcher.xml (Android 8+)
- ✅ **Round icons** - ic_launcher_round.xml  
- ✅ **All densities** - mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi
- ✅ **WebP format** - fyrir minni stærð
- ✅ **Custom design** - Grænn bakgrunnur, hvítt "S", document icon

### **Design Elements**
- 🟢 **Background**: Grænn (#4CAF50)
- ⚪ **Foreground**: Hvítt "S" fyrir SkanniApp
- 📄 **Accent**: Lítil document icon (reikningur)
- 🎯 **Style**: Clean, professional, recognizable

## ❌ **HVAÐ VANTAR FYRIR PLAY STORE**

### **512x512 High-Res Icon**
Google Play krefst 512x512 PNG fyrir store listing

### **Feature Graphic (1024x500)**  
Banner fyrir store listing

---

## 🚀 **AUTOMATIC ICON EXPORT**

Byggjum release APK og extract-um high-res icon:

```powershell
# Build release APK
.\gradlew.bat assembleRelease

# Extract icon úr APK (highest quality)
# APK inniheldur adaptive icon sem er vector-based
```

---

## 📱 **ICON CHECKLIST FOR PLAY STORE**

### ✅ **Hvað er komið:**
- App icon design ✅
- All Android densities ✅  
- Adaptive icon support ✅
- Vector-based foreground ✅

### ❌ **Hvað vantar:**
- 512x512 PNG export fyrir Play Console
- Feature graphic (1024x500)
- Screenshots af app-inu

---

## 🎯 **NEXT STEPS**

1. **Export 512x512 icon** - Get high-res version
2. **Create feature graphic** - 1024x500 banner
3. **Take screenshots** - App screens fyrir store
4. **Upload til Play Console**

**Icon-in eru tilbúin! Bara þarf að export-a rétta stærð. 🎨**