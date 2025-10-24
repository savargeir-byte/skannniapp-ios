package `is`.iceveflausnir.skanniapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Log
import java.util.*

/**
 * Image and metadata hashing utility for duplicate detection
 * Uses difference hash (dHash) algorithm for image fingerprinting
 */
open class InvoiceHasher {
    
    companion object {
        private const val TAG = "InvoiceHasher"
        private const val HASH_SIZE = 8 // 8x8 grid for dHash
    }
    
    /**
     * Generate perceptual hash of image using difference hash (dHash) algorithm
     * dHash is faster and more resilient to minor edits than pHash
     * 
     * @param imageUri URI of the image to hash
     * @param context Android context for content resolver
     * @return 64-character hash string (or empty if error)
     */
    open fun hashImage(imageUri: Uri, context: Context): String {
        return try {
            val inputStream = context.contentResolver.openInputStream(imageUri)
            if (inputStream == null) {
                Log.e(TAG, "Failed to open image stream")
                return ""
            }
            
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            
            if (bitmap == null) {
                Log.e(TAG, "Failed to decode bitmap")
                return ""
            }
            
            val hash = computeDHash(bitmap)
            bitmap.recycle()
            
            hash
        } catch (e: Exception) {
            Log.e(TAG, "Error hashing image", e)
            ""
        }
    }
    
    /**
     * Compute dHash from bitmap
     * Steps:
     * 1. Resize to 9x8 (need 9 width for 8 comparisons)
     * 2. Convert to grayscale
     * 3. Compare adjacent pixels (left vs right)
     * 4. Build binary hash
     */
    private fun computeDHash(bitmap: Bitmap): String {
        // Resize to 9x8
        val resized = Bitmap.createScaledBitmap(
            bitmap,
            HASH_SIZE + 1, // 9 width
            HASH_SIZE,      // 8 height
            false
        )
        
        val hash = StringBuilder()
        
        for (y in 0 until HASH_SIZE) {
            for (x in 0 until HASH_SIZE) {
                val leftPixel = resized.getPixel(x, y)
                val rightPixel = resized.getPixel(x + 1, y)
                
                val leftGray = getGrayscaleValue(leftPixel)
                val rightGray = getGrayscaleValue(rightPixel)
                
                // If left < right, append '1', else '0'
                hash.append(if (leftGray < rightGray) "1" else "0")
            }
        }
        
        resized.recycle()
        return hash.toString()
    }
    
    /**
     * Convert RGB pixel to grayscale value
     */
    private fun getGrayscaleValue(pixel: Int): Int {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        // Standard grayscale formula (Rec. 601)
        return (0.299 * r + 0.587 * g + 0.114 * b).toInt()
    }
    
    /**
     * Generate metadata hash from vendor, date, and amount
     * Used for exact match detection (same vendor, same day, same amount)
     * 
     * @param vendor Vendor/store name
     * @param date Invoice date
     * @param amount Total amount
     * @return Hash string representing metadata combination
     */
    fun hashMetadata(vendor: String, date: Date, amount: Double): String {
        // Normalize vendor name (lowercase, trim whitespace)
        val normalizedVendor = vendor.lowercase().trim()
        
        // Use date without time (just year-month-day)
        val calendar = Calendar.getInstance()
        calendar.time = date
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        
        // Round amount to 2 decimals to avoid floating point differences
        val roundedAmount = String.format("%.2f", amount)
        
        // Combine and hash
        val combined = "$normalizedVendor|$year-$month-$day|$roundedAmount"
        return combined.hashCode().toString()
    }
    
    /**
     * Calculate Hamming distance between two hash strings
     * Hamming distance = number of differing bits
     * 
     * @param hash1 First hash string
     * @param hash2 Second hash string
     * @return Number of differing bits (0 = identical)
     */
    fun calculateHammingDistance(hash1: String, hash2: String): Int {
        if (hash1.length != hash2.length) {
            Log.w(TAG, "Hash lengths differ: ${hash1.length} vs ${hash2.length}")
            return Int.MAX_VALUE
        }
        
        var distance = 0
        for (i in hash1.indices) {
            if (hash1[i] != hash2[i]) {
                distance++
            }
        }
        
        return distance
    }
    
    /**
     * Calculate similarity percentage between two image hashes
     * 
     * @param hash1 First image hash
     * @param hash2 Second image hash
     * @return Similarity percentage (0-100%)
     *         100% = identical, 0% = completely different
     */
    fun calculateImageSimilarity(hash1: String, hash2: String): Double {
        if (hash1.isEmpty() || hash2.isEmpty()) return 0.0
        if (hash1.length != hash2.length) return 0.0
        
        val hammingDistance = calculateHammingDistance(hash1, hash2)
        val totalBits = hash1.length
        
        // Similarity = (1 - (distance / totalBits)) * 100
        val similarity = (1.0 - (hammingDistance.toDouble() / totalBits)) * 100.0
        
        return similarity
    }
    
    /**
     * Check if two images are similar based on threshold
     * Default threshold: 90% similarity
     * 
     * @param hash1 First image hash
     * @param hash2 Second image hash
     * @param threshold Similarity threshold (0-100), default 90%
     * @return true if similarity >= threshold
     */
    fun areSimilar(hash1: String, hash2: String, threshold: Double = 90.0): Boolean {
        val similarity = calculateImageSimilarity(hash1, hash2)
        return similarity >= threshold
    }
    
    /**
     * Quick validation - check if hash string is valid
     * Valid hash should be 64 characters of '0' and '1'
     */
    fun isValidHash(hash: String): Boolean {
        if (hash.length != HASH_SIZE * HASH_SIZE) return false
        return hash.all { it == '0' || it == '1' }
    }
}
