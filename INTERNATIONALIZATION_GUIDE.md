# 🌍 Tvötungumálakerfi - Íslenska & English Implementation Guide

## 🎯 **HVAÐ ÞARF AÐ GERA:**

Það er núna **language selector í Settings** en það er ekkert kerfi fyrir tvö tungumál. Hér er hvað þarf að gera:

---

## 📋 **1. BÚA TIL STRINGS RESOURCE FILES**

### **strings.xml (Default - Íslenska)**
```xml
<resources>
    <string name="app_name">SkanniApp</string>
    <string name="welcome">Velkomin í nótuskanna!</string>
    <string name="menu">Valmynd</string>
    <string name="overview">Yfirlit</string>
    <string name="my_receipts">Mínir reikningar</string>
    <string name="scan">Skanna</string>
    <string name="export">Útflutningur</string>
    <string name="help">Hjálp</string>
    <string name="logout">Skrá út</string>
    <string name="settings">Stillingar</string>
    <!-- Og fleiri... -->
</resources>
```

### **strings.xml (English - values-en)**
```xml
<resources>
    <string name="app_name">SkanniApp</string>
    <string name="welcome">Welcome to receipt scanner!</string>
    <string name="menu">Menu</string>
    <string name="overview">Overview</string>
    <string name="my_receipts">My Receipts</string>
    <string name="scan">Scan</string>
    <string name="export">Export</string>
    <string name="help">Help</string>
    <string name="logout">Sign Out</string>
    <string name="settings">Settings</string>
    <!-- Og fleiri... -->
</resources>
```

---

## 🔧 **2. BÚA TIL SETTINGSMANAGER**

```kotlin
// utils/SettingsManager.kt
object SettingsManager {
    private const val PREFS_NAME = "skanni_settings"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_THEME = "theme"
    
    fun getLanguage(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "is") ?: "is"
    }
    
    fun setLanguage(context: Context, language: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language)
            .apply()
        
        // Update app locale immediately
        updateLocale(context, language)
    }
    
    private fun updateLocale(context: Context, languageCode: String) {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)
        
        val config = Configuration()
        config.setLocale(locale)
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }
}
```

---

## 🎨 **3. BREYTA ÖLLUM HARD-CODED TEXTUM**

### **Núverandi vandamál:**
```kotlin
// RANGT - Hard-coded texti
Text("Valmynd")
Text("Yfirlit")
Text("Mínir reikningar")
```

### **Rétt útfærsla:**
```kotlin
// RÉTT - Nota stringResource
Text(stringResource(R.string.menu))
Text(stringResource(R.string.overview))
Text(stringResource(R.string.my_receipts))
```

---

## 📁 **4. FOLDER STRUCTURE ÞARF AÐ VERA:**

```
app/src/main/res/
├── values/
│   └── strings.xml          # Íslenska (default)
├── values-en/
│   └── strings.xml          # English
└── values-is/
    └── strings.xml          # Explicit Íslenska
```

---

## 🔄 **5. ACTIVITY CONTEXT UPDATE**

```kotlin
// MainActivity.kt - onCreate()
override fun onCreate(savedInstanceState: Bundle?) {
    // Apply saved language before UI creation
    val savedLanguage = SettingsManager.getLanguage(this)
    SettingsManager.updateLocale(this, savedLanguage)
    
    super.onCreate(savedInstanceState)
    // Rest of onCreate...
}
```

---

## 📱 **6. COMPOSABLE UPDATES NEEDED**

### **MenuScreen.kt:**
```kotlin
// FYRIR:
Text("Valmynd")
Text("Valmöguleikar")

// EFTIR:
Text(stringResource(R.string.menu))
Text(stringResource(R.string.menu_options))
```

### **SkanniHomeScreen.kt:**
```kotlin
// FYRIR: 
Text("Íslenski reikningaskannarinn")

// EFTIR:
Text(stringResource(R.string.app_description))
```

---

## 🎯 **7. COMPLETE IMPLEMENTATION STEPS:**

### **Step 1: Create SettingsManager**
- Búa til `utils/SettingsManager.kt`
- SharedPreferences fyrir language storage
- Locale update functionality

### **Step 2: Create String Resources**
- `values/strings.xml` (íslenska)
- `values-en/strings.xml` (english)
- Þýða alla texta úr UI

### **Step 3: Update All UI Files**
- Replace hard-coded strings með `stringResource()`
- Update öll `.kt` files í ui/ möppunni

### **Step 4: Test Language Switching**
- Settings screen virkar
- App restart preserved language
- All text changes correctly

---

## 📊 **ÁÆTLAÐIR SKRÁR SEM ÞARF AÐ BREYTA:**

### **Nýjar skrár:**
- `utils/SettingsManager.kt`
- `res/values-en/strings.xml`

### **Breyta þarf:**
- `res/values/strings.xml` (add all strings)
- `ui/MenuScreen.kt`
- `ui/SkanniHomeScreen.kt`
- `ui/NoteListScreen.kt`
- `ui/OverviewScreen.kt`
- `ui/HelpScreen.kt`
- `ui/settings/SettingsScreen.kt`
- `ui/auth/AuthScreen.kt`
- `ui/scanner/InvoiceScannerScreen.kt`
- `ui/batch/BatchManagementScreen.kt`
- `MainActivity.kt`

### **Áætlaður tími:**
- **2-3 klst** fyrir full implementation
- **~50-80 strings** þarf að þýða
- **~12 skrár** þarf að uppfæra

---

## 🚀 **NÆSTU SKREF:**

1. **Búa til SettingsManager** fyrst
2. **Create string resources** með öllum textum
3. **Update eina skrá í einu** (byrja á MenuScreen)
4. **Test og debug** language switching
5. **Polish og optimization**

**Það er mikil vinna en virkar vel þegar það er búið! 🌟**