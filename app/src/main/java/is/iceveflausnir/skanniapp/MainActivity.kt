package `is`.iceveflausnir.skanniapp

import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import android.util.Log
import java.time.LocalDate
import java.time.YearMonth
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.firestore.FirebaseFirestore

import `is`.iceveflausnir.skanniapp.BuildConfig
import `is`.iceveflausnir.skanniapp.ui.theme.SkanniAppTheme
import `is`.iceveflausnir.skanniapp.ui.SkanniHomeScreen
import `is`.iceveflausnir.skanniapp.ui.OverviewScreen
import `is`.iceveflausnir.skanniapp.ui.InvoiceFormScreen
import `is`.iceveflausnir.skanniapp.ui.AboutScreen
import `is`.iceveflausnir.skanniapp.ui.HelpScreen
import `is`.iceveflausnir.skanniapp.ui.settings.SettingsScreen
import `is`.iceveflausnir.skanniapp.ui.auth.AuthScreen
import `is`.iceveflausnir.skanniapp.ui.scanner.InvoiceScannerScreen
import `is`.iceveflausnir.skanniapp.ui.notifications.NotificationScreen
import `is`.iceveflausnir.skanniapp.data.InvoiceStore
import `is`.iceveflausnir.skanniapp.model.InvoiceRecord
import `is`.iceveflausnir.skanniapp.utils.IcelandicInvoiceParser
import `is`.iceveflausnir.skanniapp.utils.CsvExporter
import `is`.iceveflausnir.skanniapp.utils.JsonExporter
import `is`.iceveflausnir.skanniapp.firebase.FirebaseDataService
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.common.InputImage
import android.graphics.BitmapFactory
import `is`.iceveflausnir.skanniapp.utils.ImageEnhancementUtil
import `is`.iceveflausnir.skanniapp.data.firebase.FirebaseLearningService
import `is`.iceveflausnir.skanniapp.data.firebase.UserFeedbackManager
import `is`.iceveflausnir.skanniapp.utils.CorrectionType
import `is`.iceveflausnir.skanniapp.firebase.FirebaseAuthService
import `is`.iceveflausnir.skanniapp.ocr.AiOcrProcessor
import `is`.iceveflausnir.skanniapp.utils.DuplicateChecker
import `is`.iceveflausnir.skanniapp.utils.DuplicateCandidate
import `is`.iceveflausnir.skanniapp.utils.InvoiceHasher
import `is`.iceveflausnir.skanniapp.ui.components.DuplicateWarningDialog

class MainActivity : ComponentActivity() {
    val invoiceStore by lazy { InvoiceStore(this) }
    val firebaseData by lazy { FirebaseDataService(applicationContext) }
    val invoiceRepository by lazy { `is`.iceveflausnir.skanniapp.repository.InvoiceRepository(this) }
    
    companion object {
        private const val TAG = "MainActivity"
    }
    
    // Request notification permission for Android 13+
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Log.d(TAG, "✅ Notification permission granted")
            getFcmToken()
        } else {
            Log.w(TAG, "⚠️ Notification permission denied")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SkanniAppTheme {
                AppRoot()
            }
        }
        
        // Request notification permission and get FCM token
        requestNotificationPermission()
        
        // Initialize OCR learning service for parser
        try {
            val learningService = FirebaseLearningService(this, UserFeedbackManager())
            IcelandicInvoiceParser.initializeLearningService(learningService)
            Log.d(TAG, "✅ AI Learning Service initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to initialize AI Learning Service", e)
        }
        
        // Initialize background sync for offline mode
        try {
            `is`.iceveflausnir.skanniapp.workers.SyncWorker.schedulePeriodicSync(this)
        } catch (_: Exception) {}
        
        // Handle deep link from intent
        handleDeepLink(intent)
    }
    
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }
    
    /**
     * Handle deep link to specific invoice
     */
    private fun handleDeepLink(intent: Intent?) {
        intent?.data?.let { uri ->
            Log.d(TAG, "🔗 Deep link received: $uri")
            
            // skanniapp://invoice/{id} or https://skanniapp.is/invoice/{id}
            if (uri.pathSegments.isNotEmpty() && uri.pathSegments[0] == "invoice") {
                val invoiceId = uri.pathSegments.getOrNull(1)
                if (invoiceId != null) {
                    Log.d(TAG, "📄 Opening invoice: $invoiceId")
                    // TODO: Navigate to invoice detail screen
                    // For now, just log it - will be handled when we integrate InvoiceViewModel
                } else {
                    Log.w(TAG, "⚠️ Deep link missing invoice ID")
                }
            }
        }
    }
    
    /**
     * Request notification permission (Android 13+)
     */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Log.d(TAG, "📱 Requesting notification permission (Android 13+)")
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // For older Android versions, permission is granted by default
            Log.d(TAG, "📱 Notification permission granted by default (Android < 13)")
            getFcmToken()
        }
    }
    
    /**
     * Get FCM token and save to Firestore
     */
    private fun getFcmToken() {
        FirebaseMessaging.getInstance().token
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val token = task.result
                    Log.d(TAG, "🔑 FCM Token obtained")
                    saveFcmTokenToFirestore(token)
                } else {
                    Log.e(TAG, "❌ Failed to get FCM token: ${task.exception}")
                }
            }
    }
    
    /**
     * Save FCM token to Firestore user document
     */
    private fun saveFcmTokenToFirestore(token: String) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid
        
        if (userId == null) {
            Log.w(TAG, "⚠️ Cannot save FCM token - user not authenticated")
            return
        }
        
        Log.d(TAG, "💾 Saving FCM token to Firestore for user: $userId")
        
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(userId)
            .update("fcmToken", token)
            .addOnSuccessListener {
                Log.d(TAG, "✅ FCM token saved to Firestore")
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "⚠️ Update failed, trying merge: ${e.message}")
                
                // If update fails, try to set with merge
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(userId)
                    .set(mapOf("fcmToken" to token), com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        Log.d(TAG, "✅ FCM token saved (merged)")
                    }
                    .addOnFailureListener { e2 ->
                        Log.e(TAG, "❌ Error saving FCM token: ${e2.message}")
                    }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val activity = androidx.compose.ui.platform.LocalContext.current as MainActivity
    val scope = rememberCoroutineScope()
    val aiOcr by remember { mutableStateOf(AiOcrProcessor(activity)) }
    val authService = remember { FirebaseAuthService(activity) }
    
    // Check if user is logged in - if not, show auth screen
    val isLoggedIn by authService.currentUser.collectAsState()
    val initialScreen = if (isLoggedIn != null) "home" else "auth"
    
    var navScreen by remember { mutableStateOf(initialScreen) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var notes by remember { mutableStateOf(activity.invoiceStore.loadAll()) }
    var showScanner by remember { mutableStateOf(false) }
    var currentInvoice by remember { mutableStateOf<InvoiceRecord?>(null) }
    var autoStartScan by remember { mutableStateOf(false) }
    
    // Duplicate detection state
    val duplicateChecker = remember { DuplicateChecker(activity.invoiceRepository.invoiceDao) }
    var showDuplicateDialog by remember { mutableStateOf(false) }
    var duplicateCandidates by mutableStateOf<List<DuplicateCandidate>>(emptyList())
    var pendingInvoice by remember { mutableStateOf<`is`.iceveflausnir.skanniapp.database.entities.LocalInvoice?>(null) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }

    fun normalizeDate(input: String?): String {
        if (input.isNullOrBlank()) return LocalDate.now().toString()
        return try { LocalDate.parse(input).toString() } catch (_: Exception) { LocalDate.now().toString() }
    }
    fun ensureMonthKey(dateIso: String): String = try { dateIso.substring(0, 7) } catch (_: Exception) { YearMonth.now().toString() }

    suspend fun ocrFromUri(uri: Uri): String {
        return try {
            activity.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return ""
                val enhanced = ImageEnhancementUtil.enhanceForOCR(bmp)
                val image = InputImage.fromBitmap(enhanced, 0)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val result = recognizer.process(image).await()
                result.text
            } ?: ""
        } catch (_: Exception) { "" }
    }

    // Raw full-image OCR without enhancement (as an extra fallback)
    suspend fun ocrFromUriRaw(uri: Uri): String {
        return try {
            activity.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return ""
                val image = InputImage.fromBitmap(bmp, 0)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val result = recognizer.process(image).await()
                result.text
            } ?: ""
        } catch (_: Exception) { "" }
    }

    Scaffold { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                showScanner -> {
                    InvoiceScannerScreen(
                        onClose = { showScanner = false },
                        onResult = { scannedText, imageUri ->
                            showScanner = false
                            scope.launch {
                                try {
                                    // PHASE 1: Fast ML Kit OCR - process immediately for user
                                    val mlCandidates = mutableListOf<Pair<String,String>>()

                                    // 1) Live preview text
                                    if (scannedText.isNotBlank()) {
                                        mlCandidates += "live" to scannedText
                                    }

                                    // 2) ML Kit on enhanced image (captured)
                                    if (imageUri != null) {
                                        val mlEnhanced = ocrFromUri(imageUri)
                                        if (mlEnhanced.isNotBlank()) mlCandidates += "ml_enhanced" to mlEnhanced
                                    }

                                    // 3) Raw full-image ML Kit (no enhancement)
                                    if (imageUri != null) {
                                        val mlRaw = ocrFromUriRaw(imageUri)
                                        if (mlRaw.isNotBlank()) mlCandidates += "ml_raw" to mlRaw
                                    }

                                    // If nothing produced text, keep possibly empty scannedText to proceed gracefully
                                    if (mlCandidates.isEmpty()) mlCandidates += "empty" to scannedText
                                    
                                    // PHASE 2: AI OCR in background for learning (don't block user)
                                    val capturedImageUri = imageUri
                                    
                                    // Store AI job for async execution after we show ML results to user
                                    // This will run AI OCR, then compare with bestText
                                    var aiTextResult: String? = null
                                    if (BuildConfig.OPENAI_API_KEY.isNotEmpty() && capturedImageUri != null) {
                                        // Start AI OCR immediately in background (non-blocking)
                                        launch {
                                            try {
                                                android.util.Log.d("Main", "🤖 Starting background AI OCR for learning...")
                                                activity.contentResolver.openInputStream(capturedImageUri)?.use { input ->
                                                    val bmp = android.graphics.BitmapFactory.decodeStream(input)
                                                    if (bmp != null) {
                                                        aiTextResult = aiOcr.processImage(bmp)
                                                        android.util.Log.d("Main", "🤖 AI OCR completed: ${aiTextResult?.length ?: 0} chars")
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                android.util.Log.e("Main", "🤖 Background AI OCR failed: ${e.message}")
                                            }
                                        }
                                    }

                                    // Evaluate ML candidates by parsing (fast, user sees this immediately)
                                    var bestSource = mlCandidates.first().first
                                    var bestText = mlCandidates.first().second
                                    var bestScore = -1.0f
                                    for ((src, txt) in mlCandidates) {
                                        val p = IcelandicInvoiceParser.parseInvoiceText(txt)
                                        val hasAmount = (p.amount > 0)
                                        // Score: amount bonus + confidence + length factor (tiny weight)
                                        val score = (if (hasAmount) 1f else 0f) * 1.0f + p.confidence + (txt.length.coerceAtMost(4000) / 4000f) * 0.1f
                                        android.util.Log.d("Main", "ML OCR candidate '$src': len=${'$'}{txt.length}, amount=${'$'}{p.amount}, vat=${'$'}{p.vat}, conf=${'$'}{p.confidence}, score=${'$'}score")
                                        if (score > bestScore) {
                                            bestScore = score
                                            bestSource = src
                                            bestText = txt
                                        }
                                    }

                                    android.util.Log.d("Main", "✅ Selected ML OCR source='$bestSource' with len=${'$'}{bestText.length}")
                                    var parsed = IcelandicInvoiceParser.parseInvoiceText(bestText)
                                    val date = normalizeDate(parsed.date)
                                    
                                    // Get current user for offline storage
                                    val currentUser = FirebaseAuth.getInstance().currentUser
                                    val userId = currentUser?.uid ?: "anonymous"
                                    
                                    // Create LocalInvoice for offline-first storage
                                    val invoiceId = java.util.UUID.randomUUID().toString()
                                    val invoiceDate = java.util.Date(System.currentTimeMillis())
                                    
                                    // Generate hashes for duplicate detection
                                    val imageHash = if (imageUri != null) {
                                        try {
                                            `is`.iceveflausnir.skanniapp.utils.InvoiceHasher().hashImage(imageUri, activity)
                                        } catch (e: Exception) {
                                            android.util.Log.w("Main", "Failed to generate image hash: ${e.message}")
                                            null
                                        }
                                    } else null
                                    
                                    val metadataHash = `is`.iceveflausnir.skanniapp.utils.InvoiceHasher()
                                        .hashMetadata(parsed.vendor, invoiceDate, parsed.amount)
                                    
                                    val localInvoice = `is`.iceveflausnir.skanniapp.database.entities.LocalInvoice(
                                        id = invoiceId,
                                        vendorName = parsed.vendor,
                                        date = invoiceDate,
                                        amount = parsed.amount,
                                        vat = parsed.vat,
                                        totalAmount = parsed.amount + parsed.vat,
                                        invoiceNumber = parsed.invoiceNumber,
                                        category = null,
                                        notes = null,
                                        itemsSummary = parsed.itemsSummary.takeIf { it.isNotEmpty() },
                                        imageUri = imageUri?.toString() ?: "",
                                        imageLocalPath = imageUri?.path,
                                        imageHash = imageHash,
                                        metadataHash = metadataHash,
                                        synced = false,
                                        userId = userId
                                    )
                                    
                                    // CHECK FOR DUPLICATES before saving
                                    if (imageUri != null) {
                                        try {
                                            val duplicateResult = duplicateChecker.findDuplicates(
                                                imageUri = imageUri,
                                                vendor = parsed.vendor,
                                                amount = parsed.amount,
                                                date = java.util.Date(System.currentTimeMillis()),
                                                context = activity
                                            )
                                            
                                            if (duplicateResult.isDuplicate && duplicateResult.candidates.isNotEmpty()) {
                                                android.util.Log.d("Main", "⚠️ Potential duplicates found: ${duplicateResult.candidates.size}")
                                                // Store pending invoice and show dialog
                                                pendingInvoice = localInvoice
                                                pendingImageUri = imageUri
                                                duplicateCandidates = duplicateResult.candidates
                                                showDuplicateDialog = true
                                                return@launch // Don't save yet, wait for user decision
                                            }
                                        } catch (e: Exception) {
                                            android.util.Log.e("Main", "Duplicate check failed: ${e.message}", e)
                                            // Continue with save if duplicate check fails
                                        }
                                    }
                                    
                                    // Save with offline-first repository
                                    scope.launch {
                                        val result = activity.invoiceRepository.saveInvoice(localInvoice)
                                        if (result.isSuccess) {
                                            android.util.Log.d("Main", "✅ Invoice saved offline-first: $invoiceId")
                                        } else {
                                            android.util.Log.e("Main", "❌ Failed to save invoice: ${result.exceptionOrNull()?.message}")
                                        }
                                    }
                                    
                                    // Also save to old InvoiceStore for backward compatibility (will phase out)
                                    var invoice = InvoiceRecord(
                                        id = System.currentTimeMillis(),
                                        date = date,
                                        monthKey = ensureMonthKey(date),
                                        vendor = parsed.vendor,
                                        amount = parsed.amount,
                                        vat = parsed.vat,
                                        vat24 = parsed.vat24,
                                        vat11 = parsed.vat11,
                                        imagePath = imageUri?.toString(),
                                        invoiceNumber = parsed.invoiceNumber,
                                        itemsSummary = parsed.itemsSummary.takeIf { it.isNotEmpty() },
                                        ocrText = bestText
                                    )
                                    activity.invoiceStore.add(invoice)
                                    notes = activity.invoiceStore.loadAll()
                                    currentInvoice = invoice
                                    autoStartScan = true
                                    navScreen = "overview"
                                    Toast.makeText(activity, "Reikningur vistaður", Toast.LENGTH_SHORT).show()

                                    // PHASE 3: Compare AI vs ML after AI completes (in background)
                                    val mlTextForComparison = bestText // Capture ML text for AI comparison
                                    if (BuildConfig.OPENAI_API_KEY.isNotEmpty()) {
                                        launch {
                                            // Wait for AI OCR to complete (it's running in parallel)
                                            kotlinx.coroutines.delay(100) // Give AI a moment to start
                                            var attempts = 0
                                            while (aiTextResult == null && attempts < 600) { // Wait up to 60 seconds
                                                kotlinx.coroutines.delay(100)
                                                attempts++
                                            }
                                            
                                            val aiText = aiTextResult
                                            if (!aiText.isNullOrBlank()) {
                                                try {
                                                    android.util.Log.d("Main", "🤖 AI teaching ML: comparing ${mlTextForComparison.length} ML chars vs ${aiText.length} AI chars")
                                                    IcelandicInvoiceParser.reportAiTeaching(mlTextForComparison, aiText)
                                                    
                                                    // Parse both and compare
                                                    val mlParse = IcelandicInvoiceParser.parseInvoiceText(mlTextForComparison)
                                                    val aiParse = IcelandicInvoiceParser.parseInvoiceText(aiText)
                                                    
                                                    android.util.Log.d("Main", "🤖 ML: amount=${mlParse.amount}, vat=${mlParse.vat}, conf=${mlParse.confidence}")
                                                    android.util.Log.d("Main", "🤖 AI: amount=${aiParse.amount}, vat=${aiParse.vat}, conf=${aiParse.confidence}")
                                                    
                                                    // If AI significantly better (has amount when ML doesn't, or 20%+ better confidence)
                                                    val aiSignificantlyBetter = (aiParse.amount > 0 && mlParse.amount <= 0) ||
                                                        (aiParse.amount > 0 && aiParse.confidence > mlParse.confidence + 0.2f)
                                                    
                                                    if (aiSignificantlyBetter) {
                                                        android.util.Log.w("Main", "🤖 AI significantly better! Updating invoice with AI parse.")
                                                        // TODO: Update the saved invoice with AI data
                                                        // This would require passing invoice ID and updating it
                                                    } else {
                                                        android.util.Log.d("Main", "🤖 ML OCR was good enough. Learning recorded for future.")
                                                    }
                                                } catch (e: Exception) {
                                                    android.util.Log.e("Main", "🤖 AI comparison failed: ${e.message}")
                                                }
                                            } else {
                                                android.util.Log.w("Main", "🤖 AI OCR did not complete or returned empty")
                                            }
                                        }
                                    }

                                    // Try cloud sync (image then metadata)
                                    try {
                                        val auth = FirebaseAuth.getInstance()
                                        if (auth.currentUser == null) {
                                            // Gate behind Google Sign-In when not authenticated
                                            activity.invoiceStore.update(invoice.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.NOT_SYNCED))
                                            notes = activity.invoiceStore.loadAll()
                                            Toast.makeText(activity, "Skráðu þig inn með Google til að samstilla", Toast.LENGTH_LONG).show()
                                            navScreen = "auth"
                                        } else {
                                            val localImage = invoice.imagePath
                                            if (!localImage.isNullOrBlank() && !localImage.startsWith("http")) {
                                                val url = activity.firebaseData.uploadImage(localImage, invoice.id).getOrNull()
                                                if (url != null) {
                                                    invoice = invoice.copy(cloudImageUrl = url)
                                                    activity.invoiceStore.update(invoice.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.SYNCING))
                                                    notes = activity.invoiceStore.loadAll()
                                                }
                                            }
                                            val res = activity.firebaseData.uploadInvoice(invoice)
                                            if (res.isSuccess) {
                                                activity.invoiceStore.update(invoice.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.SYNCED))
                                            } else {
                                                activity.invoiceStore.update(invoice.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.SYNC_FAILED))
                                            }
                                            notes = activity.invoiceStore.loadAll()
                                        }
                                    } catch (_: Exception) {
                                        // ignore; user can trigger manual sync from settings
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(activity, "Gat ekki vistað: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
                navScreen == "home" -> {
                    SkanniHomeScreen(
                        onOverview = { navScreen = "overview" },
                        onScan = { showScanner = true; autoStartScan = false },
                        onSendExcel = {
                            val file = CsvExporter.exportMonthlyInvoiceReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) CsvExporter.sendViaEmail(activity, file) else Toast.makeText(activity, "Engin gögn fyrir mánuð", Toast.LENGTH_SHORT).show()
                        },
                        onMenu = { navScreen = "settings" },
                        onAbout = { navScreen = "about" },
                        onHelp = { navScreen = "help" },
                        onNotifications = { navScreen = "notifications" },
                        onLogout = {
                            scope.launch {
                                authService.signOut()
                                navScreen = "auth"
                                Toast.makeText(activity, "Útskráður", Toast.LENGTH_SHORT).show()
                            }
                        },
                        autoStartScan = autoStartScan,
                        processingActive = false,
                        onExportCsv = {
                            val file = CsvExporter.exportMonthlyInvoiceReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) CsvExporter.shareViaCsv(activity, file)
                        },
                        onExportJson = {
                            val file = JsonExporter.exportMonthlyReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) JsonExporter.share(activity, file)
                        }
                    )
                }
                navScreen == "overview" -> {
                    OverviewScreen(
                        notes = notes,
                        selectedMonth = selectedMonth,
                        onMonthChange = { selectedMonth = it },
                        onBack = { navScreen = "home"; autoStartScan = false },
                        onExportCsv = {
                            val file = CsvExporter.exportMonthlyInvoiceReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) CsvExporter.shareViaCsv(activity, file)
                        },
                        onExportJson = {
                            val file = JsonExporter.exportMonthlyReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) JsonExporter.share(activity, file)
                        },
                        onOpenImage = { inv ->
                            inv.imagePath?.let { path ->
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(path), "image/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activity.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(activity, "Gat ekki opnað mynd", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onDelete = { inv ->
                            activity.invoiceStore.deleteById(inv.id)
                            notes = activity.invoiceStore.loadAll()
                        },
                        onEdit = { inv -> currentInvoice = inv; navScreen = "form" }
                    )
                }
                navScreen == "settings" -> {
                    SettingsScreen(
                        onNavigateBack = { navScreen = "home" },
                        onCloudSync = {
                            scope.launch {
                                val user = FirebaseAuth.getInstance().currentUser
                                if (user == null) {
                                    Toast.makeText(activity, "Vinsamlegast skráðu þig inn með Google", Toast.LENGTH_SHORT).show()
                                    navScreen = "auth"
                                    return@launch
                                }
                                Toast.makeText(activity, "Samstilli við skýið...", Toast.LENGTH_SHORT).show()
                                // Debug probe write first to surface App Check / rules errors quickly
                                try {
                                    val probe = activity.firebaseData.debugProbeWrite()
                                    if (probe.isFailure) {
                                        val msg = probe.exceptionOrNull()?.message ?: "probe failed"
                                        Toast.makeText(activity, "Probe villa: $msg", Toast.LENGTH_LONG).show()
                                    }
                                    // Optional: backfill imagePath for compatibility if needed
                                    try {
                                        val fixed = activity.firebaseData.backfillImagePathCompatibility()
                                        fixed.onSuccess { count ->
                                            if (count > 0) {
                                                Toast.makeText(activity, "Lagaði $count myndaslóðir", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } catch (_: Exception) { }
                                } catch (_: Exception) {}
                                val result = activity.firebaseData.performFullSync(notes)
                                if (result.isSuccess) {
                                    Toast.makeText(activity, "Samstilling lokið", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(activity, "Villa kom upp við samstillingu", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onBackup = { Toast.makeText(activity, "Öryggisafrit kemur síðar", Toast.LENGTH_SHORT).show() },
                        syncStatus = "Staða: Local",
                        onExportSettings = { Toast.makeText(activity, "Útflutningur kemur síðar", Toast.LENGTH_SHORT).show() },
                        onImportSettings = { Toast.makeText(activity, "Innflutningur kemur síðar", Toast.LENGTH_SHORT).show() },
                        onClearCache = {
                            activity.cacheDir.listFiles()?.forEach { if (it.name.startsWith("temp_") || it.name.endsWith(".tmp")) it.delete() }
                            Toast.makeText(activity, "Skyndiminni hreinsað", Toast.LENGTH_SHORT).show()
                        },
                        onAbout = { navScreen = "about" },
                        onHelp = { navScreen = "help" },
                        onThemeChanged = { /* Hook up SettingsManager later */ },
                        onLanguageChanged = { _ -> /* Recreate later */ },
                        onSignOut = { navScreen = "auth" }
                    )
                }
                navScreen == "about" -> {
                    AboutScreen(
                        onBack = { navScreen = "home" }
                    )
                }
                navScreen == "help" -> {
                    HelpScreen(
                        onBack = { navScreen = "home" }
                    )
                }
                navScreen == "form" -> {
                    InvoiceFormScreen(
                        invoice = currentInvoice,
                        onSave = { updated ->
                            val baseId = currentInvoice?.id ?: System.currentTimeMillis()
                            // Report corrections to learning if fields changed
                            currentInvoice?.let { original ->
                                if (updated.vendor != original.vendor && updated.vendor.isNotBlank() && original.vendor.isNotBlank()) {
                                    IcelandicInvoiceParser.reportUserCorrection(original.vendor, updated.vendor, CorrectionType.STORE_NAME)
                                }
                                if (updated.amount != original.amount) {
                                    IcelandicInvoiceParser.reportUserCorrection(original.amount.toString(), updated.amount.toString(), CorrectionType.TOTAL_AMOUNT)
                                }
                                if (updated.date != original.date) {
                                    IcelandicInvoiceParser.reportUserCorrection(original.date, updated.date, CorrectionType.DATE)
                                }
                                // v1.0.43 - Report VAT breakdown corrections
                                if (updated.vat24 != original.vat24) {
                                    IcelandicInvoiceParser.reportUserCorrection(original.vat24.toString(), updated.vat24.toString(), CorrectionType.VAT_24_AMOUNT)
                                }
                                if (updated.vat11 != original.vat11) {
                                    IcelandicInvoiceParser.reportUserCorrection(original.vat11.toString(), updated.vat11.toString(), CorrectionType.VAT_11_AMOUNT)
                                }
                            }
                            activity.invoiceStore.update(updated.copy(id = baseId))
                            notes = activity.invoiceStore.loadAll()
                            navScreen = "overview"

                            // Try cloud sync as well on manual save
                            scope.launch {
                                try {
                                    val auth = FirebaseAuth.getInstance()
                                    if (auth.currentUser == null) {
                                        activity.invoiceStore.update(updated.copy(id = baseId, cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.NOT_SYNCED))
                                        notes = activity.invoiceStore.loadAll()
                                        Toast.makeText(activity, "Skráðu þig inn með Google til að samstilla", Toast.LENGTH_LONG).show()
                                        navScreen = "auth"
                                    } else {
                                        var toSync = updated.copy(id = baseId)
                                        val localImage = toSync.imagePath
                                        if (!localImage.isNullOrBlank() && !localImage.startsWith("http")) {
                                            val url = activity.firebaseData.uploadImage(localImage, baseId).getOrNull()
                                            if (url != null) {
                                                toSync = toSync.copy(cloudImageUrl = url)
                                                activity.invoiceStore.update(toSync.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.SYNCING))
                                                notes = activity.invoiceStore.loadAll()
                                            }
                                        }
                                        val res = activity.firebaseData.uploadInvoice(toSync)
                                        if (res.isSuccess) {
                                            activity.invoiceStore.update(toSync.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.SYNCED))
                                        } else {
                                            activity.invoiceStore.update(toSync.copy(cloudSyncStatus = `is`.iceveflausnir.skanniapp.model.CloudSyncStatus.SYNC_FAILED))
                                        }
                                        notes = activity.invoiceStore.loadAll()
                                    }
                                } catch (_: Exception) { }
                            }
                        },
                        onBack = { navScreen = "overview" },
                        onShare = {
                            val inv = currentInvoice ?: return@InvoiceFormScreen
                            val title = (inv.vendor.ifBlank { "Reikningur" }) + " - " + inv.date
                            val text = inv.ocrText ?: ("Seljandi: ${inv.vendor}\nUpphæð: ${inv.amount} kr\nVSK: ${inv.vat}\nNr: ${inv.invoiceNumber ?: ""}")
                            val pdfUri = `is`.iceveflausnir.skanniapp.utils.PdfUtils.saveTextAsPdf(activity, title, text)
                            if (pdfUri != null) {
                                try {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, pdfUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activity.startActivity(Intent.createChooser(share, "Deila PDF"))
                                } catch (_: Exception) {
                                    Toast.makeText(activity, "Gat ekki deilt PDF", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(activity, "Gat ekki vistað PDF", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenImage = {
                            currentInvoice?.imagePath?.let { path ->
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(path), "image/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    activity.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(activity, "Gat ekki opnað mynd", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onDelete = {
                            currentInvoice?.let { inv -> activity.invoiceStore.deleteById(inv.id) }
                            navScreen = "overview"
                        },
                        onViewOverview = { navScreen = "overview" },
                        onViewNotes = { navScreen = "overview" },
                        onOpenScanner = { showScanner = true },
                        onExportCsv = {
                            val file = CsvExporter.exportMonthlyInvoiceReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) CsvExporter.shareViaCsv(activity, file)
                        },
                        onSendEmail = {
                            val file = CsvExporter.exportMonthlyInvoiceReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) CsvExporter.sendViaEmail(activity, file)
                        },
                        onExportJson = {
                            val file = JsonExporter.exportMonthlyReport(activity, notes, selectedMonth.year, selectedMonth.monthValue)
                            if (file != null) JsonExporter.share(activity, file)
                        }
                    )
                }
                navScreen == "auth" -> {
                    AuthScreen(
                        authService = authService,
                        onAuthSuccess = {
                            Toast.makeText(activity, "Innskráning tókst", Toast.LENGTH_SHORT).show()
                            navScreen = "home"
                        }
                    )
                }
                navScreen == "notifications" -> {
                    NotificationScreen(
                        onNavigateBack = { navScreen = "home" },
                        onNavigateToInvoice = { _ ->
                            // Navigate to specific invoice if needed
                            navScreen = "overview"
                        }
                    )
                }
            }
            
            // Duplicate Warning Dialog
            if (showDuplicateDialog && duplicateCandidates.isNotEmpty() && pendingInvoice != null) {
                DuplicateWarningDialog(
                    candidates = duplicateCandidates,
                    onKeepBoth = {
                        // User chose to save despite duplicates
                        val invoice = pendingInvoice!!
                        scope.launch {
                            val result = activity.invoiceRepository.saveInvoice(invoice)
                            if (result.isSuccess) {
                                android.util.Log.d("Main", "✅ Invoice saved (kept both): ${invoice.id}")
                                // Also save to old InvoiceStore for backward compatibility
                                val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
                                val dateString = dateFormat.format(invoice.date)
                                val legacyInvoice = InvoiceRecord(
                                    id = System.currentTimeMillis(),
                                    date = dateString,
                                    monthKey = ensureMonthKey(dateString),
                                    vendor = invoice.vendorName,
                                    amount = invoice.amount,
                                    vat = invoice.vat,
                                    vat24 = 0.0,
                                    vat11 = 0.0,
                                    imagePath = invoice.imageUri,
                                    invoiceNumber = invoice.invoiceNumber,
                                    itemsSummary = invoice.itemsSummary,
                                    ocrText = null
                                )
                                activity.invoiceStore.add(legacyInvoice)
                                notes = activity.invoiceStore.loadAll()
                            } else {
                                android.util.Log.e("Main", "❌ Failed to save invoice: ${result.exceptionOrNull()?.message}")
                            }
                        }
                        // Reset state
                        showDuplicateDialog = false
                        pendingInvoice = null
                        pendingImageUri = null
                        duplicateCandidates = emptyList()
                    },
                    onCancel = {
                        // User chose not to save
                        android.util.Log.d("Main", "❌ User cancelled save due to duplicates")
                        // Reset state
                        showDuplicateDialog = false
                        pendingInvoice = null
                        pendingImageUri = null
                        duplicateCandidates = emptyList()
                    },
                    onDismiss = {
                        // Dialog dismissed (same as cancel)
                        showDuplicateDialog = false
                        pendingInvoice = null
                        pendingImageUri = null
                        duplicateCandidates = emptyList()
                    }
                )
            }
        }
    }
}


