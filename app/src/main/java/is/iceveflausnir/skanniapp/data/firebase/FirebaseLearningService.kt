package `is`.iceveflausnir.skanniapp.data.firebase

import android.content.Context
import android.content.SharedPreferences
import `is`.iceveflausnir.skanniapp.utils.CorrectionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit

class FirebaseLearningService(
    context: Context,
    private val feedbackManager: UserFeedbackManager
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("firebase_learning", Context.MODE_PRIVATE)
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)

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

    private fun startPeriodicSync() {
        scope.launch {
            while (true) {
                try {
                    if (shouldSync()) {
                        syncLearningPatterns()
                    }
                    delay(TimeUnit.HOURS.toMillis(1))
                } catch (e: Exception) {
                    Timber.e(e, "Error in periodic sync")
                    delay(TimeUnit.MINUTES.toMillis(30))
                }
            }
        }
    }

    suspend fun syncLearningPatterns(): Boolean {
        return try {
            _isOnline.value = true
            Timber.d("🔄 Syncing learning patterns from Firebase...")
            val patterns = feedbackManager.downloadLearningPatterns()
            if (patterns != null) {
                _learningPatterns.value = patterns
                cachePatterns(patterns)
                updateLastSyncTime()
                Timber.i("✅ Learning patterns synced: ${patterns.characterSubstitutions.size} subs, ${patterns.totalKeywords.size} keywords")
                true
            } else {
                Timber.w("⚠️ Failed to download learning patterns")
                false
            }
        } catch (e: Exception) {
            _isOnline.value = false
            Timber.e(e, "❌ Failed to sync learning patterns")
            false
        }
    }

    fun getCurrentPatterns(): LearningPatterns? {
        return _learningPatterns.value ?: loadCachedPatterns()
    }

    fun reportOCRCorrection(
        originalText: String,
        correctedText: String,
        correctionType: CorrectionType
    ) {
        scope.launch {
            try {
                Timber.d("🎓 Reporting OCR correction: $correctionType - '$originalText' -> '$correctedText'")
                when (correctionType) {
                    CorrectionType.TOTAL_AMOUNT -> feedbackManager.reportAmountCorrection(originalText, correctedText)
                    CorrectionType.VAT_24_AMOUNT -> {
                        feedbackManager.reportAmountCorrection(originalText, correctedText)
                        Timber.d("💰 Reported 24% VAT correction: $originalText -> $correctedText")
                    }
                    CorrectionType.VAT_11_AMOUNT -> {
                        feedbackManager.reportAmountCorrection(originalText, correctedText)
                        Timber.d("💰 Reported 11% VAT correction: $originalText -> $correctedText")
                    }
                    else -> feedbackManager.reportUserCorrection()
                }
                Timber.d("✅ OCR correction reported: $correctionType")
                if (_isOnline.value) {
                    delay(2000)
                    syncLearningPatterns()
                }
            } catch (e: Exception) {
                Timber.e(e, "❌ Failed to report OCR correction")
            }
        }
    }

    fun reportSuccessfulParse(confidence: Float) {
        scope.launch {
            try {
                feedbackManager.reportSuccessfulParse(confidence)
            } catch (e: Exception) {
                Timber.e(e, "Failed to report successful parse")
            }
        }
    }

    fun reportCharacterSubstitution(errorText: String, correctedText: String) {
        scope.launch {
            try {
                feedbackManager.reportCharacterSubstitution(errorText, correctedText)
                Timber.d("Character substitution reported from AI teaching")
                if (_isOnline.value) {
                    delay(1500)
                    syncLearningPatterns()
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to report character substitution")
            }
        }
    }

    fun applyLearningPatterns(ocrText: String): String {
        val patterns = getCurrentPatterns()
        if (patterns == null) {
            Timber.d("📚 No learning patterns available")
            return ocrText
        }
        
        var improvedText = ocrText
        var substitutionsApplied = 0
        
        patterns.characterSubstitutions.forEach { (k, v) ->
            if (improvedText.contains(k, ignoreCase = true)) {
                improvedText = improvedText.replace(k, v, ignoreCase = true)
                substitutionsApplied++
                Timber.d("🔄 Applied substitution: '$k' -> '$v'")
            }
        }
        
        if (substitutionsApplied > 0) {
            Timber.i("✨ Applied $substitutionsApplied learning pattern(s) to OCR text")
        }
        
        return improvedText
    }

    fun getTotalAmountKeywords(): List<String> {
        val patterns = getCurrentPatterns()
        val keywords = patterns?.totalKeywords ?: listOf(
            "samtals", "alls", "total", "sum", "heildar", "til greiðslu"
        )
        Timber.d("📋 Using ${keywords.size} total amount keywords: ${keywords.take(3).joinToString(", ")}...")
        return keywords
    }

    fun isLikelyTotalAmount(text: String): Boolean {
        val keywords = getTotalAmountKeywords()
        return keywords.any { keyword -> text.lowercase().contains(keyword.lowercase()) }
    }

    private fun shouldSync(): Boolean {
        val lastSync = prefs.getLong(KEY_LAST_SYNC, 0L)
        val now = System.currentTimeMillis()
        val syncInterval = TimeUnit.HOURS.toMillis(SYNC_INTERVAL_HOURS)
        return (now - lastSync) >= syncInterval
    }

    private fun updateLastSyncTime() {
        prefs.edit().putLong(KEY_LAST_SYNC, System.currentTimeMillis()).apply()
    }

    private fun cachePatterns(patterns: LearningPatterns) {
        val cacheData = buildString {
            append("char_subs:")
            patterns.characterSubstitutions.forEach { (k, v) -> append("$k->$v,") }
            append(";keywords:")
            patterns.totalKeywords.forEach { append("$it,") }
            append(";formats:")
            patterns.numberFormats.forEach { append("$it,") }
        }
        prefs.edit().putString(KEY_CACHED_PATTERNS, cacheData).apply()
        Timber.d("Learning patterns cached")
    }

    private fun loadCachedPatterns(): LearningPatterns? {
        return try {
            val cacheData = prefs.getString(KEY_CACHED_PATTERNS, null) ?: return null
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
                                val parts = pair.split("->", limit = 2)
                                if (parts.size == 2) charSubs[parts[0]] = parts[1]
                            }
                        }
                    }
                    section.startsWith("keywords:") -> {
                        val kws = section.removePrefix("keywords:")
                        kws.split(",").forEach { kw -> if (kw.isNotBlank()) keywords.add(kw) }
                    }
                    section.startsWith("formats:") -> {
                        val fmts = section.removePrefix("formats:")
                        fmts.split(",").forEach { fmt -> if (fmt.isNotBlank()) formats.add(fmt) }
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

    fun cleanup() { job.cancel() }
}