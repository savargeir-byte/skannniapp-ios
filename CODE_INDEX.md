# 📚 SkanniApp - Code Index & Architecture Map

**Version:** 1.0.42  
**Last Updated:** October 25, 2025  
**Purpose:** Comprehensive index of all functionality and code locations

---

## 🆕 Latest Updates (v1.0.42)

### Item Summary Feature
**Added:** October 25, 2025

**Overview:**
Automatic extraction and intelligent summarization of purchased items from receipt scans. Shows what was bought in a concise, Icelandic-formatted summary.

**Key Components:**
- **Enhanced Item Detection:** Section-aware parsing with improved filtering (20 items max)
- **Smart Summary Generation:** Three formatting modes based on item count
- **Full Integration:** Database, Firestore sync, and data model updates

**Example Output:**
- Few items: "Mjólk, Brauð, Smjör"
- Medium items: "Mjólk, Brauð, Smjör, Ostur, Kaffi og 5 vörur til viðbótar"
- Many items: "Mjólk, Brauð, Smjör o.fl. (15 vörur)"

**Files Modified:**
- `IcelandicInvoiceParser.kt` - Enhanced findItems(), added createItemsSummary()
- `LocalInvoice.kt` - Added itemsSummary field
- `AppDatabase.kt` - Migration 3→4 for schema update
- `InvoiceRepository.kt` - Firestore sync support
- `MainActivity.kt` - Integration point
- `build.gradle` - Version bump to 42

**Database Migration:**
```sql
-- Migration 3 to 4
ALTER TABLE invoices ADD COLUMN itemsSummary TEXT
```

**Documentation:** See `RELEASE_NOTES_v1.0.42.md` for full details

---

## 🗺️ Architecture Overview

### Layer Structure
```
Presentation Layer (UI)
    ↓
Business Logic Layer (ViewModels, Parsers)
    ↓
Data Layer (Repositories)
    ↓
Storage Layer (Room Database, Firebase)
```

---

## 📂 File Organization

### 🎯 Core Application Files

#### `MainActivity.kt`
**Location:** `app/src/main/java/is/iceveflausnir/skanniapp/MainActivity.kt`  
**Lines:** 705 total  
**Purpose:** Main navigation hub and app entry point

**Key Responsibilities:**
- Navigation between screens (home, overview, form, scanner, settings, notifications, auth)
- OCR processing orchestration (ML Kit + AI OCR)
- Invoice saving with duplicate detection
- Firebase sync coordination

**Navigation Routes:**
```kotlin
"home"          → SkanniHomeScreen
"overview"      → OverviewScreen  
"form"          → InvoiceFormScreen
"scanner"       → InvoiceScannerScreen
"settings"      → SettingsScreen
"notifications" → NotificationScreen
"auth"          → AuthScreen
"about"         → AboutScreen
"help"          → HelpScreen
```

**Critical Functions:**
- `ocrFromUri(uri: Uri)` - Lines 114-124 - ML Kit OCR processing
- `normalizeDate(input: String)` - Lines 105-107 - Date normalization
- Duplicate detection - Lines 260-280
- AI OCR comparison - Lines 320-350

---

### 🖼️ UI Layer

#### Home Screen
**File:** `ui/SkanniHomeScreen.kt`  
**Lines:** 606 total  
**Features:**
- Gradient background design
- Notification icon (line 159)
- Settings menu (line 168)
- Scan button with animation
- Export actions (CSV, JSON)

#### Scanner Screen  
**File:** `ui/scanner/InvoiceScannerScreen.kt`  
**Lines:** 917 total  
**Features:**
- CameraX integration
- Real-time preview
- Edge detection
- Auto-capture
- Flash control

#### Overview Screen
**File:** `ui/OverviewScreen.kt`  
**Purpose:** Display invoices by month
**Features:**
- Month selector
- Statistics (total, VAT)
- Invoice list with details
- Edit/Delete actions
- Export buttons

#### Notification Screen
**File:** `ui/notifications/NotificationScreen.kt`  
**Lines:** 318 total  
**Features:**
- Real-time notification list
- Badge count
- Mark as read
- Delete actions
- Type-based icons and colors

---

### 🧠 OCR & Parsing Layer

#### IcelandicInvoiceParser
**File:** `utils/IcelandicInvoiceParser.kt`  
**Lines:** 1220+ total  
**Purpose:** Parse OCR text into structured invoice data

**Vendor List:** Lines 46-85
- 200+ Icelandic vendors
- Categories: Grocery, Restaurants, Gas stations, Tech stores, etc.
- Recently added: Sýn, TMC Bifreiðaverkstæði

**Amount Patterns:** Lines 90-145
- 40+ regex patterns for total amounts
- Supports: "Samtals", "Total", "ISK með VSK"
- Lines 129-132: NEW patterns for "Samtals ISK með VSK"

**VAT Patterns:** Lines 150-165
- 24% and 11% VAT detection
- "VSK-upphæð" patterns (lines 156-158)
- Generic VAT patterns

**Date Patterns:** Lines 167-172
**Invoice Number Patterns:** Lines 174-191

**Item Summary Feature (NEW v1.0.42):**
- **findItems()** - Lines 1127-1185
  - Section-aware parsing (detects item headers/totals)
  - Filters invalid lines (separators, too short/long, numbers-only)
  - Detects headers: "vara", "vörur", "lýsing", "prís"
  - Stops at totals: "samtals", "alls", "vsk"
  - Returns up to 20 items with prices
  - Logging: 🛒 🛍️ 📋

- **createItemsSummary()** - Lines ~1190-1240
  - Creates Icelandic summary based on item count
  - Cleans item names (removes prices/quantities)
  - Three formats: all items / first 5 + count / first 3 + count
  - Returns: "Mjólk, Brauð, Smjör o.fl. (X vörur)"

**ParsedInvoice Data Class:** Lines 210-220
```kotlin
data class ParsedInvoice(
    val vendor: String,
    val amount: Double,
    val vat: Double,
    val invoiceNumber: String,
    val date: String,
    val items: List<String> = emptyList(),
    val itemsSummary: String = "",  // NEW v1.0.42
    val confidence: Float = 0f,
    val vat24: Double = 0.0,
    val vat11: Double = 0.0
)
```

**Key Functions:**
- `parseInvoiceText(text: String)` - Main parsing entry point
- `extractVendor(text: String)` - Vendor detection
- `extractAmount(text: String)` - Amount extraction
- `extractVat(text: String)` - VAT extraction
- `findItems(text: String)` - Item list extraction (NEW)
- `createItemsSummary(items: List<String>)` - Summary generation (NEW)

#### AiOcrProcessor
**File:** `ocr/AiOcrProcessor.kt`  
**Lines:** 159 total  
**Purpose:** OpenAI Vision API integration

**Configuration:**
- API Key: From `BuildConfig.OPENAI_API_KEY`
- Model: `gpt-4o-mini` (default)
- Base URL: `https://api.openai.com/v1`

**Functions:**
- `processImage(bitmap: Bitmap)` - Send image to OpenAI
- `reduceBitmap()` - Resize image to 1280px
- `bitmapToBase64()` - Convert to base64

**Location in Flow:**
- Called from MainActivity line ~310
- Runs in parallel with ML Kit OCR
- Results compared for learning

#### AdvancedOcrProcessor  
**File:** `ocr/AdvancedOcrProcessor.kt`
**Purpose:** Tesseract OCR integration (Icelandic language)

---

### 💾 Data Layer

#### Notification Models
**File:** `model/Notification.kt`  
**Lines:** 92 total

**Data Class:**
```kotlin
data class Notification(
    val id: String,
    val userId: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val read: Boolean,
    val createdAt: Date,
    val readAt: Date?,
    val sentBy: String?,
    val sentByEmail: String?
)
```

**Enum:** NotificationType (7 types)
- INFO, WARNING, SUCCESS, ERROR, INVOICE, REPORT, REMINDER

#### Invoice Models
**File:** `model/InvoiceRecord.kt`  
**Lines:** 30 total

**Data Class:**
```kotlin
data class InvoiceRecord(
    val id: Long,
    val date: String,
    val monthKey: String,
    val vendor: String,
    val amount: Double,
    val vat: Double,
    val vat24: Double,
    val vat11: Double,
    val imagePath: String?,
    val invoiceNumber: String?,
    val categoryId: String?,
    val ocrText: String?,
    val cloudImageUrl: String?,
    val cloudSyncStatus: CloudSyncStatus
)
```

#### Database Entities
**File:** `database/entities/LocalInvoice.kt`  
**Lines:** 60 total  
**Purpose:** Room database entity for offline storage

**Fields:**
- Core: `id`, `vendorName`, `date`, `amount`, `vat`, `totalAmount`
- VAT Breakdown: `vat24`, `vat11`
- Metadata: `invoiceNumber`, `category`, `notes`
- **Items (NEW v1.0.42):** `itemsSummary` - Short summary of purchased items
- Images: `imageUri`, `imageLocalPath`
- OCR Status: `ocrStatus`, `ocrError`
- Duplicate Detection: `imageHash`, `metadataHash`
- Sync: `synced`, `syncAttempts`, `lastSyncAttempt`, `syncError`
- Timestamps: `createdAt`, `updatedAt`
- User: `userId`

**Database Version:** 4 (updated in v1.0.42)

**Migrations:**
- Version 2→3: Added OCR status, VAT breakdown
- **Version 3→4 (NEW):** Added itemsSummary field

**File:** `database/AppDatabase.kt`  
**Purpose:** Room database configuration

```kotlin
@Database(
    entities = [LocalInvoice::class, SyncQueue::class],
    version = 4,  // Updated in v1.0.42
    exportSchema = true
)
```

**Migrations:**
```kotlin
// Migration 3 to 4: Add items summary
private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE invoices ADD COLUMN itemsSummary TEXT")
    }
}
```
- All invoice data
- `imageHash` - For duplicate detection
- `metadataHash` - For duplicate detection
- `synced` - Cloud sync status

---

### 🗄️ Repository Layer

#### NotificationRepository
**File:** `repository/NotificationRepository.kt`  
**Lines:** 200+ total  
**Purpose:** Firebase Firestore integration for notifications

**Functions:**
- `getNotificationsFlow()` - Real-time notification stream
- `getUnreadCountFlow()` - Real-time unread count
- `markAsRead(id)` - Mark single as read
- `markAllAsRead()` - Mark all as read
- `deleteNotification(id)` - Delete single
- `deleteAllRead()` - Delete all read

**Firestore Collection:** `"notifications"`  
**Query Filter:** `whereEqualTo("userId", currentUserId)`

#### InvoiceRepository
**File:** `repository/InvoiceRepository.kt`  
**Lines:** 505 total  
**Purpose:** Room database + Firebase sync + Real-time updates

**Key Features:**
- Offline-first architecture
- Real-time Firestore sync
- Automatic conflict resolution
- Background upload queue

**DAO:** `InvoiceDao` - 30+ database queries

**Functions:**
- `saveInvoice()` - Save to local DB
- `getAllInvoices()` - Get all from DB
- `syncToFirebase()` - Upload to cloud with itemsSummary (v1.0.42)
- `observeInvoicesFromFirestore()` - Real-time listener with itemsSummary support
- `observeAllInvoices()` - Merged local + remote stream
- `uploadImageToStorage()` - Firebase Storage with correct bucket
- Background sync via WorkManager

**Firestore Document Structure (Updated v1.0.42):**
```kotlin
hashMapOf(
    "vendorName" to invoice.vendorName,
    "amount" to invoice.amount,
    "vat" to invoice.vat,
    "totalAmount" to invoice.totalAmount,
    "invoiceNumber" to invoice.invoiceNumber,
    "itemsSummary" to invoice.itemsSummary,  // NEW
    "imageUrl" to imageUrl,
    // ... other fields
)
```

**Logging:**
- 🪣 Bucket name verification
- 🔗 Image path logging
- 🔄 Merge operations
- ✅ Sync completion

---

### 🔥 Firebase Integration

#### FirebaseDataService
**File:** `firebase/FirebaseDataService.kt`  
**Lines:** 554 total  
**Purpose:** Firestore CRUD operations

**Collections:**
- `users/{userId}/invoices/{invoiceId}`
- `notifications`

**Functions:**
- `uploadInvoice()` - Save invoice to Firestore
- `uploadImage()` - Save image to Storage
- `performFullSync()` - Sync all local invoices

#### FirebaseAuthService
**File:** `firebase/FirebaseAuthService.kt`  
**Purpose:** Google Sign-In authentication

---

### 🛠️ Utility Layer

#### ImageEnhancementUtil
**File:** `utils/ImageEnhancementUtil.kt`  
**Purpose:** Pre-process images for better OCR

**Functions:**
- `enhanceForOCR()` - Main enhancement pipeline
- Histogram equalization
- Sharpening
- Noise reduction
- Perspective correction

#### DuplicateChecker
**File:** `utils/DuplicateChecker.kt`  
**Purpose:** Detect duplicate invoices

**Detection Methods:**
1. Image hash comparison (perceptual hashing)
2. Metadata hash (vendor + amount + date)
3. Fuzzy matching with thresholds

**Usage:** MainActivity lines 260-280

#### CsvExporter / JsonExporter
**Files:** `utils/CsvExporter.kt`, `utils/JsonExporter.kt`  
**Purpose:** Export invoices to CSV/JSON

---

## 🔑 Critical Configuration Files

### build.gradle
**Location:** `app/build.gradle`  
**Key Settings:**
- Line 27-28: `versionCode 41`, `versionName "1.0.41"`
- Lines 15-17: OpenAI API key configuration
- Lines 150-157: Firebase dependencies
- Line 152: `firebase-messaging-ktx` (NEW)

### google-services.json
**Location:** `app/google-services.json`  
**Firebase Project:** `iceveflausnir`  
**Package Names:**
- `io.github.saeargeir.skanniapp` (legacy)
- `is.iceveflausnir.skanniapp` (current)

### openai.properties
**Location:** `openai.properties` (root)  
**Content:**
```properties
OPENAI_API_KEY=sk-proj-...
OPENAI_MODEL=gpt-4o-mini
OPENAI_BASE_URL=https://api.openai.com/v1
```
⚠️ **IGNORED by Git** - Never commit!

---

## 🎯 Feature Implementation Map

### OCR Processing Flow
```
User captures image
    ↓
InvoiceScannerScreen.kt (line 200+)
    → CameraX captures bitmap
    ↓
MainActivity.kt onResult callback (line 145)
    → Save image to storage
    ↓
ML Kit OCR (line 180)
    → TextRecognition.getClient().process()
    ↓
AI OCR (parallel, line 310)
    → AiOcrProcessor.processImage()
    ↓
IcelandicInvoiceParser.parseInvoiceText()
    → Extract vendor, amount, VAT, date
    ↓
Duplicate Detection (line 260)
    → DuplicateChecker.findDuplicates()
    ↓
Save to Database
    → InvoiceRepository.saveInvoice()
    ↓
Firebase Sync (line 340)
    → FirebaseDataService.uploadInvoice()
```

### Notification System Flow
```
Dashboard sends notification
    ↓
Firestore collection: "notifications"
    ↓
NotificationRepository.getNotificationsFlow()
    → Real-time listener
    ↓
NotificationViewModel
    → StateFlow<List<Notification>>
    ↓
NotificationScreen.kt
    → Display in UI
```

---

## 🚨 Critical Code Sections - DO NOT MODIFY

### 1. OCR Processing Chain
**Files to be careful with:**
- `MainActivity.kt` lines 145-400 (OCR flow)
- `IcelandicInvoiceParser.kt` (entire file)
- `AiOcrProcessor.kt` (entire file)

**Why:** These orchestrate the core OCR → parsing → saving flow. Changes can break invoice capture.

### 2. Firebase Authentication
**Files:**
- `firebase/FirebaseAuthService.kt`
- `ui/auth/AuthScreen.kt`

**Why:** Auth gates all cloud features. Breaking this locks users out.

### 3. Database Schema
**Files:**
- `database/entities/LocalInvoice.kt`
- `database/dao/InvoiceDao.kt`
- `database/AppDatabase.kt`

**Why:** Schema changes require migrations. Breaking schema = data loss.

### 4. Navigation Logic
**File:** `MainActivity.kt` lines 75-630
**Why:** All screen navigation flows through here. Changes can trap users.

---

## 📝 Common Modification Patterns

### Adding a New Vendor
**File:** `utils/IcelandicInvoiceParser.kt`  
**Location:** Lines 46-85 (icelandicVendors list)
```kotlin
// Add to appropriate category
"NewVendor", "Another Vendor",
```

### Adding Amount/VAT Pattern
**File:** `utils/IcelandicInvoiceParser.kt`  
**Locations:**
- Amount patterns: Lines 90-145
- VAT patterns: Lines 150-165
```kotlin
Pattern.compile("your_pattern_here", Pattern.CASE_INSENSITIVE),
```

### Adding Navigation Route
**File:** `MainActivity.kt`
**Steps:**
1. Add nav state: `navScreen == "newscreen"` 
2. Create composable call
3. Add navigation callbacks in calling screens

### Adding Notification Type
**File:** `model/Notification.kt`  
**Location:** Lines 45-50 (NotificationType enum)
```kotlin
NEW_TYPE("new_type"),
```

---

## 🔍 Debugging Entry Points

### OCR Issues
**Log Tag:** `"Main"`, `"IcelandicInvoiceParser"`, `"AiOcrProcessor"`  
**Files to check:**
- MainActivity.kt (search for "Log.d")
- IcelandicInvoiceParser.kt (search for "Log.d")

### Database Issues
**Log Tag:** `"InvoiceRepository"`, `"AppDatabase"`  
**Files to check:**
- repository/InvoiceRepository.kt
- database/dao/InvoiceDao.kt

### Firebase Issues  
**Log Tag:** `"FirebaseDataService"`, `"NotificationRepository"`
**Files to check:**
- firebase/FirebaseDataService.kt
- repository/NotificationRepository.kt

---

## 📊 Performance Critical Sections

### 1. Image Processing
**File:** `utils/ImageEnhancementUtil.kt`  
**Impact:** Direct effect on OCR speed
**Optimization:** Already optimized with bitmap scaling

### 2. Database Queries
**File:** `database/dao/InvoiceDao.kt`  
**Impact:** UI responsiveness in overview screen
**Optimization:** Indexed queries, Flow-based

### 3. Firebase Sync
**File:** `firebase/FirebaseDataService.kt`  
**Impact:** Network usage and battery
**Optimization:** Batch uploads, background workers

---

## 🎨 UI Component Reusability

### Reusable Components
**Location:** `ui/components/`

**DuplicateWarningDialog.kt**
- Shows duplicate candidates
- Used in: MainActivity (line ~630)

**SyncStatusIndicator.kt**
- Shows offline invoices count
- Used in: SkanniHomeScreen

---

## 🧪 Testing Entry Points

### Unit Tests
**Location:** `app/src/test/java/`
**Coverage:** 56 tests passing
**Key tests:**
- DuplicateDetectionTest.kt
- InvoiceCategoryTest.kt
- ParsingTest.kt

### Manual Test Scenarios
1. **OCR Test:** Scan known invoice, verify parsing
2. **Duplicate Test:** Scan same invoice twice
3. **Offline Test:** Disable network, scan invoice
4. **Notification Test:** Send notification from Dashboard

---

## 📈 Version History

### v1.0.41 (Current)
- ✅ Notification system with Dashboard integration
- ✅ OpenAI Vision API integration
- ✅ Enhanced parsing for Sýn, TMC vendors

### v1.0.40
- ✅ UI improvements
- ✅ About/Help screens

### v1.0.39
- ✅ Room Database integration
- ✅ Offline-first architecture

---

## 🚀 Future Development Guidelines

### Before Adding New Features:
1. ✅ Check this index for existing similar functionality
2. ✅ Review navigation flow in MainActivity
3. ✅ Check if Firebase schema changes needed
4. ✅ Update this index file
5. ✅ Add appropriate logging
6. ✅ Test offline behavior

### Before Modifying Existing Code:
1. ⚠️ Check "Critical Code Sections" above
2. ⚠️ Review all usages with `list_code_usages` tool
3. ⚠️ Test OCR flow end-to-end
4. ⚠️ Test with offline mode
5. ⚠️ Update this index if architecture changes

---

## 📞 Key Integration Points

### Dashboard → Mobile
- **Notifications:** Firestore collection `"notifications"`
- **Invoices:** Firestore collection `"users/{uid}/invoices"`

### Mobile → Dashboard  
- **Upload invoices:** FirebaseDataService.uploadInvoice()
- **Upload images:** FirebaseDataService.uploadImage()

---

**This index should be updated with every major feature addition or architectural change.**

**Last updated by:** AI Assistant  
**Next review:** When adding new major feature
