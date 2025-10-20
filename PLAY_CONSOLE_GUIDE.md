# 🏪 Google Play Console Setup - SkanniApp

## 🎯 **STEP-BY-STEP PLAY CONSOLE UPLOAD**

---

## **PHASE 1: CREATE APP**

### **1.1 Go to Play Console**
- URL: https://play.google.com/console
- Sign in með Google account

### **1.2 Create New App**
- Click **"Create app"**
- **App name**: `SkanniApp`
- **Default language**: `Icelandic (Iceland)`
- **App or game**: `App`
- **Free or paid**: `Free`
- **Accept** Play Console Developer Policy
- Click **"Create app"**

---

## **PHASE 2: APP INFORMATION**

### **2.1 App Details**
```
App name: SkanniApp
Short description: Skanna og vinna reikninga með AI. Vistar upphæðir og VSK sjálfkrafa.
Full description: [Copy from PLAY_STORE_LISTING.md]
```

### **2.2 Store Listing**
- **App icon**: Upload 512x512 PNG (convert úr store-assets/ic_launcher_high_res.webp)
- **Feature graphic**: Upload 1024x500 PNG (úr feature-graphic-generator.html)
- **Phone screenshots**: Upload 2-8 myndir af app screens

### **2.3 Categorization**
- **App category**: `Productivity`
- **Tags**: `receipts, scanning, OCR, business, accounting`
- **Content rating**: `Everyone`

### **2.4 Contact Details**
```
Email: iceveflausnir@gmail.com
Phone: [Optional]
Website: https://github.com/savargeir-byte/New-SkanniApp
Privacy Policy: https://your-github-pages-url/privacy-policy.html
```

---

## **PHASE 3: DATA SAFETY**

### **3.1 Data Collection**
```
Does your app collect or share user data? YES

Data types collected:
☑️ Photos and videos (Camera permission for scanning)
☑️ App activity (Invoice records for local storage)
☑️ Account info (Email for Firebase authentication - OPTIONAL)

Data sharing:
❌ This app does not share user data with third parties

Data security:
☑️ Data is encrypted in transit
☑️ Data is encrypted at rest  
☑️ Users can request data deletion
```

### **3.2 Data Usage**
```
Photos and videos:
- Purpose: App functionality (scanning receipts)
- Collection: Required
- Sharing: Not shared

App activity:
- Purpose: App functionality (storing invoice data)  
- Collection: Required
- Sharing: Not shared

Account info:
- Purpose: Account management (optional Firebase login)
- Collection: Optional
- Sharing: Not shared
```

---

## **PHASE 4: UPLOAD AAB**

### **4.1 Build AAB**
```bash
# Build signed Android App Bundle
.\gradlew.bat bundleRelease

# File location: app\build\outputs\bundle\release\app-release.aab
```

### **4.2 Upload to Play Console**
- Go to **"Release" → "Production"** 
- Click **"Create new release"**
- Upload **app-release.aab**
- Add **Release name**: `1.0.39 - Initial Play Store Release`
- Add **Release notes**:
```
🎉 SkanniApp er komið í Play Store!

✨ Helstu eiginleikar:
• 📸 Skanna reikninga með AI OCR
• 🤖 Sjálfvirk greining á seljanda, upphæð og VSK
• ☁️ Cloud samstilling með Firebase  
• 📊 Mánaðarleg útgjaldayfirlit
• 📤 Export í CSV, PDF og Excel
• 🇮🇸 Sérsniðið fyrir íslenskan markað

Byrjaðu að spara tíma í reikningahaldi þínu í dag!
```

---

## **PHASE 5: REVIEW & SUBMIT**

### **5.1 Pre-launch Report**
- Wait for automatic testing (15-30 minutes)
- Review crash reports og compatibility
- Fix critical issues if any

### **5.2 Content Rating**
- Go to **"Policy" → "App content"**
- Complete **Content rating questionnaire**:
  - Violence: None
  - Sexual content: None  
  - Profanity: None
  - Controlled substances: None
  - Gambling: None
  - **Target age**: Everyone

### **5.3 Final Review**
- Check all sections have green checkmarks
- Review store listing preview
- **Submit for review**

---

## **PHASE 6: PUBLISHING**

### **6.1 Review Process**
- **Time**: 1-3 days typically
- **Status**: Track í Play Console dashboard
- **Possible outcomes**: Approved, Rejected (with feedback)

### **6.2 Go Live**
- App appears í Play Store within hours of approval
- **URL**: `https://play.google.com/store/apps/details?id=is.iceveflausnir.skanniapp`
- Start marketing! 🚀

---

## ✅ **CHECKLIST BEFORE UPLOAD**

- [x] AAB file built og signed
- [x] 512x512 app icon PNG  
- [x] 1024x500 feature graphic
- [x] 2-8 app screenshots
- [x] Privacy policy hosted online
- [x] Store description í Icelandic
- [x] Data safety declaration completed
- [x] Content rating: Everyone
- [x] Contact email confirmed

**Ready for Play Store! 🎉**