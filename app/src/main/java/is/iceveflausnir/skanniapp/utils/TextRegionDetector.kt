package `is`.iceveflausnir.skanniapp.utils

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

/**
 * TextRegionDetector - Detects and segments specific regions in invoice images
 * 
 * This class uses ML Kit's TextBlock detection to identify and segment
 * different regions of an invoice:
 * - Header/Title (vendor name, logo area)
 * - Invoice number region
 * - Date region
 * - Line items (products/services)
 * - Totals (subtotal, VAT, total amount)
 * 
 * By segmenting the image into logical regions, we can:
 * 1. Apply region-specific OCR configurations
 * 2. Improve detection accuracy for specific fields
 * 3. Reduce false positives from OCR noise
 */
class TextRegionDetector {
    
    companion object {
        private const val TAG = "TextRegionDetector"
    }
    
    /**
     * Represents a detected text region with its purpose
     */
    data class TextRegion(
        val type: RegionType,
        val bounds: android.graphics.Rect,
        val text: String,
        val confidence: Float,
        val lines: List<Text.Line>
    )
    
    enum class RegionType {
        HEADER,          // Top section with vendor/logo
        INVOICE_NUMBER,  // Invoice/receipt number
        DATE,            // Invoice date
        LINE_ITEMS,      // Product/service lines
        SUBTOTAL,        // Subtotal before VAT
        VAT,             // VAT/VSK amounts
        TOTAL,           // Final total amount
        FOOTER,          // Bottom info (company reg, etc)
        UNKNOWN
    }
    
    /**
     * Analyze image and detect text regions
     */
    suspend fun detectRegions(bitmap: Bitmap): List<TextRegion> {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            
            val visionText = recognizer.process(image).await()
            val regions = mutableListOf<TextRegion>()
            
            // Group text blocks by vertical position (y-coordinate)
            val imageHeight = bitmap.height
            val blocks = visionText.textBlocks
            
            if (blocks.isEmpty()) {
                Log.d(TAG, "No text blocks detected")
                return emptyList()
            }
            
            Log.d(TAG, "Detected ${blocks.size} text blocks")
            
            // Classify blocks by content and position
            for (block in blocks) {
                val bounds = block.boundingBox ?: continue
                val text = block.text
                val lines = block.lines
                
                // Determine region type based on content and position
                val type = classifyBlock(text, bounds, imageHeight)
                
                val region = TextRegion(
                    type = type,
                    bounds = bounds,
                    text = text,
                    confidence = calculateConfidence(block),
                    lines = lines
                )
                
                regions.add(region)
                Log.d(TAG, "Region: $type at y=${bounds.top} text='${text.take(50)}'")
            }
            
            // Merge adjacent regions of same type
            val merged = mergeAdjacentRegions(regions)
            
            Log.d(TAG, "Detected ${merged.size} regions after merging")
            merged
            
        } catch (e: Exception) {
            Log.e(TAG, "Error detecting regions", e)
            emptyList()
        }
    }
    
    /**
     * Classify a text block based on its content and position
     */
    private fun classifyBlock(text: String, bounds: android.graphics.Rect, imageHeight: Int): RegionType {
        val textLower = text.lowercase()
        val relativeY = bounds.top.toFloat() / imageHeight
        
        // Header detection (top 20% of image)
        if (relativeY < 0.2f) {
            // Check for vendor indicators
            if (textLower.contains("bónus") || 
                textLower.contains("krónan") ||
                textLower.contains("byko") ||
                textLower.contains("n1") ||
                textLower.contains("olís") ||
                textLower.contains("kt:") ||  // Company registration
                textLower.contains("vsknr")) {
                return RegionType.HEADER
            }
        }
        
        // Invoice number detection
        if (textLower.contains("reikningsnúmer") ||
            textLower.contains("reikningsnr") ||
            textLower.contains("reikningur nr") ||
            textLower.contains("kvittun") ||
            textLower.contains("invoice") ||
            textLower.matches(Regex(".*\\bnr\\.?\\s*[0-9]+.*"))) {
            return RegionType.INVOICE_NUMBER
        }
        
        // Date detection
        if (textLower.matches(Regex(".*\\d{1,2}[./\\-]\\d{1,2}[./\\-]\\d{2,4}.*")) ||
            textLower.contains("dagsetning") ||
            textLower.contains("dags") ||
            textLower.contains("date")) {
            return RegionType.DATE
        }
        
        // Total amount detection (usually in bottom 30% of image)
        if (relativeY > 0.7f) {
            if (textLower.contains("samtals") ||
                textLower.contains("total") ||
                textLower.contains("heildarupphæð") ||
                textLower.matches(Regex(".*\\btotal\\b.*")) ||
                textLower.matches(Regex(".*\\d+[,.]\\d+\\s*kr.*"))) {
                
                // Distinguish between subtotal, VAT, and total
                when {
                    textLower.contains("vsk") || textLower.contains("vat") -> return RegionType.VAT
                    textLower.contains("samtals") || textLower.contains("total") -> return RegionType.TOTAL
                    textLower.contains("upphæð") -> return RegionType.SUBTOTAL
                }
                
                return RegionType.TOTAL
            }
        }
        
        // VAT detection (can be anywhere in bottom half)
        if (relativeY > 0.5f) {
            if (textLower.contains("vsk") ||
                textLower.contains("virðisaukaskattur") ||
                textLower.contains("vat") ||
                textLower.contains("24%") ||
                textLower.contains("11%")) {
                return RegionType.VAT
            }
        }
        
        // Subtotal detection
        if (textLower.contains("upphæð") ||
            textLower.contains("subtotal") ||
            textLower.contains("samtals fyrir vsk")) {
            return RegionType.SUBTOTAL
        }
        
        // Footer detection (bottom 10% of image)
        if (relativeY > 0.9f) {
            if (textLower.contains("kennitala") ||
                textLower.contains("vsknr") ||
                textLower.contains("takk fyrir") ||
                textLower.contains("velkomin aftur")) {
                return RegionType.FOOTER
            }
        }
        
        // Line items (middle section with item descriptions and prices)
        if (relativeY > 0.25f && relativeY < 0.7f) {
            // Check if line contains item-like structure (text + price)
            if (textLower.matches(Regex(".*\\d+[,.]\\d+.*")) && 
                !textLower.contains("samtals") &&
                !textLower.contains("vsk")) {
                return RegionType.LINE_ITEMS
            }
        }
        
        return RegionType.UNKNOWN
    }
    
    /**
     * Calculate confidence score for a text block
     */
    private fun calculateConfidence(block: Text.TextBlock): Float {
        // ML Kit doesn't provide confidence directly, so we estimate it
        // based on characteristics of the recognized text
        
        var score = 0.5f // Base score
        
        // Bonus for having clear numeric values
        if (block.text.matches(Regex(".*\\d+.*"))) {
            score += 0.1f
        }
        
        // Bonus for having reasonable line count
        if (block.lines.size in 1..5) {
            score += 0.1f
        }
        
        // Bonus for having bounding box (should always be true)
        if (block.boundingBox != null) {
            score += 0.1f
        }
        
        // Bonus for containing common Icelandic words
        val textLower = block.text.lowercase()
        if (textLower.contains("kr") || 
            textLower.contains("vsk") ||
            textLower.contains("samtals")) {
            score += 0.2f
        }
        
        return score.coerceIn(0f, 1f)
    }
    
    /**
     * Merge adjacent regions of the same type
     */
    private fun mergeAdjacentRegions(regions: List<TextRegion>): List<TextRegion> {
        if (regions.isEmpty()) return emptyList()
        
        val sorted = regions.sortedBy { it.bounds.top }
        val merged = mutableListOf<TextRegion>()
        var current = sorted[0]
        
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            
            // Merge if same type and vertically close (within 50 pixels)
            if (current.type == next.type && 
                abs(next.bounds.top - current.bounds.bottom) < 50) {
                
                // Merge bounds
                val mergedBounds = android.graphics.Rect(
                    minOf(current.bounds.left, next.bounds.left),
                    minOf(current.bounds.top, next.bounds.top),
                    maxOf(current.bounds.right, next.bounds.right),
                    maxOf(current.bounds.bottom, next.bounds.bottom)
                )
                
                // Merge text
                val mergedText = "${current.text}\n${next.text}"
                
                // Merge lines
                val mergedLines = current.lines + next.lines
                
                // Average confidence
                val mergedConfidence = (current.confidence + next.confidence) / 2
                
                current = TextRegion(
                    type = current.type,
                    bounds = mergedBounds,
                    text = mergedText,
                    confidence = mergedConfidence,
                    lines = mergedLines
                )
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        
        return merged
    }
    
    /**
     * Extract specific region text by type
     */
    fun getRegionText(regions: List<TextRegion>, type: RegionType): String? {
        return regions
            .filter { it.type == type }
            .sortedByDescending { it.confidence }
            .firstOrNull()
            ?.text
    }
    
    /**
     * Get all regions of a specific type
     */
    fun getRegionsByType(regions: List<TextRegion>, type: RegionType): List<TextRegion> {
        return regions.filter { it.type == type }
    }
}
