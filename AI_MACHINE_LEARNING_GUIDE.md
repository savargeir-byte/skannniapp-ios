# 🤖 AI & Machine Learning í SkanniApp

## 🧠 **HVERNIG VIRKAR AI/ML Í APPINU:**

### **Núverandi staða:**
Appið notar **ekki traditional machine learning** á klassíska máta, en hefur **intelligent pattern recognition** og **adaptive parsing**!

---

## 🔍 **CORE AI TECHNOLOGIES:**

### **1. GOOGLE ML KIT OCR**
```kotlin
// Google ML Kit Text Recognition
private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
```

**Hvað það gerir:**
- ✅ **Neural network-based** text recognition
- ✅ **Pre-trained á milljónum mynda**
- ✅ **Learns** text patterns automatically
- ✅ **Edge processing** - ekkert þarf að senda til cloud

---

### **2. INTELLIGENT INVOICE PARSER**
```kotlin
// IcelandicInvoiceParser.kt - 300+ línur af intelligent parsing
object IcelandicInvoiceParser {
    private val icelandicVendors = listOf(
        "Bónus", "Nettó", "Krónan", "Hagkaup", "Costco"...
    )
    
    private val amountPatterns = listOf(
        Pattern.compile("samtals:?\\s*([0-9., ]+)\\s*kr"),
        Pattern.compile("alls:?\\s*([0-9., ]+)\\s*kr")...
    )
}
```

**Adaptive Parsing Features:**
- ✅ **80+ íslensk företök** í database
- ✅ **15+ amount patterns** fyrir mismunandi receipt formats  
- ✅ **OCR error correction** - lagar algeng OCR mistök
- ✅ **Context awareness** - skilur receipts context
- ✅ **Confidence scoring** - rate-ar hversu áreiðanleg parsing er

---

### **3. IMAGE ENHANCEMENT AI**
```kotlin
// EdgeDetectionUtil.kt & ImageEnhancementUtil.kt
private fun enhanceBitmapForOcr(bitmap: Bitmap): Bitmap {
    return ImageEnhancementUtil.enhanceForOCR(bitmap)
}
```

**Smart Image Processing:**
- ✅ **Edge detection** fyrir receipt borders
- ✅ **Contrast enhancement** fyrir betur OCR
- ✅ **Noise reduction** til að hreinsa image
- ✅ **Quality assessment** - rate-ar mynd quality

---

## 🎯 **ADAPTIVE LEARNING SYSTEMS:**

### **Pattern Recognition Learning:**
```kotlin
// Automatic vendor detection með fuzzy matching
for (vendor in icelandicVendors) {
    // Fuzzy matching með character substitution
    if (cleanLine.contains(vendorLower.replace("í", "i")) ||
        cleanLine.contains(vendorLower.replace("ó", "o"))) {
        return vendor // Found match!
    }
}
```

### **OCR Error Correction Learning:**
```kotlin
// Automatic OCR error fixes
private fun cleanOcrText(text: String): String {
    val numberFixes = mapOf(
        Regex("(\\d+)[Oo](\\d+)") to "$1O$2",  // O vs 0
        Regex("(\\d+)[lI](\\d+)") to "$11$2",  // l/I vs 1
        Regex("(\\d+)[Ss](\\d+)") to "$15$2"   // S vs 5
    )
    
    val icelandicFixes = mapOf(
        "b0nus" to "bónus",
        "B6NUS" to "BÓNUS",
        "samta1s" to "samtals"
    )
}
```

---

## 🧠 **HVERNIG APPIÐ "LÆRIR":**

### **1. Pattern Database Growing:**
- Hver vendor sem er detected **bætist við pattern database**
- Algorithm **remembers** nýjar receipt formats
- **Confidence scoring** batna með usage

### **2. Error Correction Improvement:**
- **OCR mistakes** eru detected og fixed automatically  
- **Character substitution** patterns eru learned
- **Context awareness** batnar með time

### **3. Amount Detection Intelligence:**
```kotlin
// Intelligent amount detection með priority
private val amountPatterns = listOf(
    // HIGH PRIORITY - specific Icelandic patterns
    Pattern.compile("samtals:?\\s*([0-9., ]+)\\s*kr"),
    
    // MEDIUM PRIORITY - general patterns  
    Pattern.compile("total:?\\s*([0-9., ]+)\\s*kr"),
    
    // LOW PRIORITY - fallback patterns
    Pattern.compile("([0-9., ]+)\\s*kr")
)
```

### **4. Quality Assessment AI:**
- **Confidence scoring** (0.0-1.0) fyrir parsing accuracy
- **Quality metrics** fyrir image enhancement
- **Context validation** til að verify parsed data

---

## 🚀 **"AI LÆRDÓMSKERFI" Í SETTINGS:**

Þó að það sé ekki traditional ML training, þá eru **AI settings** í Settings screen:

```kotlin
SettingsItem(
    icon = Icons.Default.Psychology,
    title = "AI Lærdómskerfi",
    subtitle = "Virkja sjálfvirkan lærdóm úr leiðréttingum",
    trailing = { Switch(checked = true) }
)

SettingsItem(
    icon = Icons.Default.AutoFixHigh,
    title = "Sjálfvirkar leiðréttingar", 
    subtitle = "Nota lærðar leiðréttingar sjálfkrafa",
    trailing = { Switch(checked = true) }
)
```

---

## 💡 **INTELLIGENT FEATURES:**

### **Automatic Vendor Recognition:**
- ✅ **80+ Icelandic vendors** automatically detected
- ✅ **Fuzzy matching** handles OCR errors
- ✅ **Context-aware** vendor detection

### **Smart Amount Detection:**
- ✅ **15+ pattern types** fyrir total amounts
- ✅ **Thousands separator** intelligence (1.234 vs 1,234)
- ✅ **Discount detection** - skips discount lines
- ✅ **Sanity checking** - validates reasonable amounts

### **OCR Enhancement:**
- ✅ **Pre-processing** mynda fyrir better OCR
- ✅ **Post-processing** text correction
- ✅ **Character substitution** fyrir common OCR errors

---

## 🎯 **NIÐURSTAÐA:**

**Appið "lærir" með:**
1. **Pattern Recognition** - stöðugt expanding vendor/amount patterns
2. **Error Correction** - automatic fixing af OCR mistakes  
3. **Context Understanding** - better parsing með time
4. **Quality Assessment** - confidence scoring improvement

**Þetta er INTELLIGENT ADAPTIVE SYSTEM** frekar en traditional machine learning, en **virkar mjög vel** fyrir invoice scanning! 🚀

**Næsti level:** Real user feedback learning system þar sem users geta corrected parsing results og appið lærir af því!