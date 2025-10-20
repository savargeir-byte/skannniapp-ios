# 📸 SkanniApp Screenshots fyrir Google Play Store

## 🎯 **Kröfur frá Google Play:**
- **Minimum**: 2 screenshots  
- **Maximum**: 8 screenshots
- **Resolution**: 320-3840 pixels (lengri hlið)
- **Format**: PNG eða JPEG
- **Ratio**: 16:9 eða 9:16 (portrait/landscape)

---

## 📱 **SCREENSHOTS SEM ÞARF:**

### **1. 🏠 Home Screen**
- **Content**: SkanniApp forsíða með scan button
- **Show**: Clean interface, scan button prominent, app branding
- **Text overlay**: "Skanna reikninga í einu smelli"

### **2. 📸 Camera/Scan Screen**  
- **Content**: Camera viewfinder með reikningi
- **Show**: Real-time scanning, simple UI
- **Text overlay**: "AI greining í rauntíma"

### **3. ✅ Results Screen**
- **Content**: Parsed invoice með extracted data
- **Show**: Vendor, amount, VAT, date filled out
- **Text overlay**: "Nákvæm textagreining"

### **4. 📊 Overview Screen**
- **Content**: Monthly summary með invoice list
- **Show**: Professional data organization
- **Text overlay**: "Yfirlit yfir öll útgjöld"

### **5. ⚙️ Settings/Export Screen**
- **Content**: Export options (CSV, PDF, Email)
- **Show**: Professional business features
- **Text overlay**: "Export og deiling"

---

## 📋 **MANUAL SCREENSHOT GUIDE**

### **Prep:**
1. **Install debug APK** á síma/emulator
2. **Add sample data** - 3-4 test invoices
3. **Clean interface** - hide dev options

### **Taking Screenshots:**
1. **Open app** á síma/emulator
2. **Navigate** to each screen
3. **Screenshot** hver screen (Power + Volume Down)
4. **Transfer** myndir til computer

### **Alternative - Emulator:**
```bash
# Start emulator með screenshot support
emulator -avd Pixel_4_API_30 -gpu on

# Take screenshots from Android Studio
# Device Manager → Running Devices → Screenshot
```

---

## 🎨 **SCREENSHOT ENHANCEMENT**

### **Online Tools:**
- **Figma**: Wrap screenshots í phone mockups
- **Canva**: Add text overlays og branding
- **App Mockup**: Professional app store templates

### **Text Overlays (Icelandic):**
1. **"Skanna reikninga með AI greining"**
2. **"Nákvæm OCR textalestrar"**  
3. **"Cloud samstilling og öryggisafrit"**
4. **"Export í CSV, PDF og Excel"**
5. **"Íslenskt app fyrir íslenskan markað"**

---

## ⚡ **QUICK SETUP**

### **Step 1**: Install app
```bash
adb install app\build\outputs\apk\debug\app-debug.apk
```

### **Step 2**: Add test data
- Open app
- Take 3-4 photos of sample receipts
- Let OCR process them

### **Step 3**: Screenshot hver screen
- Home screen
- Camera view  
- Results screen
- Overview screen

### **Step 4**: Enhancement
- Upload til Figma/Canva
- Add phone mockup
- Add text overlays
- Export as PNG

---

## 🎯 **DELIVERY:**
- **Format**: PNG files
- **Names**: `screenshot_1_home.png`, `screenshot_2_scan.png`, etc.
- **Upload**: Google Play Console → Store listing → Screenshots

**Ready for professional app store presentation! 📱✨**