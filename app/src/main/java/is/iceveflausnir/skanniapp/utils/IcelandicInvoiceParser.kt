package `is`.iceveflausnir.skanniapp.utils

import android.util.Log
import `is`.iceveflausnir.skanniapp.data.firebase.FirebaseLearningService
import `is`.iceveflausnir.skanniapp.utils.CorrectionType
import kotlinx.coroutines.*
import java.util.regex.Pattern

object IcelandicInvoiceParser {
    
    private const val TAG = "IcelandicInvoiceParser"
    
    // Learning service integration
    private var learningService: FirebaseLearningService? = null
    
    /**
     * Initialize learning service for OCR improvements
     */
    fun initializeLearningService(service: FirebaseLearningService) {
        learningService = service
        Log.d(TAG, "Learning service initialized for OCR improvements")
    }
    
    /**
     * Report user correction to improve learning
     */
    fun reportUserCorrection(
        originalParsedValue: String,
        userCorrectedValue: String,
        correctionType: CorrectionType
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                learningService?.reportOCRCorrection(
                    originalParsedValue, 
                    userCorrectedValue, 
                    correctionType
                )
                Log.d(TAG, "User correction reported: $originalParsedValue -> $userCorrectedValue")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to report user correction", e)
            }
        }
    }
    
    private val icelandicVendors = listOf(
        // Matvöruverslanir
        "Bónus", "Nettó", "Krónan", "Hagkaup", "Costco", "Kea", "Rúmfatalagerinn",
        "Market", "Market.is",
        "10-11", "Krambúðin", "Samkaup", "ÁTVR", "Vínbúðin", "Prís",
        
        // Veitingastaðir og skyndibitastaðir
        "Nonnabiti", "Nonni", "Subway", "McDonald's", "KFC", "Domino's", 
        "Aktu Taktu", "Eldsmiðjan", "Hlölla bátar", "Bæjarins Beztu",
        "Grái kötturinn", "Hamborgarafabrikkan", "Lebowski Bar",
        
        // Íþróttavöruverslanir  
        "Sport24", "Sportis", "Útilíf", "66°Norður", "Icewear",
        "Ellingsen", "Sportbúðin", "Intersport",
        
        // Garðyrkja og heimilisvöruverslanir
        "Garðheimar", "Blómaval", "Garðyrkjustöðin", "Bauhaus",
        "Byko", "Húsasmiðjan", "Rúmfatalagerinn", "IKEA",
        
        // Bensínstöðvar
        "N1", "Olís", "Orkan", "Atlantsolía", "OB", "ÓB",
        
        // Apótek
        "Apótek", "Lyf og heilsa", "Actavis", "Lyfja",
        
        // Tæknibúðir og símaþjónusta
        "Elko", "Síminn", "Vodafone", "Nova", "Tölvutek", "Computerland",
        "Sýn", "Sýn hf", "Sýn hf.", "Vísir", "Bylgjan", "X977",
        
        // Bókabúðir og skrifstofuvörur
        "Rammagerðin", "Penninn", "Eymundsson", "Forlagið", "Máls og menningar",
        
        // Bílaþjónusta og verkstæði
        "TMC", "TMC Bifreiðaverkstæði", "TMC Bifreiðaverk", "Bifreiðastöð", 
        "Bílaleigan", "Toyota", "Hyundai", "Suzuki", "Bílverkstæði",
        
        // Fatavöruverslanir
        "H&M", "Zara", "Dressman", "KappAhl", "Lindex", "Debenhams",
        "Geysir", "Farmers Market", "Kron Kron", "Spaksmannsspjarir",
        
        // Vefverslanir og þjónusta
        "Já.is", "Origo", "Aha.is", "Amazon", "Advania", "Nova"
    )
    
    private val amountPatterns = listOf(
        // Íslenskir patterns - priority order (most specific first)
        Pattern.compile("samtals:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("alls:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("heildarupphæð:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("til\\s+greiðslu:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("að\\s+greiða:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
    Pattern.compile("greiðsla:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
    Pattern.compile("greitt:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
    Pattern.compile("kortagreiðsla:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
    Pattern.compile("korta\\s*greiðsla:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),

        // Total variants
        Pattern.compile("total:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("sum:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),

        // Reversed patterns (amount before label) - IMPROVED FOR ICELANDIC RECEIPTS
        Pattern.compile("([0-9]{1,2}\\.[0-9]{3})\\s*samtals", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9]{1,3}\\.[0-9]{3})\\s*alls", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9., ]+)\\s*kr\\s*samtals", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9., ]+)\\s*kr\\s*alls", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9., ]+)\\s*kr\\s*total", Pattern.CASE_INSENSITIVE),

        // NÝTT: Leyfa ekkert eða bil á milli tölu og 'kr' (t.d. 3.992kr eða 3.992 kr)
        Pattern.compile("([0-9]{1,3}[.,][0-9]{3})\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9]{1,3}[.,][0-9]{3})kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9]{1,2},[0-9]{3})\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9]{1,2},[0-9]{3})kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9]{1,4})\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("([0-9]{1,4})kr", Pattern.CASE_INSENSITIVE),

        // Stand-alone amounts on line (common in Icelandic receipts)
        Pattern.compile("^\\s*([0-9]{1,3}\\.[0-9]{3})\\s*$", Pattern.MULTILINE),
        Pattern.compile("^\\s*([0-9]{1,2},[0-9]{3})\\s*$", Pattern.MULTILINE),

        // ISK variants
        Pattern.compile("samtals\\s*isk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("total\\s*isk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("isk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        
        // ISK með VSK variants (fyrir Sýn, TMC o.fl.)
        // Leyfa newline eða hvaða whitespace sem er á milli
        Pattern.compile("samtals\\s+isk\\s+með\\s+vsk[:\\s]*([0-9., ]+)", Pattern.CASE_INSENSITIVE or Pattern.DOTALL),
        Pattern.compile("samtals\\s+isk\\s+með\\s+vsk\\.?[:\\s]*([0-9., ]+)", Pattern.CASE_INSENSITIVE or Pattern.DOTALL),
        Pattern.compile("isk\\s+með\\s+vsk[:\\s]*([0-9., ]+)", Pattern.CASE_INSENSITIVE or Pattern.DOTALL),
        Pattern.compile("samtals.*með.*vsk[:\\s]*([0-9., ]+)", Pattern.CASE_INSENSITIVE or Pattern.DOTALL),

        // Credit card patterns
        Pattern.compile("kort:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("debet:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("kredit:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),

        // Amount label patterns
        Pattern.compile("upphæð:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("amount:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),

        // Without kr (less reliable, used last)
        Pattern.compile("samtals:?\\s*([0-9., ]{4,})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("total:?\\s*([0-9., ]{4,})", Pattern.CASE_INSENSITIVE)
    )
    
        private val vatPatterns = listOf(
        // Percentage-specific VAT lines (24% and 11% common in IS)
        Pattern.compile("vsk\\s*24%:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("24%\\s*vsk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("vsk\\s*11%:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("11%\\s*vsk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        
        // VSK-upphæð patterns (fyrir TMC og fleiri)
        Pattern.compile("vsk[\\s.]*upphæð:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("vsk\\s+24\\.?0?%:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        
        // Bare percent VAT amounts without explicit VSK keyword (some receipts list like "11%  1.910 kr")
        Pattern.compile("(?m)\\b(24|11)%\\s*:?\\s*([0-9., ]+)\\s*kr?", Pattern.CASE_INSENSITIVE),
        Pattern.compile("vat\\s*(24%|11%)?:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        // Generic VAT amount lines
        Pattern.compile("virðisaukaskattur:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("vsk:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("mvsk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE)
    )
    
    private val datePatterns = listOf(
        Pattern.compile("(\\d{1,2})[./](\\d{1,2})[./](\\d{2,4})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("(\\d{2,4})[./](\\d{1,2})[./](\\d{1,2})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("dagsetning:?\\s*(\\d{1,2}[./]\\d{1,2}[./]\\d{2,4})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("dags:?\\s*(\\d{1,2}[./]\\d{1,2}[./]\\d{2,4})", Pattern.CASE_INSENSITIVE)
    )
    
    private val invoiceNumberPatterns = listOf(
        // Common Icelandic variants with improved pattern matching
        // Allow for OCR errors: spaces, missing colons, etc.
        // EXTENDED: Now supports longer alphanumeric sequences (up to 30 chars)
        Pattern.compile("reikningsnúmer[:\\s]*([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("reiknings?\\s*n[úu]mer[:\\s]*([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("reikningsnr\\.?[:\\s]*([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("reikn\\.?\\s*nr\\.?[:\\s]*([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("reikningur\\s+nr\\.?[:\\s]*([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("kvittun[:\\s#]+([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("kvittunar?\\s*n[úu]mer[:\\s]*([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        // Generic fallbacks
        Pattern.compile("invoice[:\\s#]+([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        Pattern.compile("receipt[:\\s#]+([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})", Pattern.CASE_INSENSITIVE),
        // Standalone "Nr:" patterns (be careful with these - low priority)
        Pattern.compile("\\bnr[:\\.\\s]+([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{4,30})", Pattern.CASE_INSENSITIVE),
        // Patterns for common receipt formats: "AP25079340", "R-12345", "INV-001-2024"
        Pattern.compile("\\b([A-ZÁÐÉÍÓÚÝÞÆÖa-záðéíóúýþæö]{2,6}[\\-/]?[0-9]{4,}[A-Za-z0-9\\-/]*)\\b", Pattern.CASE_INSENSITIVE),
        // Pure numeric invoices (must be 5+ digits to avoid false positives)
        Pattern.compile("(?:^|\\n)([0-9]{5,12})(?:\\s|$)", Pattern.CASE_INSENSITIVE)
    )

    // Subtotal (net, án VSK) patterns to help compute VAT correctly when present
    private val subtotalPatterns = listOf(
        Pattern.compile("án\\s*vsk\\.?:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("án\\s*vsk\\.?:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
        Pattern.compile("nettó:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("netto:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("vsk\\s*grunnur:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE),
        Pattern.compile("brúttó:?\\s*([0-9., ]+)\\s*kr", Pattern.CASE_INSENSITIVE)
    )
    
    data class ParsedInvoice(
        val vendor: String,
        val amount: Double,
        val vat: Double,
        val invoiceNumber: String?,
        val date: String?,
        val items: List<String>,
        val itemsSummary: String = "",  // Ný samantekt af vörum
        val confidence: Float,
        val vat24: Double = 0.0,  // VSK 24%
        val vat11: Double = 0.0   // VSK 11%
    )
    
            fun parseInvoiceText(text: String): ParsedInvoice {
        Log.d(TAG, "=== Starting Invoice Parsing ===")
        Log.d(TAG, "Input text length: ${text.length}")
        Log.d(TAG, "Input text preview: ${text.take(300)}")
        
        // Apply Firebase learning patterns first
        val improvedText = learningService?.applyLearningPatterns(text) ?: text
        if (improvedText != text) {
            Log.d(TAG, "Applied learning patterns - text improved")
        }
        
        // Pre-process text to fix common OCR errors
    val cleanedText = cleanOcrText(improvedText)
        
    // Split by real newlines (Windows/Unix)
    // val lines = text.split(Regex("\\r?\\n")).map { it.trim() }
        var confidence = 0f
        
                // Find vendor
        Log.d(TAG, "Finding vendor...")
    val vendor = findVendor(cleanedText.split(Regex("\\r?\\n")).map { it.trim() })
        Log.d(TAG, "Vendor found: '$vendor'")
        if (vendor != "Óþekkt seljandi") confidence += 0.3f
        
                // Find amount
        Log.d(TAG, "Finding amount...")
        val amount = findAmount(cleanedText)
        Log.d(TAG, "Amount found: $amount kr")
        if (amount > 0) confidence += 0.4f
        
                // Find VAT with breakdown
        Log.d(TAG, "Finding VAT...")
        val (vat, vat24, vat11) = findVatBreakdown(cleanedText, amount)
        Log.d(TAG, "VAT found: $vat kr (24%: $vat24 kr, 11%: $vat11 kr)")
        if (vat > 0) confidence += 0.1f
        
                // Find invoice number
        Log.d(TAG, "Finding invoice number...")
        val invoiceNumber = findInvoiceNumber(cleanedText)
        Log.d(TAG, "Invoice number found: '${invoiceNumber ?: "none"}'")
        if (!invoiceNumber.isNullOrBlank()) confidence += 0.05f
        
                // Find date
        Log.d(TAG, "Finding date...")
        val date = findDate(cleanedText)
        Log.d(TAG, "Date found: '${date ?: "none"}'")
        if (!date.isNullOrBlank()) confidence += 0.05f
        
                // Find items
        Log.d(TAG, "Finding items...")
        val items = findItems(cleanedText)
        Log.d(TAG, "Items found: ${items.size}")
        if (items.isNotEmpty()) confidence += 0.1f
        
        // Create items summary
        val itemsSummary = createItemsSummary(items)
        
        Log.d(TAG, "Final confidence: $confidence")
        
        // Report successful parse to learning system
        if (amount > 0 && confidence > 0.5f) {
            CoroutineScope(Dispatchers.IO).launch {
                learningService?.reportSuccessfulParse(confidence)
            }
        }
        
        Log.d(TAG, "=== Parsing Complete ===")
        
        return ParsedInvoice(
            vendor = vendor,
            amount = amount,
            vat = vat,
            invoiceNumber = invoiceNumber,
            date = date,
            items = items,
            itemsSummary = itemsSummary,
            confidence = confidence,
            vat24 = vat24,
            vat11 = vat11
        )
    }

    /**
     * Let AI OCR "teach" our parser by recording a simple character substitution
     * between ML text and AI text. We compare equal-length prefixes to extract
     * one differing character pair and send that to learning.
     */
    fun reportAiTeaching(mlText: String, aiText: String) {
        try {
            val ml = mlText.trim()
            val ai = aiText.trim()
            if (ml.isEmpty() || ai.isEmpty()) return
            val maxLen = listOf(ml.length, ai.length, 120).minOrNull() ?: return
            if (maxLen < 5) return
            val mlSeg = ml.substring(0, maxLen)
            val aiSeg = ai.substring(0, maxLen)
            // Reuse correction channel for character substitution learning
            learningService?.reportCharacterSubstitution(mlSeg, aiSeg)
            Log.d(TAG, "AI teaching reported from ML(${mlSeg.length}) vs AI(${aiSeg.length})")
        } catch (_: Exception) { }
    }
    
    private fun findVendor(lines: List<String>): String {
        Log.d(TAG, "🏪 Finding vendor from ${lines.size} lines")
        Log.d(TAG, "   First few lines: ${lines.take(5).joinToString(" | ")}")
        
        // FIRST: Check if any known Icelandic vendor appears anywhere in first 15 lines
        Log.d(TAG, "   Checking for known vendors in text...")
        for ((index, line) in lines.take(15).withIndex()) {
            val cleanLine = line.trim().lowercase()
            for (vendor in icelandicVendors) {
                val vendorLower = vendor.lowercase()
                // Check for exact match or fuzzy match (allow 1 char difference)
                if (cleanLine == vendorLower || 
                    cleanLine.contains(vendorLower) ||
                    cleanLine.contains(vendorLower.replace("í", "i")) ||
                    cleanLine.contains(vendorLower.replace("ó", "o")) ||
                    cleanLine.contains(vendorLower.replace("ú", "u")) ||
                    cleanLine.contains(vendorLower.replace("á", "a")) ||
                    cleanLine.contains(vendorLower.replace("æ", "ae")) ||
                    cleanLine.contains(vendorLower.replace("ö", "o")) ||
                    cleanLine.contains(vendorLower.replace("þ", "th")) ||
                    cleanLine.contains(vendorLower.replace("ð", "d"))) {
                    Log.d(TAG, "   ✅ Known vendor matched: '$vendor' (from line $index: '${line.trim()}')")
                    return vendor
                }
            }
        }
        
        // FALLBACK: Skip common receipt labels and find first line that looks like a company name
        Log.d(TAG, "   No known vendor found, searching for company name...")
        val skipPatterns = listOf(
            "kvittun", "receipt", "invoice", "reikningur", "pöntun", "order",
            "nettó", "bruttó", "samtals", "total", "upphæð", "amount",
            "vsk", "vat", "tax", "moms", "dags", "date", "tíma", "time"
        )
        
        for ((index, line) in lines.take(10).withIndex()) {
            val cleanLine = line.trim()
            val lowerLine = cleanLine.lowercase()
            
            Log.v(TAG, "   Line $index: '$cleanLine'")
            
            // Skip empty lines
            if (cleanLine.isBlank()) continue
            
            // Skip lines with only numbers or special characters
            if (cleanLine.matches(Regex("^[0-9\\s.,:;/\\-]+$"))) {
                Log.v(TAG, "     Skipped: only numbers/symbols")
                continue
            }
            
            // Skip dates
            if (cleanLine.matches(Regex(".*\\d{2}[./]\\d{2}[./]\\d{2,4}.*"))) {
                Log.v(TAG, "     Skipped: date pattern")
                continue
            }
            
            // Skip amounts (large numbers with thousand separators)
            if (cleanLine.matches(Regex(".*\\d{1,3}[.,]\\d{3}.*"))) {
                Log.v(TAG, "     Skipped: amount pattern")
                continue
            }
            
            // Skip common receipt labels
            if (skipPatterns.any { lowerLine.contains(it) }) {
                Log.v(TAG, "     Skipped: receipt label")
                continue
            }
            
            // Valid company name should be 2-50 characters
            if (cleanLine.length in 2..50) {
                Log.d(TAG, "   ✅ Vendor found: '$cleanLine' in line $index")
                return cleanLine
            }
        }
        
        Log.d(TAG, "   ⚠️ No vendor found, using default")
        return "Óþekkt seljandi"
    }
    
            private fun findAmount(text: String): Double {
        data class FoundAmount(val value: Double, val raw: String, val weight: Int, val source: String)
        val amounts = mutableListOf<FoundAmount>()
        
        // Use Firebase learning patterns for total keywords
        val totalKeywords = learningService?.getTotalAmountKeywords() ?: 
            listOf(
                "samtals", "alls", "total", "sum", "heildar", "til greiðslu", "að greiða",
                "greiðsla", "greitt", "kortagreiðsla", "kort", "debet", "kredit"
            )
        
        Log.d(TAG, "🔍 Using ${totalKeywords.size} learned keywords: $totalKeywords")
        
        // First try the regex patterns
        Log.d(TAG, "🔍 Trying ${amountPatterns.size} amount patterns...")
        for ((index, pattern) in amountPatterns.withIndex()) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val amountStr = matcher.group(1)
                if (amountStr != null) {
                    Log.d(TAG, "   Pattern $index MATCHED: '$amountStr' (pattern: ${pattern.pattern()})")
                    
                    // SKIP DISCOUNT LINES - check if this amount is part of a discount line
                    val matchStart = matcher.start()
                    val lineStart = text.lastIndexOf('\n', matchStart).let { if (it == -1) 0 else it + 1 }
                    val lineEnd = text.indexOf('\n', matchStart).let { if (it == -1) text.length else it }
                    val fullLine = text.substring(lineStart, lineEnd).lowercase()
                    
                    if (isDiscountLine(fullLine)) {
                        Log.d(TAG, "     ⚠️ SKIPPED - Discount line detected: '$fullLine'")
                        continue
                    }
                    // Skip lines that clearly refer to VAT to avoid picking VAT as total
                    if (fullLine.contains("vsk") || fullLine.contains("mvsk") || fullLine.contains("virðisauk") || fullLine.contains("virdisauk")) {
                        Log.d(TAG, "     ⚠️ SKIPPED - VAT line detected: '$fullLine'")
                        continue
                    }
                    
                    val parsed = parseIcelandicNumber(amountStr)
                    if (parsed != null && parsed > 0) {
                        Log.d(TAG, "     ✅ Parsed as: $parsed kr")
                        // Weighting: prefer explicit total labels
                        val p = pattern.pattern().lowercase()
                        val weight = when {
                            p.contains("samtals") || p.contains("alls") || p.contains("heildarupphæð") || p.contains("total") || p.contains("til\\s+greiðslu") || p.contains("að\\s+greiða") || p.contains("greiðsla") -> 3
                            p.contains("isk") || p.contains("kr\\s*samtals") || p.contains("kr\\s*alls") -> 2
                            else -> 1
                        }
                        amounts.add(FoundAmount(parsed, amountStr, weight, p))
                    } else {
                        Log.d(TAG, "     ❌ Failed to parse or invalid: $parsed")
                    }
                } else {
                    Log.d(TAG, "   Pattern $index matched but no group: ${pattern.pattern()}")
                }
            } else {
                Log.v(TAG, "   Pattern $index no match: ${pattern.pattern()}")
            }
        }
        
        // ADDITIONAL LOGIC: Look for standalone amounts on lines (common in Icelandic receipts)
        Log.d(TAG, "🔍 Looking for standalone amounts in text lines...")
        val textLines = text.split("\n").map { it.trim() }
        for ((lineIndex, line) in textLines.withIndex()) {
            Log.v(TAG, "   Line $lineIndex: '$line'")
            Log.d(TAG, "   Line bytes: ${line.toByteArray().joinToString(",") { it.toString() }}")
            
            // Look for lines that are likely total amounts - expanded pattern to catch 242.581,00
            if (line.matches(Regex("^\\s*[0-9]{1,3}\\.[0-9]{3}(,[0-9]{2})?\\s*$")) || 
                line.matches(Regex("^\\s*[0-9]{1,3},[0-9]{3}(,[0-9]{2})?\\s*$")) ||
                line.matches(Regex("^\\s*[0-9]{4,6}(,[0-9]{2})?\\s*$"))) {
                
                Log.d(TAG, "   Line $lineIndex looks like amount: '$line'")
                
                // Check if this line is near "Samtals" or similar (check AFTER this line too!)
                val contextLines = (maxOf(0, lineIndex-2)..minOf(textLines.size-1, lineIndex+3))
                val contextText = contextLines.map { i -> "$i:${textLines[i]}" }.joinToString(" | ")
                Log.d(TAG, "   Context: $contextText")
                
                // SKIP if context contains discount keywords
                val hasDiscountContext = contextLines.any { i -> 
                    isDiscountLine(textLines[i].lowercase())
                }
                
                if (hasDiscountContext) {
                    Log.d(TAG, "   ⚠️ SKIPPED - Discount context detected")
                    continue
                }
                
                val hasContext = contextLines.any { i -> 
                    val contextLine = textLines[i].lowercase()
                    totalKeywords.any { keyword -> 
                        contextLine.contains(keyword.lowercase())
                    } || contextLine.contains("samtals") || contextLine.contains("total") || 
                       contextLine.contains("með vsk") || contextLine.contains("isk")
                }
                
                Log.d(TAG, "   Has total context: $hasContext")
                
                if (hasContext) {
                    val parsed = parseIcelandicNumber(line)
                    if (parsed != null && parsed > 0) {
                        Log.d(TAG, "   ✅ Standalone amount: '$line' -> $parsed kr")
                        // Contextual standalone totals get HIGH weight if near "Samtals ISK með VSK"
                        val weight = if (contextLines.any { i -> 
                            val ctx = textLines[i].lowercase()
                            (ctx.contains("samtals") && ctx.contains("isk") && ctx.contains("með")) ||
                            (ctx.contains("samtals") && ctx.contains("vsk"))
                        }) 4 else 2
                        amounts.add(FoundAmount(parsed, line, weight, "standalone_with_context_w$weight"))
                    } else {
                        Log.d(TAG, "   ❌ Failed to parse standalone amount: '$line'")
                    }
                } else {
                    Log.d(TAG, "   ⚠️ No context for potential amount: '$line'")
                }
            }
        }
        
        if (amounts.isEmpty()) {
            Log.w(TAG, "No amounts found in text!")
            return 0.0
        }
        // Choose the best candidate by weight first, then by value
        val filtered = amounts.filter { it.value in 1.0..10000000.0 }
        val best = filtered.maxWithOrNull(compareBy<FoundAmount> { it.weight }.thenBy { it.value })
        Log.d(TAG, "All amounts found: ${amounts.joinToString { "${it.raw}=${it.value} (w=${it.weight})" }}")
        Log.d(TAG, "Selected amount: ${best?.value} kr (w=${best?.weight}, src=${best?.source})")
        return best?.value ?: 0.0
    }
    
    /**
     * Detect if a line contains discount keywords
     */
    private fun isDiscountLine(line: String): Boolean {
        val lower = line.lowercase()
        return lower.contains("afsláttur") ||
               lower.contains("afslattur") ||
               lower.contains("discount") ||
               lower.contains("rabatt") ||
               lower.contains("frádráttur") ||
               lower.contains("fradrattur") ||
               lower.contains("sparnaður") ||
               lower.contains("sparnadur") ||
               lower.contains("rebate") ||
               lower.contains("saving")
    }
    
    /**
     * Parse Icelandic number format
     * Handles formats like: 1.234,56 or 1,234.56 or 1234.56 or 1234,56 or 1.234 or 1,234
     * IMPROVED: Better handling of Icelandic receipts where dot is thousands separator
     */
    private fun parseIcelandicNumber(numStr: String): Double? {
        if (numStr.isBlank()) return null
        
        return try {
            val cleaned = numStr.trim()
            Log.v(TAG, "Parsing number: '$cleaned'")
            
            // Count separators to determine format
            val commaCount = cleaned.count { it == ',' }
            val dotCount = cleaned.count { it == '.' }
            val spaceCount = cleaned.count { it == ' ' }
            
            Log.v(TAG, "  Separators - commas: $commaCount, dots: $dotCount, spaces: $spaceCount")
            Log.d(TAG, "🔢 Parsing '$cleaned' -> separators(c:$commaCount d:$dotCount s:$spaceCount)")
            
            // Remove all spaces first
            val noSpaces = cleaned.replace(" ", "")
            
            val result = when {
                // No separators - just a number
                commaCount == 0 && dotCount == 0 -> noSpaces.toDouble()
                
                // ICELANDIC RECEIPTS: Single dot with exactly 3 digits after = thousands separator
                dotCount == 1 && commaCount == 0 -> {
                    val parts = noSpaces.split('.')
                    if (parts.size == 2 && parts[1].length == 3 && parts[0].length <= 3) {
                        // This is Icelandic format: 2.979 = 2979 kr
                        Log.v(TAG, "  Detected Icelandic thousands format: ${parts[0]}.${parts[1]} -> ${parts[0]}${parts[1]}")
                        (parts[0] + parts[1]).toDouble()
                    } else if (parts[1].length <= 2) {
                        // Decimal separator: 1234.5 or 1234.56
                        // Use dynamic divisor based on decimal length to avoid 3.9 -> 3.09 type errors
                        val decLen = parts[1].length
                        val divisor = if (decLen == 0) 1.0 else if (decLen == 1) 10.0 else 100.0
                        parts[0].toDouble() + (parts[1].toDouble() / divisor)
                    } else {
                        // Thousands separator: 1.234
                        noSpaces.replace(".", "").toDouble()
                    }
                }
                
                // Only comma - could be decimal separator or thousands
                commaCount == 1 && dotCount == 0 -> {
                    val parts = noSpaces.split(',')
                    if (parts[1].length <= 2) {
                        // Decimal separator: 1234,5 or 1234,56
                        val decLen = parts[1].length
                        val divisor = if (decLen == 0) 1.0 else if (decLen == 1) 10.0 else 100.0
                        parts[0].toDouble() + (parts[1].toDouble() / divisor)
                    } else {
                        // Thousands separator: 1,234
                        noSpaces.replace(",", "").toDouble()
                    }
                }
                
                // Both separators - determine which is decimal
                commaCount > 0 && dotCount > 0 -> {
                    val lastCommaPos = noSpaces.lastIndexOf(',')
                    val lastDotPos = noSpaces.lastIndexOf('.')
                    
                    if (lastCommaPos > lastDotPos) {
                        // Comma is decimal: 1.234,56 (European format)
                        noSpaces.replace(".", "").replace(",", ".").toDouble()
                    } else {
                        // Dot is decimal: 1,234.56 (US format)
                        noSpaces.replace(",", "").toDouble()
                    }
                }
                
                // Multiple separators of same type - thousands separators
                commaCount > 1 -> noSpaces.replace(",", "").toDouble()
                dotCount > 1 -> noSpaces.replace(".", "").toDouble()
                
                else -> noSpaces.replace(",", ".").toDouble()
            }
            
            // Round to whole króna, since Icelandic receipts are typically in whole ISK
            val finalRounded = kotlin.math.round(result)
            Log.v(TAG, "  Parsed successfully: $finalRounded (from $result)")
            finalRounded
            
        } catch (e: NumberFormatException) {
            // If all else fails, try extracting just digits
            try {
                val digitsOnly = numStr.filter { it.isDigit() }
                if (digitsOnly.isNotEmpty()) {
                    digitsOnly.toDouble()
                } else {
                    null
                }
            } catch (e2: Exception) {
                null
            }
        }
    }
    
    /**
     * Find VAT breakdown by rate (24% and 11%)
     * Returns Triple(totalVAT, vat24, vat11)
     */
    private fun findVatBreakdown(text: String, totalAmount: Double): Triple<Double, Double, Double> {
        var vat24 = 0.0
        var vat11 = 0.0
        var hasSumVat = false
        var totalVat = 0.0
        
        // First check if there's a "Sum VAT" or "Samtals VSK" line - if so, prefer that over summing
        // Support variations like "Sum# VAT", "Sum VAT", "SumVAT"
        val sumVatPattern = Pattern.compile("sum[#\\s]*vat\\s*:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE)
        val sumVskPattern = Pattern.compile("samtals\\s*vsk\\s*:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE)
        
        sumVatPattern.matcher(text).let { m ->
            if (m.find()) {
                val sumStr = m.group(1)
                val parsed = sumStr?.let { parseIcelandicNumber(it) }
                if (parsed != null && parsed > 0) {
                    Log.d(TAG, "Found 'Sum VAT': $parsed kr (using this instead of summing individual VAT lines)")
                    hasSumVat = true
                    totalVat = parsed
                }
            }
        }
        
        sumVskPattern.matcher(text).let { m ->
            if (m.find() && !hasSumVat) {
                val sumStr = m.group(1)
                val parsed = sumStr?.let { parseIcelandicNumber(it) }
                if (parsed != null && parsed > 0) {
                    Log.d(TAG, "Found 'Samtals VSK': $parsed kr (using this instead of summing individual VAT lines)")
                    hasSumVat = true
                    totalVat = parsed
                }
            }
        }
        
        // If no sum VAT found, look for individual VAT rates and sum them
        if (!hasSumVat) {
            Log.d(TAG, "💰 No 'Sum VAT' found - looking for 24% and 11% VAT lines...")
            
            // NEW: First try Bónus-style table format: "D 11 3.098 341 3.439" or "E 24 79 19 98"
            // This format has: [Letter] [VAT%] [Nettoupphæ] [VAT amount] [Total]
            Log.d(TAG, "💰 Trying Bónus table format first...")
            val bonusTablePattern = Pattern.compile("(?m)^\\s*[A-Z]\\s+(11|24)\\s+([0-9., ]+)\\s+([0-9., ]+)\\s+([0-9., ]+)\\s*$", Pattern.CASE_INSENSITIVE)
            val bonusMatcher = bonusTablePattern.matcher(text)
            
            while (bonusMatcher.find()) {
                val vatPercent = bonusMatcher.group(1)
                val vatAmount = bonusMatcher.group(3)  // 3rd group is the VAT amount
                
                if (vatPercent != null && vatAmount != null) {
                    val parsed = parseIcelandicNumber(vatAmount)
                    if (parsed != null && parsed > 0) {
                        if (vatPercent == "11" && vat11 == 0.0) {
                            vat11 = parsed
                            Log.d(TAG, "  ✅ Found 11% VAT in Bónus table: $parsed kr")
                        } else if (vatPercent == "24" && vat24 == 0.0) {
                            vat24 = parsed
                            Log.d(TAG, "  ✅ Found 24% VAT in Bónus table: $parsed kr")
                        }
                    }
                }
            }
            
            // If still not found, try traditional inline patterns
            if (vat24 == 0.0) {
                val vat24Patterns = listOf(
                    Pattern.compile("vsk\\s*24%:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("24%\\s*vsk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("(?m)\\b24%\\s*:?\\s*([0-9., ]+)\\s*kr?", Pattern.CASE_INSENSITIVE)
                )
                
                for (pattern in vat24Patterns) {
                    val matcher = pattern.matcher(text)
                    if (matcher.find()) {
                        val matchStart = matcher.start()
                        val lineStart = text.lastIndexOf('\n', matchStart).let { if (it == -1) 0 else it + 1 }
                        val lineEnd = text.indexOf('\n', matchStart).let { if (it == -1) text.length else it }
                        val fullLine = text.substring(lineStart, lineEnd).lowercase()
                        
                        if (fullLine.contains("sum vat") || fullLine.contains("sum vsk") || 
                            fullLine.contains("samtals vsk") || fullLine.contains("samtals vat")) {
                            continue
                        }
                        
                        val vatStr = matcher.group(1)
                        if (vatStr != null) {
                            val parsed = parseIcelandicNumber(vatStr)
                            if (parsed != null && parsed > 0) {
                                Log.d(TAG, "  ✅ Found 24% VAT: $parsed kr from line: '$fullLine'")
                                vat24 = parsed
                                break
                            }
                        }
                    }
                }
            }
            
            if (vat11 == 0.0) {
                val vat11Patterns = listOf(
                    Pattern.compile("vsk\\s*11%:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("11%\\s*vsk:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE),
                    Pattern.compile("(?m)\\b11%\\s*:?\\s*([0-9., ]+)\\s*kr?", Pattern.CASE_INSENSITIVE)
                )
                
                for (pattern in vat11Patterns) {
                    val matcher = pattern.matcher(text)
                    if (matcher.find()) {
                        val matchStart = matcher.start()
                        val lineStart = text.lastIndexOf('\n', matchStart).let { if (it == -1) 0 else it + 1 }
                        val lineEnd = text.indexOf('\n', matchStart).let { if (it == -1) text.length else it }
                        val fullLine = text.substring(lineStart, lineEnd).lowercase()
                        
                        if (fullLine.contains("sum vat") || fullLine.contains("sum vsk") || 
                            fullLine.contains("samtals vsk") || fullLine.contains("samtals vat")) {
                            continue
                        }
                        
                        val vatStr = matcher.group(1)
                        if (vatStr != null) {
                            val parsed = parseIcelandicNumber(vatStr)
                            if (parsed != null && parsed > 0) {
                                Log.d(TAG, "  ✅ Found 11% VAT: $parsed kr from line: '$fullLine'")
                                vat11 = parsed
                                break
                            }
                        }
                    }
                }
            }
            
            // NEW: If not found with inline patterns, try table format (percentage on one line, amount on next)
            if (vat24 == 0.0 || vat11 == 0.0) {
                Log.d(TAG, "💰 Trying table format (percentage on separate line)...")
                val lines = text.split("\n").map { it.trim() }
                
                // v1.0.44 - Bónus-style VAT table: "VSK" line followed by total, then breakdown by %
                // Structure: VSK / 339 / VSK% Nettóupphe / 3.084 / 11 / D
                for (i in 0 until lines.size - 6) {
                    val line = lines[i]
                    
                    // Find standalone "VSK" line (not "VSK%")
                    if (line.equals("vsk", ignoreCase = true)) {
                        val vskTotalLine = lines.getOrNull(i + 1)?.trim() ?: ""
                        val vskTotal = parseIcelandicNumber(vskTotalLine)
                        
                        if (vskTotal != null && vskTotal > 0) {
                            Log.d(TAG, "  💰 Found VSK total: $vskTotal kr on line ${i+1}")
                            
                            // Scan next lines for percentage breakdown
                            for (j in (i + 2) until minOf(i + 10, lines.size)) {
                                val scanLine = lines[j].trim()
                                
                                // Check for standalone "11" or "24"
                                if (vat11 == 0.0 && scanLine == "11") {
                                    // In Bónus format, if only 11% exists, use total VSK
                                    // Otherwise look for specific amount in surrounding lines
                                    val hasOtherVat = lines.subList(i, minOf(i + 10, lines.size)).any { it.trim() == "24" }
                                    
                                    if (!hasOtherVat && vskTotal < 100000) {
                                        // Only 11% VAT on receipt - use total
                                        vat11 = vskTotal
                                        Log.d(TAG, "  ✅ Found 11% VAT (only VAT type): $vat11 kr")
                                    } else {
                                        // Multiple VAT types - need to find specific amount
                                        // Look in wider range for the VAT column value
                                        val prev3Line = lines.getOrNull(j - 3)?.trim() ?: ""
                                        val prev2Line = lines.getOrNull(j - 2)?.trim() ?: ""
                                        val prev1Line = lines.getOrNull(j - 1)?.trim() ?: ""
                                        
                                        var amount = parseIcelandicNumber(prev3Line)
                                        if (amount == null || amount == 0.0 || amount > 10000) amount = parseIcelandicNumber(prev2Line)
                                        if (amount == null || amount == 0.0 || amount > 10000) amount = parseIcelandicNumber(prev1Line)
                                        
                                        if (amount != null && amount > 0 && amount < 10000) {
                                            vat11 = amount
                                            Log.d(TAG, "  ✅ Found 11% VAT in table: $vat11 kr")
                                        }
                                    }
                                }
                                
                                if (vat24 == 0.0 && scanLine == "24") {
                                    val hasOtherVat = lines.subList(i, minOf(i + 10, lines.size)).any { it.trim() == "11" }
                                    
                                    if (!hasOtherVat && vskTotal < 100000) {
                                        // Only 24% VAT on receipt
                                        vat24 = vskTotal
                                        Log.d(TAG, "  ✅ Found 24% VAT (only VAT type): $vat24 kr")
                                    } else {
                                        // Multiple VAT types
                                        val prev3Line = lines.getOrNull(j - 3)?.trim() ?: ""
                                        val prev2Line = lines.getOrNull(j - 2)?.trim() ?: ""
                                        val prev1Line = lines.getOrNull(j - 1)?.trim() ?: ""
                                        
                                        var amount = parseIcelandicNumber(prev3Line)
                                        if (amount == null || amount == 0.0 || amount > 10000) amount = parseIcelandicNumber(prev2Line)
                                        if (amount == null || amount == 0.0 || amount > 10000) amount = parseIcelandicNumber(prev1Line)
                                        
                                        if (amount != null && amount > 0 && amount < 10000) {
                                            vat24 = amount
                                            Log.d(TAG, "  ✅ Found 24% VAT in table: $vat24 kr")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                
                // Original pattern matching for "11%" and "24%" with % symbol
                for (i in 0 until lines.size - 1) {
                    val line = lines[i]
                    val nextLine = lines.getOrNull(i + 1) ?: ""
                    val next2Line = lines.getOrNull(i + 2) ?: ""
                    
                    // Check if current line contains "11%"
                    if (vat11 == 0.0 && line.contains("11%", ignoreCase = true)) {
                        val prevLine = lines.getOrNull(i - 1) ?: ""
                        val prev2Line = lines.getOrNull(i - 2) ?: ""
                        
                        // Try next line first
                        var amount = parseIcelandicNumber(nextLine)
                        // If next line is just a letter or invalid, try line after
                        if (amount == null || amount == 0.0) {
                            amount = parseIcelandicNumber(next2Line)
                        }
                        // If still nothing, try PREVIOUS lines (some receipts have amount above %)
                        if (amount == null || amount == 0.0) {
                            amount = parseIcelandicNumber(prevLine)
                        }
                        if (amount == null || amount == 0.0) {
                            amount = parseIcelandicNumber(prev2Line)
                        }
                        if (amount != null && amount > 0 && amount < 100000) { // Sanity check
                            vat11 = amount
                            Log.d(TAG, "  ✅ Found 11% VAT in table format: $vat11 kr (line $i: '$line')")
                        }
                    }
                    
                    // Check if current line contains "24%" (like "A 24%" or "A 2%" OCR error)
                    if (vat24 == 0.0 && (line.contains("24%", ignoreCase = true) || line.matches(Regex(".*[A-Z]\\s*2%.*")))) {
                        val prevLine = lines.getOrNull(i - 1) ?: ""
                        val prev2Line = lines.getOrNull(i - 2) ?: ""
                        
                        // Try next line first
                        var amount = parseIcelandicNumber(nextLine)
                        // If next line is just a letter or invalid, try line after
                        if (amount == null || amount == 0.0) {
                            amount = parseIcelandicNumber(next2Line)
                        }
                        // If still nothing, try PREVIOUS lines (some receipts have amount above %)
                        if (amount == null || amount == 0.0) {
                            amount = parseIcelandicNumber(prevLine)
                        }
                        if (amount == null || amount == 0.0) {
                            amount = parseIcelandicNumber(prev2Line)
                        }
                        if (amount != null && amount > 0 && amount < 100000) { // Sanity check
                            vat24 = amount
                            Log.d(TAG, "  ✅ Found 24% VAT in table format: $vat24 kr (line $i: '$line')")
                        }
                    }
                }
            }
            
            totalVat = vat24 + vat11
            Log.d(TAG, "💰 VAT breakdown - 24%: $vat24 kr, 11%: $vat11 kr, Total: $totalVat kr")
        }
        
        // If we found a sum VAT but no breakdown, try to infer breakdown if needed
        if (hasSumVat && vat24 == 0.0 && vat11 == 0.0) {
            // Can't break down without individual lines, so return only total
            Log.d(TAG, "💰 Only total VAT available: $totalVat kr (no breakdown)")
        }
        
        // If still no VAT found, try fallback methods
        if (totalVat == 0.0) {
            // Try subtotal method
            if (totalAmount > 0) {
                for (pattern in subtotalPatterns) {
                    val m = pattern.matcher(text)
                    if (m.find()) {
                        val subStr = m.group(1)
                        val sub = subStr?.let { parseIcelandicNumber(it) }
                        if (sub != null && sub > 0 && totalAmount >= sub) {
                            totalVat = kotlin.math.max(0.0, kotlin.math.round(totalAmount - sub))
                            Log.d(TAG, "💰 VAT from subtotal: $totalVat kr")
                            return Triple(totalVat, 0.0, 0.0)
                        }
                    }
                }
            }
            
            // Fallback: assume 24% VAT included in total
            if (totalAmount > 0) {
                totalVat = kotlin.math.round(totalAmount * 0.24 / 1.24)
                vat24 = totalVat
                Log.d(TAG, "💰 VAT fallback (24%): $totalVat kr")
            }
        }
        
        return Triple(kotlin.math.round(totalVat), kotlin.math.round(vat24), kotlin.math.round(vat11))
    }
    
        private fun findVat(text: String, totalAmount: Double): Double {
        // 1) Prefer explicit VAT amount lines; sum if multiple rates are listed
        var explicitVat = 0.0
        var hasSumVat = false
        
        // First check if there's a "Sum VAT" or "Samtals VSK" line - if so, prefer that over summing
        val sumVatPattern = Pattern.compile("sum\\s*vat\\s*:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE)
        val sumVskPattern = Pattern.compile("samtals\\s*vsk\\s*:?\\s*([0-9., ]+)", Pattern.CASE_INSENSITIVE)
        
        sumVatPattern.matcher(text).let { m ->
            if (m.find()) {
                val sumStr = m.group(1)
                val parsed = sumStr?.let { parseIcelandicNumber(it) }
                if (parsed != null && parsed > 0) {
                    Log.d(TAG, "Found 'Sum VAT': $parsed kr (using this instead of summing individual VAT lines)")
                    hasSumVat = true
                    explicitVat = parsed
                }
            }
        }
        
        sumVskPattern.matcher(text).let { m ->
            if (m.find() && !hasSumVat) {
                val sumStr = m.group(1)
                val parsed = sumStr?.let { parseIcelandicNumber(it) }
                if (parsed != null && parsed > 0) {
                    Log.d(TAG, "Found 'Samtals VSK': $parsed kr (using this instead of summing individual VAT lines)")
                    hasSumVat = true
                    explicitVat = parsed
                }
            }
        }
        
        // If no sum VAT found, sum individual VAT rates
        if (!hasSumVat) {
            Log.d(TAG, "💰 No 'Sum VAT' found - summing individual VAT lines...")
            for ((patternIndex, pattern) in vatPatterns.withIndex()) {
                val matcher = pattern.matcher(text)
                while (matcher.find()) {
                    // Check if this match is part of a "Sum VAT" line - if so, skip it
                    val matchStart = matcher.start()
                    val lineStart = text.lastIndexOf('\n', matchStart).let { if (it == -1) 0 else it + 1 }
                    val lineEnd = text.indexOf('\n', matchStart).let { if (it == -1) text.length else it }
                    val fullLine = text.substring(lineStart, lineEnd).lowercase()
                    
                    if (fullLine.contains("sum vat") || fullLine.contains("sum vsk") || 
                        fullLine.contains("samtals vsk") || fullLine.contains("samtals vat")) {
                        Log.d(TAG, "  ⚠️ Pattern $patternIndex: Skipping sum/total line: '$fullLine'")
                        continue
                    }
                    
                    // Some patterns have 1 group, some have 2 (when capturing optional % group)
                    val gCount = matcher.groupCount()
                    val vatStr = if (gCount >= 2 && matcher.group(2) != null) matcher.group(2) else matcher.group(1)
                    if (vatStr != null) {
                        val parsed = parseIcelandicNumber(vatStr)
                        if (parsed != null && parsed > 0) {
                            Log.d(TAG, "  ✅ Pattern $patternIndex: Adding VAT $parsed kr from line: '$fullLine'")
                            Log.d(TAG, "     Raw match: '$vatStr' | Pattern: ${pattern.pattern()}")
                            explicitVat += parsed
                        } else {
                            Log.d(TAG, "  ❌ Pattern $patternIndex: Failed to parse '$vatStr' from line: '$fullLine'")
                        }
                    }
                }
            }
            Log.d(TAG, "💰 Total VAT summed: $explicitVat kr")
        }
        
        if (explicitVat > 0) return kotlin.math.round(explicitVat)
        // 2) If there is a line with subtotal (án VSK / Nettó), derive VAT = total - subtotal
        if (totalAmount > 0) {
            for (pattern in subtotalPatterns) {
                val m = pattern.matcher(text)
                if (m.find()) {
                    val subStr = m.group(1)
                    val sub = subStr?.let { parseIcelandicNumber(it) }
                    if (sub != null && sub > 0 && totalAmount >= sub) {
                        val vat = kotlin.math.max(0.0, kotlin.math.round(totalAmount - sub))
                        return vat
                    }
                }
            }
        }

        // 3) Fallback: assume 24% VAT included in total and derive VAT component
        if (totalAmount > 0) {
            return kotlin.math.round(totalAmount * 0.24 / 1.24)
        }

        return 0.0
    }
    
    private fun findInvoiceNumber(text: String): String? {
        // Try patterns in order of priority (most specific first)
        for (pattern in invoiceNumberPatterns) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val number = matcher.group(1)?.trim()
                
                // Validate invoice number format
                if (number != null && isValidInvoiceNumber(number)) {
                    Log.d(TAG, "Found invoice number: '$number' using pattern: ${pattern.pattern()}")
                    return number
                }
            }
        }
        
        // If no pattern matched, try to find any numeric sequence near invoice-related keywords
        val fallbackPattern = Pattern.compile(
            "(?:reikn|kvitt|invoice|receipt|nóta|n[úu]mer)[^0-9A-Za-z]{0,15}([0-9A-Za-zÁÐÉÍÓÚÝÞÆÖáðéíóúýþæö\\-/_.]{3,30})",
            Pattern.CASE_INSENSITIVE
        )
        val fallbackMatcher = fallbackPattern.matcher(text)
        if (fallbackMatcher.find()) {
            val number = fallbackMatcher.group(1)?.trim()
            if (number != null && isValidInvoiceNumber(number)) {
                Log.d(TAG, "Found invoice number via fallback: '$number'")
                return number
            }
        }
        
        // 🔥 NEW: Try to find Firebase document ID format (20-char alphanumeric)
        // These often appear WITHOUT prefix like "Nóta:" or "Nr:"
        // Examples: KLUaEI1zsjf0RLT0Q1on, n84kXMt4yWX8lMj9wVfi
        val firebaseIdPattern = Pattern.compile(
            "\\b([a-zA-Z0-9]{20})\\b"  // Exactly 20 alphanumeric chars
        )
        val firebaseIdMatcher = firebaseIdPattern.matcher(text)
        if (firebaseIdMatcher.find()) {
            val number = firebaseIdMatcher.group(1)?.trim()
            if (number != null && isValidInvoiceNumber(number)) {
                Log.d(TAG, "Found Firebase document ID as invoice number: '$number'")
                return number
            }
        }
        
        // 🔥 NEW: Also try longer alphanumeric strings (15-25 chars)
        // Some receipts use longer IDs
        val longAlphanumericPattern = Pattern.compile(
            "\\b([a-zA-Z0-9]{15,25})\\b"
        )
        val longMatcher = longAlphanumericPattern.matcher(text)
        if (longMatcher.find()) {
            val number = longMatcher.group(1)?.trim()
            if (number != null && isValidInvoiceNumber(number)) {
                Log.d(TAG, "Found long alphanumeric string as invoice number: '$number'")
                return number
            }
        }
        
        return null
    }
    
    /**
     * Validate if a string looks like a valid invoice number
     * Rules:
     * - Length between 3 and 30 characters (expanded to support longer alphanumeric codes)
     * - Contains at least one digit OR at least one letter (for Firebase IDs)
     * - Not just a date (avoid false positives)
     * - Not a price (avoid matching amounts)
     * - Special handling for 20-char Firebase document IDs
     */
    private fun isValidInvoiceNumber(number: String): Boolean {
        // Length check (3-30 chars)
        if (number.length < 3 || number.length > 30) return false
        
        // 🔥 SPECIAL CASE: Firebase document IDs (exactly 20 alphanumeric chars)
        // These are ALWAYS valid if they contain mix of letters and numbers
        if (number.length == 20 && number.matches(Regex("[a-zA-Z0-9]{20}"))) {
            val hasLetters = number.any { it.isLetter() }
            val hasDigits = number.any { it.isDigit() }
            if (hasLetters && hasDigits) {
                Log.d(TAG, "✅ Validated as Firebase document ID (20 chars, alphanumeric)")
                return true
            }
        }
        
        // Must contain at least one digit OR at least one letter
        val hasDigit = number.any { it.isDigit() }
        val hasLetter = number.any { it.isLetter() }
        if (!hasDigit && !hasLetter) return false
        
        // Exclude dates (e.g., "24.10.2024", "24/10/24")
        if (number.matches(Regex("\\d{1,2}[./\\-]\\d{1,2}[./\\-]\\d{2,4}"))) return false
        
        // Exclude prices (e.g., "1.234", "1,234.56")
        if (number.matches(Regex("\\d+[,.]\\d+[,.]\\d+"))) return false
        
        // Exclude pure decimal numbers (likely prices)
        if (number.matches(Regex("\\d+[,.]\\d{2}"))) return false
        
        // Exclude very common false positives
        val cleaned = number.uppercase()
        if (cleaned in listOf("24%", "11%", "VAT", "VSK", "KR", "INA", "STARTS")) return false
        
        // Exclude pure numeric strings that are too short (likely item counts or prices)
        if (number.matches(Regex("^\\d+$")) && number.length < 5) return false
        
        // Valid invoice number
        Log.d(TAG, "✅ Validated invoice number: '$number' (length: ${number.length})")
        return true
    }
    
    private fun findDate(text: String): String? {
        for (pattern in datePatterns) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                return matcher.group(0) // Return the whole matched date
            }
        }
        return null
    }
    
    /**
     * Clean common OCR errors in text
     * IMPROVED: Better handling of Icelandic receipt OCR errors
     */
    private fun cleanOcrText(text: String): String {
        var cleaned = text
        
        // Common OCR number misreads in context of prices
        val numberFixes = mapOf(
            // Letter O misread as 0 (only in number contexts)
            Regex("(\\d+)[Oo](\\d+)") to "$1O$2", // Keep original if ambiguous
            // Letter l (lowercase L) or I as 1
            Regex("(\\d+)[lI](\\d+)") to "$11$2",
            // S as 5 in number context
            Regex("(\\d+)[Ss](\\d+)") to "$15$2",
            // Zero as O in text (reverse of above)
            Regex("([A-Z]+)0([A-Z]+)") to "$1O$2",
            // Common OCR errors in amounts
            Regex("(\\d+)[.]([0-9]{3})([^0-9])") to "$1.$2$3", // Preserve thousands separator
            Regex("(\\d+)[,]([0-9]{3})([^0-9])") to "$1,$2$3"  // Preserve thousands separator
        )
        
        // Apply OCR error corrections
        for ((pattern, replacement) in numberFixes) {
            cleaned = pattern.replace(cleaned, replacement)
        }
        
        // Fix common Icelandic character OCR errors
        val icelandicFixes = mapOf(
            "kr0na" to "króna",
            "kr6na" to "króna", 
            "samta1s" to "samtals",
            "samta15" to "samtals",
            "upp-haeð" to "upphæð",
            "greiðs1a" to "greiðsla",
            "gardheimar" to "garðheimar",
            "GARDHEIMAR" to "GARÐHEIMAR",
            "b0nus" to "bónus",
            "B0NUS" to "BÓNUS",
            "B6NUS" to "BÓNUS",
            // Prís OCR villur
            "PRIS" to "Prís",
            "pris" to "Prís",
            "Pris" to "Prís",
            "PR1S" to "Prís",
            "PRIS " to "Prís ",
            "P RIS" to "Prís",
            "P R I S" to "Prís"
        )
        
        for ((wrong, right) in icelandicFixes) {
            cleaned = cleaned.replace(wrong, right, ignoreCase = true)
        }
        
        Log.v(TAG, "Text cleaning applied")
        return cleaned
    }
    
    private fun findItems(text: String): List<String> {
        Log.d(TAG, "🛒 Finding items from OCR text...")
        val items = mutableListOf<String>()
        val lines = text.split(Regex("\\r?\\n")).map { it.trim() }
        
        var inItemSection = false
        var itemCount = 0
        
        for (line in lines) {
            // Skip empty lines
            if (line.isBlank()) continue
            
            // Detect start of item section (after header, before total)
            if (line.matches(Regex(".*(vara|vörur|item|lýsing|description|prís|price).*", RegexOption.IGNORE_CASE))) {
                inItemSection = true
                continue
            }
            
            // Stop at totals section
            if (line.matches(Regex(".*(samtals|alls|total|heildar|upphæð|til greiðslu|vsk|subtotal).*", RegexOption.IGNORE_CASE))) {
                inItemSection = false
                continue
            }
            
            // Look for lines that might be items
            // Pattern: text followed by number (price/quantity)
            if (inItemSection || line.matches(Regex(".*\\d+[.,]\\d+\\s*(kr|isk)?.*", RegexOption.IGNORE_CASE))) {
                // Filter out lines that are clearly not items
                if (line.length < 5 || line.length > 150) continue
                if (line.matches(Regex("^\\d+$"))) continue  // Just numbers
                if (line.matches(Regex("^[.\\-_=]+$"))) continue  // Just separators
                
                // Extract item name and price if possible
                val cleanedLine = line
                    .replace(Regex("\\s{2,}"), " ")  // Multiple spaces to one
                    .trim()
                
                items.add(cleanedLine)
                itemCount++
                
                if (itemCount >= 20) break  // Limit to 20 items
            }
        }
        
        Log.d(TAG, "🛍️ Found ${items.size} items")
        if (items.isNotEmpty()) {
            Log.d(TAG, "📋 Sample items:")
            items.take(3).forEach { Log.d(TAG, "  - $it") }
        }
        
        return items
    }
    
    /**
     * Create a short summary of purchased items
     */
    private fun createItemsSummary(items: List<String>): String {
        if (items.isEmpty()) return ""
        
        val summary = StringBuilder()
        val itemNames = items.mapNotNull { line ->
            // Try to extract just the item name (before price)
            val cleaned = line
                .replace(Regex("\\d+[.,]\\d+\\s*(kr|isk)?.*$", RegexOption.IGNORE_CASE), "")  // Remove price
                .replace(Regex("\\s*x?\\s*\\d+\\s*stk.*$", RegexOption.IGNORE_CASE), "")  // Remove quantity
                .trim()
            
            if (cleaned.length > 2 && cleaned.length < 80) cleaned else null
        }
        
        when {
            itemNames.size <= 3 -> {
                // Few items - list them all
                summary.append(itemNames.joinToString(", "))
            }
            itemNames.size <= 10 -> {
                // Moderate amount - list first few
                summary.append(itemNames.take(5).joinToString(", "))
                summary.append(" og ${itemNames.size - 5} vörur til viðbótar")
            }
            else -> {
                // Many items - just show count and first few categories
                summary.append(itemNames.take(3).joinToString(", "))
                summary.append(" o.fl. (${itemNames.size} vörur)")
            }
        }
        
        Log.d(TAG, "📝 Items summary: $summary")
        return summary.toString()
    }
}
