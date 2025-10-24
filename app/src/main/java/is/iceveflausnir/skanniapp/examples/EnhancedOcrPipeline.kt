package `is`.iceveflausnir.skanniapp.examples

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import `is`.iceveflausnir.skanniapp.utils.DocumentDetector
import `is`.iceveflausnir.skanniapp.utils.TextRegionDetector
import `is`.iceveflausnir.skanniapp.utils.IcelandicInvoiceParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * INTEGRATION EXAMPLE: Enhanced OCR Pipeline
 * 
 * This demonstrates how to integrate the new preprocessing
 * and region detection features into your OCR flow.
 * 
 * Copy relevant parts into MainActivity.kt
 */

class EnhancedOcrPipeline(private val context: Context) {
    
    private val documentDetector = DocumentDetector()
    private val regionDetector = TextRegionDetector()
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    
    companion object {
        private const val TAG = "EnhancedOCR"
    }
    
    /**
     * STRATEGY 1: Full Image with Regions
     * 
     * Use this when you have a good quality full image and want
     * to segment it into regions for targeted extraction.
     */
    suspend fun strategyFullImageWithRegions(bitmap: Bitmap): ParsedInvoice {
        Log.d(TAG, "=== Strategy 1: Full Image with Regions ===")
        
        // Step 1: Detect document edges and correct perspective
        val corners = documentDetector.detectDocument(bitmap)
        val correctedBitmap = if (corners != null && corners.confidence > 0.6f) {
            Log.d(TAG, "Applying perspective correction (confidence: ${corners.confidence})")
            documentDetector.applyPerspectiveCorrection(bitmap, corners) ?: bitmap
        } else {
            bitmap
        }
        
        // Step 2: Enhance image for better OCR
        val enhancedBitmap = documentDetector.enhanceForOCR(correctedBitmap, aggressive = false)
        Log.d(TAG, "Image enhanced for OCR")
        
        // Step 3: Perform OCR on enhanced image
        val image = InputImage.fromBitmap(enhancedBitmap, 0)
        val visionText = recognizer.process(image).await()
        val fullText = visionText.text
        
        Log.d(TAG, "OCR completed: ${fullText.length} chars")
        
        // Step 4: Detect regions in the OCR result
        val regions = regionDetector.detectRegions(enhancedBitmap)
        Log.d(TAG, "Detected ${regions.size} regions")
        
        // Step 5: Extract specific fields from regions
        val invoiceNumber = regionDetector.getRegionText(regions, TextRegionDetector.RegionType.INVOICE_NUMBER)
        val dateText = regionDetector.getRegionText(regions, TextRegionDetector.RegionType.DATE)
        val totalText = regionDetector.getRegionText(regions, TextRegionDetector.RegionType.TOTAL)
        
        Log.d(TAG, "Region extraction:")
        Log.d(TAG, "  Invoice #: $invoiceNumber")
        Log.d(TAG, "  Date: $dateText")
        Log.d(TAG, "  Total: $totalText")
        
        // Step 6: Parse the full text with enhanced parser
        val parsed = IcelandicInvoiceParser.parseInvoiceText(fullText)
        
        // Step 7: Override with region-specific detections if more confident
        val finalInvoiceNumber = if (!invoiceNumber.isNullOrBlank()) {
            // Extract just the number from the region text
            val extracted = extractInvoiceNumberFromText(invoiceNumber)
            extracted ?: parsed.invoiceNumber
        } else {
            parsed.invoiceNumber
        }
        
        return ParsedInvoice(
            vendor = parsed.vendor,
            amount = parsed.amount,
            vat = parsed.vat,
            invoiceNumber = finalInvoiceNumber,
            date = parsed.date,
            confidence = parsed.confidence,
            ocrText = fullText
        )
    }
    
    /**
     * STRATEGY 2: Targeted Region OCR
     * 
     * Use this for faster processing by only OCRing specific regions.
     * Good for batch processing or when you know what you're looking for.
     */
    suspend fun strategyTargetedRegions(bitmap: Bitmap): ParsedInvoice {
        Log.d(TAG, "=== Strategy 2: Targeted Region OCR ===")
        
        // Step 1: Perspective correction
        val corners = documentDetector.detectDocument(bitmap)
        val correctedBitmap = if (corners != null && corners.confidence > 0.6f) {
            documentDetector.applyPerspectiveCorrection(bitmap, corners) ?: bitmap
        } else {
            bitmap
        }
        
        // Step 2: Extract regions (header, totals, etc.)
        val regions = documentDetector.extractRegions(correctedBitmap)
        Log.d(TAG, "Extracted ${regions.size} bitmap regions")
        
        // Step 3: OCR specific regions only
        val results = mutableMapOf<String, String>()
        
        // OCR header region (vendor, invoice #, date)
        regions["header"]?.let { headerBitmap ->
            val enhanced = documentDetector.enhanceForOCR(headerBitmap, aggressive = false)
            val text = performOCR(enhanced)
            results["header"] = text
            Log.d(TAG, "Header OCR: ${text.take(100)}")
        }
        
        // OCR upper context (more area for invoice # and date)
        regions["upper_context"]?.let { contextBitmap ->
            val enhanced = documentDetector.enhanceForOCR(contextBitmap, aggressive = false)
            val text = performOCR(enhanced)
            results["upper_context"] = text
            Log.d(TAG, "Upper context OCR: ${text.take(100)}")
        }
        
        // OCR totals region (amounts, VAT)
        regions["totals"]?.let { totalsBitmap ->
            val enhanced = documentDetector.enhanceForOCR(totalsBitmap, aggressive = false)
            val text = performOCR(enhanced)
            results["totals"] = text
            Log.d(TAG, "Totals OCR: ${text.take(100)}")
        }
        
        // Step 4: Combine and parse
        val combinedText = results.values.joinToString("\n")
        val parsed = IcelandicInvoiceParser.parseInvoiceText(combinedText)
        
        return ParsedInvoice(
            vendor = parsed.vendor,
            amount = parsed.amount,
            vat = parsed.vat,
            invoiceNumber = parsed.invoiceNumber,
            date = parsed.date,
            confidence = parsed.confidence,
            ocrText = combinedText
        )
    }
    
    /**
     * STRATEGY 3: Hybrid Multi-Pass
     * 
     * Combines both approaches:
     * 1. Fast full-image OCR for general context
     * 2. Targeted region OCR for specific fields if confidence is low
     * 
     * Best balance between speed and accuracy.
     */
    suspend fun strategyHybridMultiPass(bitmap: Bitmap): ParsedInvoice {
        Log.d(TAG, "=== Strategy 3: Hybrid Multi-Pass ===")
        
        // Pass 1: Quick full image OCR
        val enhanced = documentDetector.enhanceForOCR(bitmap, aggressive = false)
        val fullText = performOCR(enhanced)
        val initialParse = IcelandicInvoiceParser.parseInvoiceText(fullText)
        
        Log.d(TAG, "Pass 1 confidence: ${initialParse.confidence}")
        
        // If confidence is high enough, return immediately
        if (initialParse.confidence > 0.75f && initialParse.invoiceNumber != null) {
            Log.d(TAG, "High confidence - returning initial parse")
            return ParsedInvoice(
                vendor = initialParse.vendor,
                amount = initialParse.amount,
                vat = initialParse.vat,
                invoiceNumber = initialParse.invoiceNumber,
                date = initialParse.date,
                confidence = initialParse.confidence,
                ocrText = fullText
            )
        }
        
        // Pass 2: Targeted region OCR for missing/low-confidence fields
        Log.d(TAG, "Low confidence - doing targeted region pass")
        
        val regions = documentDetector.extractRegions(bitmap)
        
        // Re-scan header if invoice number is missing
        var betterInvoiceNumber = initialParse.invoiceNumber
        if (betterInvoiceNumber.isNullOrBlank()) {
            regions["header"]?.let { headerBitmap ->
                Log.d(TAG, "Re-scanning header for invoice number")
                val headerEnhanced = documentDetector.enhanceForOCR(headerBitmap, aggressive = true)
                val headerText = performOCR(headerEnhanced)
                val headerParse = IcelandicInvoiceParser.parseInvoiceText(headerText)
                betterInvoiceNumber = headerParse.invoiceNumber
                Log.d(TAG, "Header rescan found: $betterInvoiceNumber")
            }
        }
        
        // Re-scan totals if amount is missing or zero
        var betterAmount = initialParse.amount
        if (betterAmount <= 0.0) {
            regions["totals"]?.let { totalsBitmap ->
                Log.d(TAG, "Re-scanning totals for amount")
                val totalsEnhanced = documentDetector.enhanceForOCR(totalsBitmap, aggressive = true)
                val totalsText = performOCR(totalsEnhanced)
                val totalsParse = IcelandicInvoiceParser.parseInvoiceText(totalsText)
                if (totalsParse.amount > 0.0) {
                    betterAmount = totalsParse.amount
                    Log.d(TAG, "Totals rescan found: $betterAmount kr")
                }
            }
        }
        
        return ParsedInvoice(
            vendor = initialParse.vendor,
            amount = betterAmount,
            vat = initialParse.vat,
            invoiceNumber = betterInvoiceNumber,
            date = initialParse.date,
            confidence = if (betterInvoiceNumber != null && betterAmount > 0) 0.8f else initialParse.confidence,
            ocrText = fullText
        )
    }
    
    /**
     * Helper: Perform OCR on a bitmap
     */
    private suspend fun performOCR(bitmap: Bitmap): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = recognizer.process(image).await()
        return result.text
    }
    
    /**
     * Helper: Extract invoice number from region text
     * 
     * Sometimes the region contains extra text like "Invoice Number: 12345"
     * This extracts just the number part.
     */
    private fun extractInvoiceNumberFromText(text: String): String? {
        val patterns = listOf(
            Regex("reikningsnr\\.?[:\\s]*([0-9A-Za-z\\-/]+)", RegexOption.IGNORE_CASE),
            Regex("kvittun[:\\s#]+([0-9A-Za-z\\-/]+)", RegexOption.IGNORE_CASE),
            Regex("invoice[:\\s#]+([0-9A-Za-z\\-/]+)", RegexOption.IGNORE_CASE),
            Regex("\\b([A-Z0-9]{3,}[\\-/]?[0-9]{3,})\\b")
        )
        
        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        
        return null
    }
    
    /**
     * Data class for parsed invoice (same as IcelandicInvoiceParser.ParsedInvoice)
     */
    data class ParsedInvoice(
        val vendor: String,
        val amount: Double,
        val vat: Double,
        val invoiceNumber: String?,
        val date: String?,  // Nullable to match IcelandicInvoiceParser.ParsedInvoice
        val confidence: Float,
        val ocrText: String
    )
}

/**
 * HOW TO INTEGRATE INTO MainActivity.kt:
 * 
 * Option 1: Replace existing ocrFromUri() method
 * 
 * suspend fun ocrFromUri(uri: Uri): String {
 *     val bitmap = BitmapFactory.decodeStream(
 *         contentResolver.openInputStream(uri)
 *     )
 *     
 *     val pipeline = EnhancedOcrPipeline(this)
 *     
 *     // Choose strategy based on your needs:
 *     // - strategyFullImageWithRegions: Best accuracy, moderate speed
 *     // - strategyTargetedRegions: Fast, good for batch
 *     // - strategyHybridMultiPass: Best balance (RECOMMENDED)
 *     
 *     val result = pipeline.strategyHybridMultiPass(bitmap)
 *     return result.ocrText
 * }
 * 
 * 
 * Option 2: Add as separate enhanced method
 * 
 * suspend fun ocrFromUriEnhanced(uri: Uri): IcelandicInvoiceParser.ParsedInvoice {
 *     val bitmap = BitmapFactory.decodeStream(
 *         contentResolver.openInputStream(uri)
 *     )
 *     
 *     val pipeline = EnhancedOcrPipeline(this)
 *     val result = pipeline.strategyHybridMultiPass(bitmap)
 *     
 *     return IcelandicInvoiceParser.ParsedInvoice(
 *         vendor = result.vendor,
 *         amount = result.amount,
 *         vat = result.vat,
 *         invoiceNumber = result.invoiceNumber,
 *         date = result.date,
 *         confidence = result.confidence
 *     )
 * }
 * 
 * 
 * Option 3: Gradual integration - Start with just preprocessing
 * 
 * suspend fun ocrFromUri(uri: Uri): String {
 *     val bitmap = BitmapFactory.decodeStream(
 *         contentResolver.openInputStream(uri)
 *     )
 *     
 *     val detector = DocumentDetector()
 *     
 *     // Add perspective correction
 *     val corners = detector.detectDocument(bitmap)
 *     val corrected = if (corners != null && corners.confidence > 0.6f) {
 *         detector.applyPerspectiveCorrection(bitmap, corners) ?: bitmap
 *     } else {
 *         bitmap
 *     }
 *     
 *     // Add enhancement
 *     val enhanced = detector.enhanceForOCR(corrected, aggressive = false)
 *     
 *     // Existing OCR code
 *     val image = InputImage.fromBitmap(enhanced, 0)
 *     val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
 *     val result = recognizer.process(image).await()
 *     
 *     return result.text
 * }
 */
