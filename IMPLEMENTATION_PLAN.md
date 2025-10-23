# 🚀 SkanniApp - Implementation Plan
## Nýir eiginleikar fyrir App + Dashboard

---

## 📋 Yfirlit yfir features

### 1. **Multiple Store Templates** 🏪
Læra format hverrar verslunar og bæta recognition fyrir algengar verslanir

### 2. **Offline Mode + Sync** 📴➡️☁️
Queue myndir þegar offline, auto-sync þegar online, "pending sync" indicator

### 3. **Monthly Summary & Notifications** 📊
Mánaðarlegar samantektir, skattatímabil alerts, notkunarstatistík

### 4. **Bókhald Export** 💼
Navision format, SAF-T format, automatic account codes

### 5. **Duplicate Detection** 🔍
"Þessi reikningur kann að vera til nú þegar" - similarity check

### 6. **Multi-language Support** 🌍
Bæta við enska fyrir tourists/expats, OCR styður bæði tungumál

---

## 🎯 ANDROID APP - Hvað þarf að útfæra

### Phase 1: Offline Mode + Room Database (2-3 dagar)

#### Dependencies bætt við `app/build.gradle`:
```gradle
// Room Database
implementation "androidx.room:room-runtime:2.6.0"
implementation "androidx.room:room-ktx:2.6.0"
kapt "androidx.room:room-compiler:2.6.0"

// WorkManager for sync
implementation "androidx.work:work-runtime-ktx:2.9.0"

// Coroutines
implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"
```

#### Skrár sem þarf að búa til:

**1. Room Database Entities:**
- `app/src/main/java/is/iceveflausnir/skanniapp/database/entities/LocalInvoice.kt`
  - id, vendorName, date, amount, vat, imageUri, synced, createdAt, updatedAt
  
- `app/src/main/java/is/iceveflausnir/skanniapp/database/entities/SyncQueue.kt`
  - id, invoiceId, operation (CREATE/UPDATE/DELETE), attempts, lastAttempt, error

**2. Room DAOs:**
- `app/src/main/java/is/iceveflausnir/skanniapp/database/dao/InvoiceDao.kt`
  - insert, update, delete, getAll, getById, getUnsynced
  
- `app/src/main/java/is/iceveflausnir/skanniapp/database/dao/SyncQueueDao.kt`
  - insert, delete, getAllPending, updateAttempts

**3. Room Database:**
- `app/src/main/java/is/iceveflausnir/skanniapp/database/AppDatabase.kt`
  - Database configuration, version management, migrations

**4. Repository Layer:**
- `app/src/main/java/is/iceveflausnir/skanniapp/repository/InvoiceRepository.kt`
  - Wrapper fyrir Room + Firebase
  - saveInvoice (offline-first)
  - syncInvoices
  - getInvoices (local + remote)

**5. Sync Service:**
- `app/src/main/java/is/iceveflausnir/skanniapp/sync/SyncWorker.kt`
  - WorkManager background sync
  - Upload pending invoices
  - Download remote changes
  - Conflict resolution

**6. Network Monitor:**
- `app/src/main/java/is/iceveflausnir/skanniapp/utils/NetworkMonitor.kt`
  - Detect online/offline state
  - Trigger sync when online

**7. UI Updates:**
- Pending sync indicator í `SkanniHomeScreen.kt`
- Sync status í `OverviewScreen.kt`
- Manual sync button
- "Saved offline" toast messages

---

### Phase 2: Store Templates Logic (1-2 dagar)

#### Skrár sem þarf að búa til:

**1. Store Template Models:**
- `app/src/main/java/is/iceveflausnir/skanniapp/models/StoreTemplate.kt`
  ```kotlin
  data class StoreTemplate(
      val storeId: String,
      val storeName: String,
      val identifiers: List<String>, // Keywords to identify store
      val fieldPatterns: Map<String, Regex>, // Patterns per field
      val logoUrl: String?
  )
  ```

**2. Template Manager:**
- `app/src/main/java/is/iceveflausnir/skanniapp/ocr/StoreTemplateManager.kt`
  - Load templates from Firebase
  - Match OCR text to template
  - Extract fields using template patterns
  - Cache templates locally

**3. Template Matcher:**
- `app/src/main/java/is/iceveflausnir/skanniapp/ocr/TemplateMatcher.kt`
  - Score similarity to each template
  - Return best match
  - Confidence threshold

**4. Enhanced OCR Processor:**
- Update `IcelandicInvoiceParser.kt`:
  - Use template if match found
  - Fall back to generic parsing
  - Better accuracy per store

**5. Firestore Collection:**
```
/store_templates/{storeId}
  - storeName: "Bónus"
  - identifiers: ["bónus", "bonus", "hagar"]
  - fieldPatterns:
    - total: "^Samtals:\\s*([\\d.,]+)"
    - vat: "^VSK.*?([\\d.,]+)"
    - date: "(\\d{2})\\.(\\d{2})\\.(\\d{4})"
  - logoUrl: "https://..."
```

---

### Phase 3: Duplicate Detection (1 dagur)

#### Skrár sem þarf að búa til:

**1. Hash Generator:**
- `app/src/main/java/is/iceveflausnir/skanniapp/utils/InvoiceHasher.kt`
  - Generate perceptual hash of image
  - Hash metadata (vendor + date + amount)
  - Combine hashes

**2. Duplicate Checker:**
- `app/src/main/java/is/iceveflausnir/skanniapp/utils/DuplicateChecker.kt`
  - Check against local database
  - Check against Firebase (user's invoices)
  - Calculate similarity score
  - Return duplicate candidates

**3. UI Dialog:**
- `app/src/main/java/is/iceveflausnir/skanniapp/ui/components/DuplicateDialog.kt`
  - Show potential duplicates
  - Side-by-side comparison
  - "Keep both" or "Replace" options

**4. Integration:**
- Add check before saving in `InvoiceScannerScreen.kt`
- Show dialog if duplicate found
- User decision affects save behavior

---

### Phase 4: Monthly Summary & Notifications (1-2 dagar)

#### Dependencies:
```gradle
// Firebase Cloud Messaging
implementation "com.google.firebase:firebase-messaging:23.3.1"
```

#### Skrár sem þarf að búa til:

**1. Statistics Calculator:**
- `app/src/main/java/is/iceveflausnir/skanniapp/stats/MonthlyStatsCalculator.kt`
  - Calculate monthly totals
  - Group by category (once implemented)
  - Compare to previous months
  - Generate summary text

**2. Notification Service:**
- `app/src/main/java/is/iceveflausnir/skanniapp/notifications/SkanniMessagingService.kt`
  - Extend FirebaseMessagingService
  - Handle push notifications
  - Local notification display

**3. Notification Scheduler:**
- `app/src/main/java/is/iceveflausnir/skanniapp/notifications/NotificationScheduler.kt`
  - Schedule monthly summaries
  - Tax season reminders (Maí 1)
  - Usage reminders

**4. Summary Screen:**
- `app/src/main/java/is/iceveflausnir/skanniapp/ui/stats/MonthlySummaryScreen.kt`
  - Display statistics
  - Charts (simple bar/line charts)
  - Export summary as PDF/CSV

**5. WorkManager Job:**
- `app/src/main/java/is/iceveflausnir/skanniapp/workers/MonthlyStatsWorker.kt`
  - Calculate stats at end of month
  - Show notification
  - Store in local database

---

### Phase 5: Multi-language (English) (1 dagur)

#### Skrár sem þarf að búa til/uppfæra:

**1. English Strings:**
- `app/src/main/res/values/strings.xml` (enska)
- `app/src/main/res/values-is/strings.xml` (íslenska - move existing)

**2. Language Manager:**
- `app/src/main/java/is/iceveflausnir/skanniapp/utils/LanguageManager.kt`
  - Get/set user language preference
  - Apply language to app

**3. Settings Screen Update:**
- Add language picker í `SettingsScreen.kt`
- Persist language choice
- Restart app to apply

**4. OCR Language Support:**
- Update ML Kit configuration:
  ```kotlin
  val recognizer = TextRecognition.getClient(
      TextRecognizerOptions.Builder()
          .setLanguageHint("en") // or "is"
          .build()
  )
  ```

---

## 🌐 WEB DASHBOARD - Hvað þarf að útfæra

### Phase 1: Store Template Manager (2-3 dagar)

#### React Components sem þarf að búa til:

**1. Template List:**
- `src/components/admin/StoreTemplateList.jsx`
  - Display all templates
  - Search & filter
  - Add new template button
  - Edit/delete actions

**2. Template Editor:**
- `src/components/admin/StoreTemplateEditor.jsx`
  - Form fyrir store details
  - Identifier tags input
  - Field pattern editor (regex)
  - Logo upload
  - Preview pane

**3. Pattern Tester:**
- `src/components/admin/PatternTester.jsx`
  - Upload sample receipt
  - Test template patterns
  - Show matches visually
  - Adjust patterns in real-time

**4. Firebase Integration:**
- `src/services/storeTemplateService.js`
  - CRUD operations
  - Load templates
  - Save to Firestore `/store_templates`

**5. Admin Route:**
- Add to `src/App.jsx`:
  ```jsx
  <Route path="/admin/templates" component={StoreTemplateManager} />
  ```

---

### Phase 2: Bókhald Export (2-3 dagar)

#### React Components:

**1. Export Dashboard:**
- `src/components/accounting/ExportDashboard.jsx`
  - Format selector (Navision / SAF-T / CSV)
  - Date range picker
  - User/company selector
  - Export button
  - Download history

**2. Account Code Mapper:**
- `src/components/accounting/AccountCodeMapper.jsx`
  - Map categories to account codes
  - Import code list from file
  - Save mappings to Firestore
  - Auto-suggestion system

**3. Export Services:**
- `src/services/exportService.js`
  - `generateNavisionExport(invoices, mappings)`
  - `generateSAFT(invoices, mappings)`
  - `generateCSV(invoices)`
  - Download file generation

**4. Navision Format:**
```javascript
// Format:
// Account,Date,Description,Amount,VAT
// 4100,2025-10-23,"Bónus - Groceries",1234.50,246.90
```

**5. SAF-T XML Format:**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<AuditFile xmlns="urn:StandardAuditFile-Taxation:IS">
  <Header>...</Header>
  <GeneralLedgerEntries>
    <Entry>...</Entry>
  </GeneralLedgerEntries>
</AuditFile>
```

**6. Account Code Storage:**
```
/account_mappings/{userId or companyId}
  - mappings: {
      "groceries": "4100",
      "fuel": "6100",
      ...
    }
```

---

### Phase 3: Statistics Dashboard (2 dagar)

#### React Components:

**1. Statistics Overview:**
- `src/components/stats/StatsDashboard.jsx`
  - Total users
  - Total invoices scanned
  - Active users (last 30 days)
  - Storage used
  - Charts & graphs

**2. User Statistics:**
- `src/components/stats/UserStats.jsx`
  - Per-user breakdown
  - Invoices scanned per user
  - Last activity
  - Storage per user
  - Top users table

**3. Charts:**
- Using `recharts` library:
```bash
npm install recharts
```
- `src/components/stats/InvoiceChart.jsx` - Bar chart
- `src/components/stats/CategoryPieChart.jsx` - Pie chart
- `src/components/stats/TimelineChart.jsx` - Line chart

**4. Email Service:**
- `src/services/emailService.js`
  - Send monthly summaries via email
  - Use SendGrid or Firebase Functions
  - HTML email templates

**5. Firebase Functions:**
- `functions/src/scheduledEmails.ts`
  ```typescript
  export const sendMonthlySummaries = functions
    .pubsub
    .schedule('0 9 1 * *') // First day of month, 9 AM
    .onRun(async (context) => {
      // Send email to all users
    });
  ```

---

### Phase 4: Multi-language (English) (1 dagur)

#### Setup:

**1. Install i18n:**
```bash
npm install react-i18next i18next
```

**2. Translation Files:**
- `src/locales/en/translation.json`
- `src/locales/is/translation.json`

**3. i18n Configuration:**
- `src/i18n.js`
```javascript
import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import en from './locales/en/translation.json';
import is from './locales/is/translation.json';

i18n
  .use(initReactI18next)
  .init({
    resources: {
      en: { translation: en },
      is: { translation: is }
    },
    lng: 'is',
    fallbackLng: 'is'
  });
```

**4. Language Switcher:**
- `src/components/common/LanguageSwitcher.jsx`
  - Toggle between EN/IS
  - Persist in localStorage

**5. Update All Components:**
- Replace hardcoded strings with `t('key')`
```jsx
import { useTranslation } from 'react-i18next';

function MyComponent() {
  const { t } = useTranslation();
  return <h1>{t('welcome')}</h1>;
}
```

---

## 📅 TÍMAÁÆTLUN

### Vika 1: Android Foundation
- **Dagur 1-2:** Offline Mode + Room Database setup
- **Dagur 3:** Sync service + WorkManager
- **Dagur 4:** Store Templates logic
- **Dagur 5:** Duplicate detection

### Vika 2: Android Features + Web Start
- **Dagur 1:** Monthly summary + notifications
- **Dagur 2:** Multi-language (app)
- **Dagur 3-4:** Web: Store template manager
- **Dagur 5:** Web: Template tester

### Vika 3: Web Dashboard
- **Dagur 1-2:** Bókhald export (Navision + SAF-T)
- **Dagur 3:** Account code mapper
- **Dagur 4:** Statistics dashboard
- **Dagur 5:** Multi-language (web)

### Vika 4: Integration & Testing
- **Dagur 1-2:** End-to-end testing
- **Dagur 3:** Bug fixes
- **Dagur 4:** Performance optimization
- **Dagur 5:** Documentation + deployment

---

## 🎯 PRIORITY ORDER

### High Priority (Verða strax gagnleg):
1. ⭐ Offline Mode + Sync
2. ⭐ Store Templates
3. ⭐ Duplicate Detection

### Medium Priority (Bæta user experience):
4. 📊 Statistics Dashboard (web)
5. 📧 Monthly summaries
6. 🌍 Multi-language

### Lower Priority (Nice to have):
7. 💼 Bókhald export
8. 🔔 Advanced notifications

---

## 🔧 TECHNICAL NOTES

### Firebase Collections sem þarf að bæta við:

```
/store_templates/{storeId}
/account_mappings/{userId}
/user_statistics/{userId}/{month}
/sync_queue/{userId}/{itemId}
```

### Permissions sem þarf:

**Android Manifest:**
```xml
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```

### Firebase Security Rules Update:

```javascript
// Store templates - admin only
match /store_templates/{templateId} {
  allow read: if request.auth != null;
  allow write: if request.auth.token.role == 'admin';
}

// Account mappings - user or accountant
match /account_mappings/{userId} {
  allow read, write: if request.auth.uid == userId 
                     || request.auth.token.role == 'accountant';
}
```

---

## 📝 TESTING CHECKLIST

### Android App:
- [ ] Offline mode: Save invoice without internet
- [ ] Sync: Restore internet, verify auto-sync
- [ ] Store detection: Test with receipts from different stores
- [ ] Duplicate detection: Scan same receipt twice
- [ ] Notifications: Verify monthly summary appears
- [ ] Multi-language: Switch language, verify all strings

### Web Dashboard:
- [ ] Template manager: Create, edit, delete template
- [ ] Pattern tester: Upload receipt, verify matches
- [ ] Navision export: Generate file, verify format
- [ ] SAF-T export: Validate XML structure
- [ ] Statistics: Verify correct calculations
- [ ] Multi-language: Switch language, verify translations

---

## 🚀 DEPLOYMENT

### Android:
1. Update version in `app/build.gradle`
2. Build release APK: `./gradlew assembleRelease`
3. Sign APK with upload keystore
4. Upload to Google Play Console
5. Roll out to 10% → 50% → 100%

### Web Dashboard:
1. Build production: `npm run build`
2. Deploy to Firebase Hosting: `firebase deploy --only hosting`
3. Verify deployment
4. Monitor for errors

---

## 📞 SUPPORT & MAINTENANCE

### Regular Tasks:
- Weekly: Check sync queue for stuck items
- Monthly: Review store template accuracy
- Quarterly: Update account code mappings
- Yearly: Tax season preparation (April)

### Monitoring:
- Firebase Analytics: Track usage
- Crashlytics: Monitor app crashes
- Cloud Functions logs: Check email sending
- Sync success rate: Track offline reliability

---

**Developed by Ice Veflausnir** 🇮🇸
