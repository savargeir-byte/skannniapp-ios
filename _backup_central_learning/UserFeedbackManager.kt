package is.iceveflausnir.skanniapp.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import java.util.Date

/**
 * Central Learning System - User Feedback Manager
 * 
 * Manages OCR corrections and learning pattern updates.
 * Contributes anonymously to shared learning database for all users.
 */
class UserFeedbackManager {
    
    private val firestore = FirebaseFirestore.getInstance()
    private val learningDataRef = firestore.collection("learningData")
    
    companion object {
        private const val METADATA_DOC = "metadata"
        private const val OCR_PATTERNS_COLLECTION = "ocrLearningPatterns"
        private const val AMOUNT_PATTERNS_COLLECTION = "amountPatterns"
        private const val TEXT_STRUCTURE_COLLECTION = "textStructureLearning"
        private const val PERFORMANCE_METRICS_COLLECTION = "performanceMetrics"
    }
    
    /**
     * Report OCR character substitution error to learning system
     * Example: User sees "B6nus" but correct is "Bónus" -> learn 6→ó pattern
     */
    suspend fun reportCharacterSubstitution(
        errorText: String,
        correctText: String,
        context: String = "icelandic_text"
    ) {
        try {
            val pattern = findCharacterDifference(errorText, correctText)
            if (pattern != null) {
                val docRef = learningDataRef.document(METADATA_DOC)
                    .collection(OCR_PATTERNS_COLLECTION)
                    .document("character_substitutions")
                
                // Update or create character substitution pattern
                firestore.runTransaction { transaction ->
                    val snapshot = transaction.get(docRef)
                    
                    if (snapshot.exists()) {
                        // Update existing pattern
                        transaction.update(docRef, mapOf(
                            "frequency" to FieldValue.increment(1),
                            "lastSeen" to FieldValue.serverTimestamp(),
                            "examples" to FieldValue.arrayUnion("$errorText->$correctText")
                        ))
                    } else {
                        // Create new pattern
                        transaction.set(docRef, mapOf(
                            "errorPattern" to pattern.first,
                            "correctPattern" to pattern.second,
                            "context" to context,
                            "examples" to listOf("$errorText->$correctText"),
                            "confidence" to 0.85,
                            "frequency" to 1,
                            "lastSeen" to FieldValue.serverTimestamp()
                        ))
                    }
                }.await()
                
                Timber.d("Character substitution pattern reported: ${pattern.first} -> ${pattern.second}")
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to report character substitution")
        }
    }
    
    /**
     * Report amount reading correction to improve total detection
     * Example: OCR missed "Samtals: 1.234 kr" -> help system learn amount patterns
     */
    suspend fun reportAmountCorrection(
        ocrText: String,
        userCorrectedAmount: String,
        totalKeyword: String? = null
    ) {
        try {
            val docRef = learningDataRef.document(METADATA_DOC)
                .collection(AMOUNT_PATTERNS_COLLECTION)
                .document("total_amount_patterns")
            
            val updateData = mutableMapOf<String, Any>(
                "lastUpdated" to FieldValue.serverTimestamp(),
                "improvements" to FieldValue.arrayUnion("user_correction_${Date().time}")
            )
            
            // Add keyword if detected
            totalKeyword?.let {
                updateData["keywords"] = FieldValue.arrayUnion(it.lowercase())
            }
            
            // Add number format pattern
            val numberFormat = extractNumberFormat(userCorrectedAmount)
            if (numberFormat != null) {
                updateData["numberFormats"] = FieldValue.arrayUnion(numberFormat)
            }
            
            firestore.runTransaction { transaction ->
                transaction.update(docRef, updateData)
            }.await()
            
            Timber.d("Amount correction reported: $ocrText -> $userCorrectedAmount")
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to report amount correction")
        }
    }
    
    /**
     * Report successful OCR parse to improve confidence metrics
     */
    suspend fun reportSuccessfulParse(
        confidence: Float,
        parseType: String = "receipt"
    ) {
        try {
            val today = android.text.format.DateFormat.format("yyyy-MM-dd", Date()).toString()
            val docRef = learningDataRef.document(METADATA_DOC)
                .collection(PERFORMANCE_METRICS_COLLECTION)
                .document("daily_stats")
            
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                
                if (snapshot.exists()) {
                    transaction.update(docRef, mapOf(
                        "totalScans" to FieldValue.increment(1),
                        "successfulParses" to FieldValue.increment(1),
                        "averageConfidence" to ((snapshot.getDouble("averageConfidence") ?: 0.0) + confidence) / 2
                    ))
                } else {
                    transaction.set(docRef, mapOf(
                        "date" to today,
                        "totalScans" to 1,
                        "successfulParses" to 1,
                        "userCorrections" to 0,
                        "averageConfidence" to confidence.toDouble()
                    ))
                }
            }.await()
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to report successful parse")
        }
    }
    
    /**
     * Report user correction to track improvement needs
     */
    suspend fun reportUserCorrection() {
        try {
            val docRef = learningDataRef.document(METADATA_DOC)
                .collection(PERFORMANCE_METRICS_COLLECTION)
                .document("daily_stats")
            
            firestore.runTransaction { transaction ->
                transaction.update(docRef, mapOf(
                    "userCorrections" to FieldValue.increment(1)
                ))
            }.await()
            
            // Also update metadata total corrections
            learningDataRef.document(METADATA_DOC).update(
                "totalCorrections", FieldValue.increment(1)
            ).await()
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to report user correction")
        }
    }
    
    /**
     * Get current learning patterns for offline use
     */
    suspend fun downloadLearningPatterns(): LearningPatterns? {
        return try {
            val ocrPatterns = learningDataRef.document(METADATA_DOC)
                .collection(OCR_PATTERNS_COLLECTION)
                .get()
                .await()
            
            val amountPatterns = learningDataRef.document(METADATA_DOC)
                .collection(AMOUNT_PATTERNS_COLLECTION)
                .get()
                .await()
            
            LearningPatterns(
                characterSubstitutions = ocrPatterns.documents.associate { doc ->
                    doc.getString("errorPattern") to doc.getString("correctPattern")
                }.filterValues { it != null } as Map<String, String>,
                
                totalKeywords = amountPatterns.documents
                    .find { it.id == "total_amount_patterns" }
                    ?.get("keywords") as? List<String> ?: emptyList(),
                
                numberFormats = amountPatterns.documents
                    .find { it.id == "decimal_patterns" }
                    ?.get("formats") as? List<String> ?: emptyList()
            )
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to download learning patterns")
            null
        }
    }
    
    // Helper functions
    private fun findCharacterDifference(error: String, correct: String): Pair<String, String>? {
        if (error.length != correct.length) return null
        
        for (i in error.indices) {
            if (error[i] != correct[i]) {
                return error[i].toString() to correct[i].toString()
            }
        }
        return null
    }
    
    private fun extractNumberFormat(amount: String): String? {
        return when {
            amount.contains(".") && amount.contains(",") -> {
                if (amount.lastIndexOf(".") > amount.lastIndexOf(",")) "1,234.56" else "1.234,56"
            }
            amount.contains(".") -> "1234.56"
            amount.contains(",") -> "1234,56"
            else -> "1234"
        }
    }
}

/**
 * Data class for learning patterns
 */
data class LearningPatterns(
    val characterSubstitutions: Map<String, String>,
    val totalKeywords: List<String>,
    val numberFormats: List<String>
)