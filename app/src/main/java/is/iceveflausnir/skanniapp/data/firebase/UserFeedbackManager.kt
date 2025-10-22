package `is`.iceveflausnir.skanniapp.data.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import java.util.Date

/**
 * Central Learning System - User Feedback Manager
 */
class UserFeedbackManager {
    private val firestore = FirebaseFirestore.getInstance()
    private val learningDataRef = firestore.collection("learningData")

    companion object {
        private const val METADATA_DOC = "metadata"
        private const val OCR_PATTERNS_COLLECTION = "ocrLearningPatterns"
        private const val AMOUNT_PATTERNS_COLLECTION = "amountPatterns"
        private const val PERFORMANCE_METRICS_COLLECTION = "performanceMetrics"
    }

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

                firestore.runTransaction { transaction ->
                    val snapshot = transaction.get(docRef)
                    if (snapshot.exists()) {
                        transaction.update(
                            docRef,
                            mapOf(
                                "frequency" to FieldValue.increment(1),
                                "lastSeen" to FieldValue.serverTimestamp(),
                                "examples" to FieldValue.arrayUnion("$errorText->$correctText")
                            )
                        )
                    } else {
                        transaction.set(
                            docRef,
                            mapOf(
                                "errorPattern" to pattern.first,
                                "correctPattern" to pattern.second,
                                "context" to context,
                                "examples" to listOf("$errorText->$correctText"),
                                "confidence" to 0.85,
                                "frequency" to 1,
                                "lastSeen" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()

                Timber.d("Character substitution pattern reported: ${pattern.first} -> ${pattern.second}")
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to report character substitution")
        }
    }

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

            totalKeyword?.let {
                updateData["keywords"] = FieldValue.arrayUnion(it.lowercase())
            }

            val numberFormat = extractNumberFormat(userCorrectedAmount)
            if (numberFormat != null) {
                updateData["numberFormats"] = FieldValue.arrayUnion(numberFormat)
            }

            // Upsert total_amount_patterns (merge to create if missing)
            docRef.set(updateData, SetOptions.merge()).await()

            // Also upsert decimal_patterns for number format discovery so downloads will pick it up
            numberFormat?.let { fmt ->
                val decimalDoc = learningDataRef.document(METADATA_DOC)
                    .collection(AMOUNT_PATTERNS_COLLECTION)
                    .document("decimal_patterns")
                decimalDoc.set(
                    mapOf(
                        "formats" to FieldValue.arrayUnion(fmt),
                        "lastUpdated" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }

            Timber.d("Amount correction reported: $ocrText -> $userCorrectedAmount")
        } catch (e: Exception) {
            Timber.e(e, "Failed to report amount correction")
        }
    }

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
                    transaction.update(
                        docRef,
                        mapOf(
                            "totalScans" to FieldValue.increment(1),
                            "successfulParses" to FieldValue.increment(1),
                            "averageConfidence" to ((snapshot.getDouble("averageConfidence") ?: 0.0) + confidence) / 2
                        )
                    )
                } else {
                    transaction.set(
                        docRef,
                        mapOf(
                            "date" to today,
                            "totalScans" to 1,
                            "successfulParses" to 1,
                            "userCorrections" to 0,
                            "averageConfidence" to confidence.toDouble()
                        )
                    )
                }
            }.await()
        } catch (e: Exception) {
            Timber.e(e, "Failed to report successful parse")
        }
    }

    suspend fun reportUserCorrection() {
        try {
            val statsDoc = learningDataRef.document(METADATA_DOC)
                .collection(PERFORMANCE_METRICS_COLLECTION)
                .document("daily_stats")

            // Upsert daily_stats and increment userCorrections
            statsDoc.set(
                mapOf(
                    "userCorrections" to FieldValue.increment(1),
                    "lastSeen" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            // Upsert totalCorrections on metadata
            learningDataRef.document(METADATA_DOC)
                .set(
                    mapOf(
                        "totalCorrections" to FieldValue.increment(1),
                        "lastSeen" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
        } catch (e: Exception) {
            Timber.e(e, "Failed to report user correction")
        }
    }

    suspend fun downloadLearningPatterns(): LearningPatterns? {
        return try {
            val ocrPatternsSnap = learningDataRef.document(METADATA_DOC)
                .collection(OCR_PATTERNS_COLLECTION)
                .get()
                .await()

            val amountPatternsSnap = learningDataRef.document(METADATA_DOC)
                .collection(AMOUNT_PATTERNS_COLLECTION)
                .get()
                .await()

            val charSubs = mutableMapOf<String, String>()
            for (doc in ocrPatternsSnap.documents) {
                val error = doc.getString("errorPattern")
                val correct = doc.getString("correctPattern")
                if (error != null && correct != null) {
                    charSubs[error] = correct
                }
            }

            val totalKeywords = amountPatternsSnap.documents
                .find { it.id == "total_amount_patterns" }
                ?.get("keywords")
                ?.let { list -> (list as? List<*>)?.mapNotNull { it as? String } }
                ?: emptyList()

            val numberFormats = amountPatternsSnap.documents
                .find { it.id == "decimal_patterns" }
                ?.get("formats")
                ?.let { list -> (list as? List<*>)?.mapNotNull { it as? String } }
                ?: emptyList()

            LearningPatterns(
                characterSubstitutions = charSubs,
                totalKeywords = totalKeywords,
                numberFormats = numberFormats
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to download learning patterns")
            null
        }
    }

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

data class LearningPatterns(
    val characterSubstitutions: Map<String, String>,
    val totalKeywords: List<String>,
    val numberFormats: List<String>
)