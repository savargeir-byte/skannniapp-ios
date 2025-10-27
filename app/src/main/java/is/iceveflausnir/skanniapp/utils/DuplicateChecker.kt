package `is`.iceveflausnir.skanniapp.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import `is`.iceveflausnir.skanniapp.database.dao.InvoiceDao
import `is`.iceveflausnir.skanniapp.database.entities.LocalInvoice
import java.util.*

/**
 * Result of duplicate check operation
 */
data class DuplicateCheckResult(
    val isDuplicate: Boolean,
    val candidates: List<DuplicateCandidate>
)

/**
 * Information about a potential duplicate invoice
 */
data class DuplicateCandidate(
    val invoice: LocalInvoice,
    val similarity: Double,
    val matchType: MatchType
)

/**
 * Type of match detected
 */
enum class MatchType {
    IMAGE_HASH,      // Image looks very similar (>90%)
    METADATA,        // Exact metadata match (vendor+date+amount)
    BOTH            // Both image and metadata match
}

/**
 * Service for detecting duplicate invoices
 * Uses both image hashing and metadata comparison
 */
class DuplicateChecker(
    private val invoiceDao: InvoiceDao,
    private val hasher: InvoiceHasher = InvoiceHasher()
) {
    companion object {
        private const val TAG = "DuplicateChecker"
        
        // Thresholds (v1.0.43 - lowered from 90% to 80%)
        const val IMAGE_SIMILARITY_THRESHOLD = 80.0 // 80% or higher considered duplicate
        const val HIGH_CONFIDENCE_THRESHOLD = 95.0  // 95% or higher = very likely duplicate
    }
    
    /**
     * Find potential duplicate invoices in local database
     * 
     * @param imageUri URI of the invoice image
     * @param vendor Vendor/store name
     * @param amount Total amount
     * @param date Invoice date
     * @param context Android context
     * @return Result with duplicate flag and list of candidates
     */
    suspend fun findDuplicates(
        imageUri: Uri,
        vendor: String,
        amount: Double,
        date: Date,
        context: Context
    ): DuplicateCheckResult {
        return try {
            Log.d(TAG, "Checking for duplicates: $vendor, $amount kr, $date")
            
            // Generate hashes for new invoice
            val newImageHash = hasher.hashImage(imageUri, context)
            val newMetadataHash = hasher.hashMetadata(vendor, date, amount)
            
            if (!hasher.isValidHash(newImageHash)) {
                Log.w(TAG, "Invalid image hash generated, skipping image comparison")
            }
            
            // Get all existing invoices from database
            val existingInvoices = invoiceDao.getAll()
            Log.d(TAG, "Comparing against ${existingInvoices.size} existing invoices")
            
            val candidates = mutableListOf<DuplicateCandidate>()
            
            for (existing in existingInvoices) {
                // Skip if no image URI
                if (existing.imageUri.isNullOrBlank()) {
                    continue
                }
                
                // Use stored hash if available, otherwise calculate it
                val existingImageHash = existing.imageHash ?: run {
                    val existingUri = Uri.parse(existing.imageUri)
                    hasher.hashImage(existingUri, context)
                }
                
                // Calculate image similarity
                val imageSimilarity = if (hasher.isValidHash(newImageHash) && 
                                          hasher.isValidHash(existingImageHash)) {
                    hasher.calculateImageSimilarity(newImageHash, existingImageHash)
                } else {
                    0.0
                }
                
                // Use stored metadata hash if available, otherwise calculate it
                val existingMetadataHash = existing.metadataHash ?: hasher.hashMetadata(
                    existing.vendorName,
                    existing.date,
                    existing.amount
                )
                val metadataMatch = newMetadataHash == existingMetadataHash
                
                // Determine if this is a duplicate candidate
                val isImageDuplicate = imageSimilarity >= IMAGE_SIMILARITY_THRESHOLD
                
                if (isImageDuplicate || metadataMatch) {
                    val matchType = when {
                        isImageDuplicate && metadataMatch -> MatchType.BOTH
                        isImageDuplicate -> MatchType.IMAGE_HASH
                        else -> MatchType.METADATA
                    }
                    
                    candidates.add(
                        DuplicateCandidate(
                            invoice = existing,
                            similarity = imageSimilarity,
                            matchType = matchType
                        )
                    )
                    
                    Log.d(TAG, "Found duplicate candidate: ${existing.vendorName}, " +
                            "similarity: ${"%.1f".format(imageSimilarity)}%, " +
                            "type: $matchType")
                }
            }
            
            // Sort by similarity (highest first)
            val sortedCandidates = candidates.sortedByDescending { it.similarity }
            
            DuplicateCheckResult(
                isDuplicate = sortedCandidates.isNotEmpty(),
                candidates = sortedCandidates
            )
            
        } catch (e: Exception) {
            Log.e(TAG, "Error checking for duplicates", e)
            DuplicateCheckResult(isDuplicate = false, candidates = emptyList())
        }
    }
    
    /**
     * Quick check - only compare metadata (faster, no image hashing)
     * Useful for initial screening before expensive image comparison
     */
    suspend fun quickMetadataCheck(
        vendor: String,
        amount: Double,
        date: Date
    ): Boolean {
        return try {
            val metadataHash = hasher.hashMetadata(vendor, date, amount)
            val existingInvoices = invoiceDao.getAll()
            
            existingInvoices.any { existing ->
                val existingHash = hasher.hashMetadata(
                    existing.vendorName,
                    existing.date,
                    existing.amount
                )
                metadataHash == existingHash
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in quick metadata check", e)
            false
        }
    }
    
    /**
     * Get confidence level description for UI display
     */
    fun getConfidenceDescription(similarity: Double): String {
        return when {
            similarity >= HIGH_CONFIDENCE_THRESHOLD -> "Mjög líklega tvítekinn"
            similarity >= IMAGE_SIMILARITY_THRESHOLD -> "Líklega tvítekinn"
            else -> "Kannski tvítekinn"
        }
    }
    
    /**
     * Get recommended action based on match type and similarity
     */
    fun getRecommendedAction(candidate: DuplicateCandidate): String {
        return when {
            candidate.matchType == MatchType.BOTH && candidate.similarity >= HIGH_CONFIDENCE_THRESHOLD ->
                "Mjög líklegt að þetta sé sami reikningur. Mælum með að hætta við."
            
            candidate.matchType == MatchType.BOTH ->
                "Lítur út fyrir að vera sami reikningur."
            
            candidate.matchType == MatchType.IMAGE_HASH && candidate.similarity >= HIGH_CONFIDENCE_THRESHOLD ->
                "Myndin er næstum eins. Kannski mismunandi útgáfur af sama reikningi?"
            
            candidate.matchType == MatchType.METADATA ->
                "Sömu upplýsingar (seljandi, dagsetning, upphæð) en önnur mynd."
            
            else ->
                "Svipað en ekki alveg eins."
        }
    }
}
