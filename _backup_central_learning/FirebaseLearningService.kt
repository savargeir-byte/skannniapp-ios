package is.iceveflausnir.skanniapp.data.firebase

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * Firebase Learning Service
 * 
 * Background service that syncs learning patterns between local app and Firebase.
 * Automatically downloads improvements and uploads anonymous user corrections.
 */
class FirebaseLearningService(
    private val context: Context,
    private val feedbackManager: UserFeedbackManager
) {
    
    private val prefs: SharedPreferences = context.getSharedPreferences("firebase_learning", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    private val _learningPatterns = MutableStateFlow<LearningPatterns?>(null)
    val learningPatterns: StateFlow<LearningPatterns?> = _learningPatterns.asStateFlow()
    
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()
    
    companion object {
        private const val KEY_LAST_SYNC = "last_sync_timestamp"
        private const val KEY_CACHED_PATTERNS = "cached_patterns"
        private const val SYNC_INTERVAL_HOURS = 6L
    }
    
    init {
        startPeriodicSync()
        loadCachedPatterns()
    }
    
    /**
     * Start periodic background sync of learning patterns
     */
    private fun startPeriodicSync() {
        scope.launch {
            while (true) {
                try {
                    if (shouldSync()) {
                        syncLearningPatterns()
                    }
                    delay(TimeUnit.HOURS.toMillis(1)) // Check every hour
                } catch (e: Exception) {
                    Timber.e(e, "Error in periodic sync")
                    delay(TimeUnit.MINUTES.toMillis(30)) // Retry in 30 minutes on error
                }
            }
        }
    }
    
    /**
     * Force sync learning patterns from Firebase
     */
    suspend fun syncLearningPatterns(): Boolean {
        return try {
            _isOnline.value = true
            
            Timber.d("Syncing learning patterns from Firebase...")
            val patterns = feedbackManager.downloadLearningPatterns()
            
            if (patterns != null) {
                _learningPatterns.value = patterns
                cachePatterns(patterns)
                updateLastSyncTime()
                
                Timber.i("Learning patterns synced successfully")
                true
            } else {
                Timber.w("Failed to download learning patterns")
                false
            }
            
        } catch (e: Exception) {
            _isOnline.value = false
            Timber.e(e, "Failed to sync learning patterns")
            false
        }
    }
    
    /**
     * Get current learning patterns (cached or live)
     */
    fun getCurrentPatterns(): LearningPatterns? {
        return _learningPatterns.value ?: loadCachedPatterns()
    }
    
    /**
     * Report OCR correction and contribute to learning
     */
    suspend fun reportOCRCorrection(
        originalText: String,
        correctedText: String,
        correctionType: CorrectionType
    ) {
        scope.launch {
            try {
                when (correctionType) {
                    CorrectionType.CHARACTER_SUBSTITUTION -> {
                        feedbackManager.reportCharacterSubstitution(originalText, correctedText)
                    }
                    CorrectionType.AMOUNT_CORRECTION -> {
                        feedbackManager.reportAmountCorrection(originalText, correctedText)
                    }
                    CorrectionType.GENERAL_CORRECTION -> {
                        feedbackManager.reportUserCorrection()
                    }
                }
                
                Timber.d("OCR correction reported: $correctionType")
                
                // Trigger immediate sync if online
                if (_isOnline.value) {
                    delay(2000) // Small delay to allow Firebase to process
                    syncLearningPatterns()
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Failed to report OCR correction")
            }
        }
    }
    
    /**
     * Report successful OCR parse for metrics
     */
    suspend fun reportSuccessfulParse(confidence: Float) {
        scope.launch {
            try {
                feedbackManager.reportSuccessfulParse(confidence)
            } catch (e: Exception) {
                Timber.e(e, "Failed to report successful parse")
            }
        }
    }
    
    /**
     * Apply learning patterns to improve OCR text
     */
    fun applyLearningPatterns(ocrText: String): String {
        val patterns = getCurrentPatterns() ?: return ocrText
        
        var improvedText = ocrText
        
        // Apply character substitutions
        patterns.characterSubstitutions.forEach { (error, correct) ->
            improvedText = improvedText.replace(error, correct, ignoreCase = true)
        }
        
        return improvedText
    }
    
    /**
     * Get total amount keywords for improved detection
     */
    fun getTotalAmountKeywords(): List<String> {
        return getCurrentPatterns()?.totalKeywords ?: listOf(
            "samtals", "alls", "total", "sum", "heildar", "til greiðslu"
        )
    }
    
    /**
     * Check if amount text contains total keywords
     */
    fun isLikelyTotalAmount(text: String): Boolean {
        val keywords = getTotalAmountKeywords()
        return keywords.any { keyword ->
            text.lowercase().contains(keyword.lowercase())
        }
    }
    
    // Private helper methods
    private fun shouldSync(): Boolean {
        val lastSync = prefs.getLong(KEY_LAST_SYNC, 0L)
        val now = System.currentTimeMillis()
        val syncInterval = TimeUnit.HOURS.toMillis(SYNC_INTERVAL_HOURS)
        
        return (now - lastSync) >= syncInterval
    }
    
    private fun updateLastSyncTime() {
        prefs.edit()
            .putLong(KEY_LAST_SYNC, System.currentTimeMillis())
            .apply()
    }
    
    private fun cachePatterns(patterns: LearningPatterns) {
        // Simple JSON-like caching (in production, use proper serialization)
        val cacheData = buildString {
            append("char_subs:")
            patterns.characterSubstitutions.forEach { (k, v) -> 
                append("$k->$v,") 
            }
            append(";keywords:")
            patterns.totalKeywords.forEach { append("$it,") }
            append(";formats:")
            patterns.numberFormats.forEach { append("$it,") }
        }
        
        prefs.edit()
            .putString(KEY_CACHED_PATTERNS, cacheData)
            .apply()
        
        Timber.d("Learning patterns cached")
    }
    
    private fun loadCachedPatterns(): LearningPatterns? {
        return try {
            val cacheData = prefs.getString(KEY_CACHED_PATTERNS, null) ?: return null
            
            // Parse simple cache format (in production, use proper serialization)
            val charSubs = mutableMapOf<String, String>()
            val keywords = mutableListOf<String>()
            val formats = mutableListOf<String>()
            
            val sections = cacheData.split(";")
            sections.forEach { section ->
                when {
                    section.startsWith("char_subs:") -> {
                        val subs = section.removePrefix("char_subs:")
                        subs.split(",").forEach { pair ->
                            if (pair.contains("->")) {
                                val (k, v) = pair.split("->", limit = 2)
                                charSubs[k] = v
                            }
                        }
                    }
                    section.startsWith("keywords:") -> {
                        val kws = section.removePrefix("keywords:")
                        kws.split(",").forEach { kw ->
                            if (kw.isNotBlank()) keywords.add(kw)
                        }
                    }
                    section.startsWith("formats:") -> {
                        val fmts = section.removePrefix("formats:")
                        fmts.split(",").forEach { fmt ->
                            if (fmt.isNotBlank()) formats.add(fmt)
                        }
                    }
                }
            }
            
            val patterns = LearningPatterns(charSubs, keywords, formats)
            _learningPatterns.value = patterns
            
            Timber.d("Loaded cached learning patterns: ${charSubs.size} substitutions, ${keywords.size} keywords")
            patterns
            
        } catch (e: Exception) {
            Timber.e(e, "Failed to load cached patterns")
            null
        }
    }
    
    /**
     * Clean up resources
     */
    fun cleanup() {
        scope.cancel()
    }
}

/**
 * Types of OCR corrections
 */
enum class CorrectionType {
    CHARACTER_SUBSTITUTION,  // 6 -> ó
    AMOUNT_CORRECTION,      // Wrong total amount
    GENERAL_CORRECTION      // Other user correction
}