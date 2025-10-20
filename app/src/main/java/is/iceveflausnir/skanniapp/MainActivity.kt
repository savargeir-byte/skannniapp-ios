package is.iceveflausnir.skanniapp

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import is.iceveflausnir.skanniapp.firebase.FirebaseAuthService
import is.iceveflausnir.skanniapp.ui.auth.AuthScreen
import is.iceveflausnir.skanniapp.ui.theme.SkanniAppTheme
import is.iceveflausnir.skanniapp.ui.scanner.InvoiceScannerScreen
import is.iceveflausnir.skanniapp.ui.settings.SettingsScreen
import is.iceveflausnir.skanniapp.ui.ads.BannerAdIfNotPremium
import is.iceveflausnir.skanniapp.utils.CsvExporter
import is.iceveflausnir.skanniapp.utils.IcelandicInvoiceParser
import is.iceveflausnir.skanniapp.utils.JsonExporter
import is.iceveflausnir.skanniapp.data.InvoiceStore
import is.iceveflausnir.skanniapp.model.InvoiceRecord
import is.iceveflausnir.skanniapp.ocr.AdvancedOcrProcessor
import is.iceveflausnir.skanniapp.storage.CloudImageStorage
import android.graphics.BitmapFactory
import android.net.Uri
import is.iceveflausnir.skanniapp.feedback.UserFeedbackManager
import is.iceveflausnir.skanniapp.firebase.FirebaseDataService
import is.iceveflausnir.skanniapp.data.firebase.FirebaseLearningService
import is.iceveflausnir.skanniapp.data.firebase.UserFeedbackManager as FirebaseUserFeedbackManager
import is.iceveflausnir.skanniapp.data.firebase.CorrectionType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.*
import is.iceveflausnir.skanniapp.ui.TermsOfUseScreen
import is.iceveflausnir.skanniapp.ui.hasAcceptedTerms

class MainActivity : ComponentActivity() {
    private var auth: FirebaseAuth? = null
    private lateinit var authService: FirebaseAuthService
    private lateinit var invoiceStore: InvoiceStore
    private lateinit var firebaseDataService: FirebaseDataService
    private lateinit var advancedOcrProcessor: AdvancedOcrProcessor
    private lateinit var userFeedbackManager: UserFeedbackManager
    
    // Firebase Learning System
    private lateinit var firebaseLearningService: FirebaseLearningService
    private lateinit var firebaseUserFeedbackManager: FirebaseUserFeedbackManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize Firebase App Check
        val firebaseAppCheck = FirebaseAppCheck.getInstance()
        firebaseAppCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        
        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()
        authService = FirebaseAuthService(this)
        
        // Initialize InvoiceStore for persistent data
        invoiceStore = InvoiceStore(this)
        
    // Initialize enhanced services
        firebaseDataService = FirebaseDataService()
        advancedOcrProcessor = AdvancedOcrProcessor(this)
        userFeedbackManager = UserFeedbackManager(this)
        
        // Initialize Firebase Learning System
        firebaseUserFeedbackManager = FirebaseUserFeedbackManager()
        firebaseLearningService = FirebaseLearningService(this, firebaseUserFeedbackManager)
        
        // Connect learning service to OCR parser
        IcelandicInvoiceParser.initializeLearningService(firebaseLearningService)
        
        // Start learning system sync
        lifecycleScope.launch {
            firebaseLearningService.syncLearningPatterns()
        }
        
    // One-time data migration: fix invoices with 0.0 amounts/VAT or bad dates using OCR text
    runMissingAmountsMigration()
        
        setContent {
            // Apply theme based on settings (system/light/dark)
            val context = this
            var themeMode by remember { mutableStateOf(io.github.saeargeir.skanniapp.utils.SettingsManager.getThemeMode(context)) }
            // Recompose when theme changes via settings by observing a key in composition
            androidx.compose.runtime.SideEffect {
                // no-op, but keeps themeMode in scope for recompositions when mutated
            }

            val isDark = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            SkanniAppTheme(darkTheme = isDark) {
                SkanniApp(onThemeChanged = { newMode -> themeMode = newMode })
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun SkanniApp(onThemeChanged: (String) -> Unit = {}) {
        var showAuth by remember { mutableStateOf(false) }
        var navScreen by remember { mutableStateOf("home") }
        var showScanner by remember { mutableStateOf(false) }
        var showAbout by remember { mutableStateOf(false) }  // Nýtt fyrir Um forritið
        var showHelp by remember { mutableStateOf(false) }  // Nýtt fyrir Hjálp
        var autoStartScan by remember { mutableStateOf(false) }  // Nýtt fyrir sjálfvirkt skann
        var processingActive by remember { mutableStateOf(false) } // Bakvinnsla í gangi
        var ocrText by remember { mutableStateOf<String?>(null) }
        var currentInvoice by remember { mutableStateOf<io.github.saeargeir.skanniapp.model.InvoiceRecord?>(null) }
        var selectedMonth by remember { mutableStateOf(java.time.YearMonth.now()) }
        var notes by remember { mutableStateOf(invoiceStore.loadAll()) }
        val currentUser = auth?.currentUser
        val context = LocalContext.current
        var showTerms by remember { mutableStateOf(!hasAcceptedTerms(context)) }

        // Function to save notes and update state
        fun updateNotes(newNotes: List<io.github.saeargeir.skanniapp.model.InvoiceRecord>) {
            invoiceStore.saveAll(newNotes)
            notes = newNotes
        }

        // Function to add single note
        fun addNote(note: io.github.saeargeir.skanniapp.model.InvoiceRecord) {
            android.util.Log.d("MainActivity", "addNote called for: ${note.vendor} - ${note.amount} kr")
            invoiceStore.add(note)
            val reloadedNotes = invoiceStore.loadAll()
            android.util.Log.d("MainActivity", "Reloaded ${reloadedNotes.size} notes from storage")
            notes = reloadedNotes.toList() // Force new list instance for Compose recomposition
            android.util.Log.d("MainActivity", "UI state updated with ${notes.size} notes")
        }

        // Function to delete note
        fun deleteNote(noteId: Long) {
            invoiceStore.deleteById(noteId)
            notes = invoiceStore.loadAll()
        }

        // Check if user is signed in
        LaunchedEffect(currentUser) {
            if (currentUser == null) {
                showAuth = true
            } else {
                showAuth = false
            }
        }

        // Wrap allt content í Column með banner ad neðst
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Main app content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (showTerms) {
                    TermsOfUseScreen(onAccept = { showTerms = false })
                } else if (showAuth) {
                    AuthScreen(
                        authService = authService,
                        onAuthSuccess = { showAuth = false }
                    )
                } else if (showAbout) {
                    io.github.saeargeir.skanniapp.ui.AboutScreen(
                        onBack = { showAbout = false }
                    )
                } else if (showHelp) {
                    io.github.saeargeir.skanniapp.ui.HelpScreen(
                        onBack = { showHelp = false }
                    )
                } else if (showScanner) {
            InvoiceScannerScreen(
                onClose = { showScanner = false },
                onResult = { scannedText, imageUri ->
                    // Fara STRAX á forsíðu eftir að mynd er tekin
                    showScanner = false
                    navScreen = "home"
                    
                    // Vista reikninginn í bakgrunni - ÞÖGULT, engin toast fyrr en búið er
                    lifecycleScope.launch {
                        try {
                            processingActive = true
                            android.util.Log.d("MainActivity", "=== STARTING INVOICE PROCESSING ===")
                            android.util.Log.d("MainActivity", "Image URI: $imageUri")
                            android.util.Log.d("MainActivity", "OCR Text length: ${scannedText.length}")
                            
                            val invoiceId = System.currentTimeMillis()
                            var localImagePath = imageUri?.toString() ?: ""
                            var cloudImageUrl: String? = null
                            
                            // Vista mynd í Firebase Cloud Storage ef við erum með authenticated user
                            if (auth?.currentUser != null && imageUri != null) {
                                try {
                                    android.util.Log.d("MainActivity", "User authenticated, uploading image...")
                                    // Lesa mynd úr Uri
                                    val inputStream = contentResolver.openInputStream(imageUri)
                                    val bitmap = BitmapFactory.decodeStream(inputStream)
                                    inputStream?.close()
                                    
                                    if (bitmap != null) {
                                        android.util.Log.d("MainActivity", "Bitmap decoded: ${bitmap.width}x${bitmap.height}")
                                        // Vista bæði locally og í cloud
                                        val (localPath, cloudUrl) = CloudImageStorage.saveInvoiceImageBoth(
                                            this@MainActivity,
                                            bitmap,
                                            invoiceId
                                        )
                                        
                                        localImagePath = localPath ?: localImagePath
                                        cloudImageUrl = cloudUrl
                                        
                                        android.util.Log.d("MainActivity", "Image saved - Local: $localPath, Cloud: $cloudUrl")
                                        
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Mynd vistuð í skýið ☁️",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        android.util.Log.e("MainActivity", "Failed to decode bitmap")
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.e("MainActivity", "Error saving image", e)
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Villa við að vista mynd: ${e.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } else {
                                android.util.Log.d("MainActivity", "User not authenticated or no image URI")
                            }
                            
                            // If scanner returned no text, run AI OCR here in background
                            var resolvedText = scannedText
                            if (resolvedText.isBlank() && imageUri != null) {
                                try {
                                    android.util.Log.d("MainActivity", "AI OCR (background) starting from MainActivity...")
                                    val input = contentResolver.openInputStream(imageUri)
                                    val bmp = BitmapFactory.decodeStream(input)
                                    input?.close()
                                    if (bmp != null) {
                                        val ai = io.github.saeargeir.skanniapp.ocr.AiOcrProcessor(this@MainActivity)
                                        val ocr = ai.processInvoiceImage(bmp)
                                        resolvedText = ocr.rawText
                                        android.util.Log.d("MainActivity", "AI OCR (background) complete. Text length=${resolvedText.length}")
                                        bmp.recycle()
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.e("MainActivity", "AI OCR (background) failed", e)
                                }
                            }

                            android.util.Log.d("MainActivity", "Parsing invoice text...")
                            val parsedInvoice = IcelandicInvoiceParser.parseInvoiceText(resolvedText)
                            android.util.Log.d("MainActivity", "Parsed: vendor=${parsedInvoice.vendor}, amount=${parsedInvoice.amount}")
                            
                            // If parsed amount is 0 or empty vendor, the raw text might be already parsed by AI
                            // Try to extract from formatted text (AI OCR returns formatted text)
                            val isUnknownVendor = parsedInvoice.vendor.isBlank() ||
                                    parsedInvoice.vendor.equals("Óþekktur", ignoreCase = true) ||
                                    parsedInvoice.vendor.equals("Óþekkt seljandi", ignoreCase = true) ||
                                    parsedInvoice.vendor.contains("óþekkt", ignoreCase = true)
                            val finalVendor = if (isUnknownVendor) {
                                // Try to extract VENDOR: line from AI-formatted text
                                val vendorMatch = Regex("^VENDOR:\\s*(.+)$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
                                    .find(resolvedText)
                                vendorMatch?.groupValues?.get(1)?.trim()?.ifBlank { "Óþekkt seljandi" } ?: "Óþekkt seljandi"
                            } else parsedInvoice.vendor
                            
                            // Prefer AI-extracted AMOUNT when present; else fall back to parser
                            val amountFromAi = Regex("^AMOUNT:\\s*([0-9][0-9., ]*)$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
                                .find(resolvedText)
                                ?.groupValues?.get(1)
                                ?.trim()
                                // Normalize thousand separators (support 7.919 or 7,919)
                                ?.replace(" ", "")
                                ?.replace(",", "")
                                ?.replace(".", "")
                                ?.toDoubleOrNull()
                            val finalAmount = amountFromAi ?: parsedInvoice.amount
                            
                            // Prefer AI-extracted VAT when present; else fall back to parser
                            val vatFromAi = Regex("^VAT:\\s*([0-9][0-9., ]*)$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
                                .find(resolvedText)
                                ?.groupValues?.get(1)
                                ?.trim()
                                ?.replace(" ", "")
                                ?.replace(",", "")
                                ?.replace(".", "")
                                ?.toDoubleOrNull()
                            val finalVat = vatFromAi ?: parsedInvoice.vat
                            
                            val dateCandidate = if (parsedInvoice.date == null || parsedInvoice.date == "none") {
                                val dateMatch = Regex("^DATE:\\s*([0-9./\\-]+)$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).find(resolvedText)
                                dateMatch?.groupValues?.get(1)?.trim()
                            } else {
                                parsedInvoice.date
                            }
                            val finalDate = normalizeDate(dateCandidate)
                            
                            val finalInvoiceNumber = if (parsedInvoice.invoiceNumber?.isBlank() != false || parsedInvoice.invoiceNumber == "none") {
                                val receiptMatch = Regex("^RECEIPT_NUMBER:\\s*(.+)$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).find(resolvedText)
                                receiptMatch?.groupValues?.get(1)?.trim() ?: parsedInvoice.invoiceNumber.orEmpty()
                            } else {
                                parsedInvoice.invoiceNumber
                            }
                            
                            android.util.Log.d("MainActivity", "Final values: vendor=$finalVendor, amount=$finalAmount, vat=$finalVat")
                            
                            val invoice = InvoiceRecord(
                                id = invoiceId,
                                date = finalDate,
                                monthKey = ensureMonthKey(finalDate),
                                vendor = finalVendor,
                                amount = finalAmount,
                                vat = finalVat,
                                imagePath = cloudImageUrl ?: localImagePath,  // Cloud URL fyrst, síðan local
                                invoiceNumber = finalInvoiceNumber,
                                ocrText = resolvedText
                            )
                            
                            android.util.Log.d("MainActivity", "Invoice created: ID=$invoiceId")
                            
                            // Apply learned corrections
                            val correctedInvoice = userFeedbackManager.applyLearnedCorrections(invoice)
                            android.util.Log.d("MainActivity", "Corrections applied")
                            
                            // Save to local storage
                            android.util.Log.d("MainActivity", "Saving to local storage...")
                            addNote(correctedInvoice)
                            android.util.Log.d("MainActivity", "SAVED TO LOCAL STORAGE ✓")
                            
                            // Sync to cloud if user is authenticated
                            if (auth?.currentUser != null) {
                                android.util.Log.d("MainActivity", "Syncing to cloud...")
                                firebaseDataService.saveInvoice(correctedInvoice)
                                android.util.Log.d("MainActivity", "SYNCED TO CLOUD ✓")
                            }
                            
                            android.util.Log.d("MainActivity", "=== INVOICE PROCESSING COMPLETE ===")
                            
                            // Haptic feedback: stutt titringur þegar græni hringurinn birtist
                            try {
                                if (io.github.saeargeir.skanniapp.utils.SettingsManager.isVibrationEnabled(this@MainActivity)) {
                                    val vibrator = getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                        vibrator.vibrate(android.os.VibrationEffect.createOneShot(60, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                                    } else {
                                        @Suppress("DEPRECATION")
                                        vibrator.vibrate(60)
                                    }
                                } else {
                                    android.util.Log.d("MainActivity", "Vibration disabled by settings")
                                }
                            } catch (v: Exception) {
                                android.util.Log.w("MainActivity", "VIBRATE failed: ${v.message}")
                            }
                            
                            // NÚ triggera græna hringinn - EFTIR að öll vinnsla er lokið
                            autoStartScan = true
                            processingActive = false
                            
                        } catch (e: Exception) {
                            android.util.Log.e("MainActivity", "ERROR IN INVOICE PROCESSING", e)
                            Toast.makeText(
                                this@MainActivity,
                                "Villa: ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                            autoStartScan = false  // Engin grænn hringur ef villa kemur upp
                            processingActive = false
                        }
                    }
                }
            )
        } else when (navScreen) {
            "home" -> io.github.saeargeir.skanniapp.ui.SkanniHomeScreen(
                onOverview = { navScreen = "overview" },
                onScan = { 
                    showScanner = true
                    autoStartScan = false  // Reset eftir að skann byrjar
                },
                onSendExcel = {
                    val csvFile = CsvExporter.exportMonthlyInvoiceReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                    if (csvFile != null) CsvExporter.sendViaEmail(this@MainActivity, csvFile)
                },
                onMenu = { navScreen = "settings" },
                onAbout = { showAbout = true },  // Opna Um forritið skjá
                onHelp = { showHelp = true },  // Opna Hjálp skjá
                onLogout = { 
                    // Clear all data and go back to login/home
                    updateNotes(emptyList())
                    navScreen = "home"
                    // You can add authentication logout logic here
                    auth?.signOut()
                },
                autoStartScan = autoStartScan,  // Pass sjálfvirka skann stöðu
                processingActive = processingActive,
                onExportCsv = {
                    // Sync with cloud before export
                    lifecycleScope.launch {
                        if (auth?.currentUser != null) {
                            firebaseDataService.syncData(notes).onSuccess { syncResult ->
                                notes = invoiceStore.loadAll() + syncResult.downloaded
                                updateNotes(notes)
                            }
                        }
                        
                        val csvFile = CsvExporter.exportMonthlyInvoiceReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                        if (csvFile != null) CsvExporter.shareViaCsv(this@MainActivity, csvFile)
                    }
                },
                onExportJson = {
                    lifecycleScope.launch {
                        if (auth?.currentUser != null) {
                            firebaseDataService.syncData(notes).onSuccess { syncResult ->
                                notes = invoiceStore.loadAll() + syncResult.downloaded
                                updateNotes(notes)
                            }
                        }
                        
                        val jsonFile = JsonExporter.exportMonthlyReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                        if (jsonFile != null) JsonExporter.share(this@MainActivity, jsonFile)
                    }
                }
            )
            "overview" -> io.github.saeargeir.skanniapp.ui.OverviewScreen(
                notes = notes,
                selectedMonth = selectedMonth,
                onMonthChange = { selectedMonth = it },
                onBack = {
                    autoStartScan = false // Slökkva á sjálfvirkri skönnun þegar farið er til baka
                    navScreen = "home"
                },
                onExportCsv = {
                    val csvFile = CsvExporter.exportMonthlyInvoiceReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                    if (csvFile != null) CsvExporter.shareViaCsv(this@MainActivity, csvFile)
                },
                onExportJson = {
                    val jsonFile = JsonExporter.exportMonthlyReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                    if (jsonFile != null) JsonExporter.share(this@MainActivity, jsonFile)
                },
                onOpenImage = { invoice ->
                    val path = invoice.imagePath
                    if (!path.isNullOrBlank()) {
                        try {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                setDataAndType(android.net.Uri.parse(path), "image/*")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(this@MainActivity, "Gat ekki opnað mynd: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(this@MainActivity, "Engin mynd tengd við þessa færslu", Toast.LENGTH_SHORT).show()
                    }
                },
                onDelete = { invoice ->
                    deleteNote(invoice.id)
                    // Refresh list and keep on overview
                    notes = invoiceStore.loadAll()
                },
                onEdit = { invoice ->
                    currentInvoice = invoice
                    navScreen = "form"
                }
            )
            "settings" -> io.github.saeargeir.skanniapp.ui.settings.SettingsScreen(
                onNavigateBack = { navScreen = "home" },
                onCloudSync = {
                    lifecycleScope.launch {
                        if (auth?.currentUser != null) {
                            firebaseDataService.syncData(notes).onSuccess { syncResult ->
                                notes = invoiceStore.loadAll() + syncResult.downloaded
                                updateNotes(notes)
                                Toast.makeText(
                                    this@MainActivity,
                                    "Samstillt: ${syncResult.uploaded} upp, ${syncResult.downloaded.size} niður",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { error ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "Villa við samstillingu: ${error.message}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            Toast.makeText(this@MainActivity, "Ekki tengt við cloud", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onBackup = {
                    lifecycleScope.launch {
                        if (auth?.currentUser != null) {
                            firebaseDataService.createBackup().onSuccess {
                                Toast.makeText(this@MainActivity, "Öryggisafrit búið til", Toast.LENGTH_SHORT).show()
                            }.onFailure { error ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "Villa við öryggisafrit: ${error.message}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } else {
                            Toast.makeText(this@MainActivity, "Ekki tengt við cloud", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                syncStatus = if (auth?.currentUser != null) "Tengt við cloud (${auth?.currentUser?.email})" else "Ekki tengt við cloud",
                onExportSettings = {
                    Toast.makeText(this@MainActivity, "Útflutningur stillinga ekki ennþá útfærður", Toast.LENGTH_SHORT).show()
                },
                onImportSettings = {
                    Toast.makeText(this@MainActivity, "Innflutningur stillinga ekki ennþá útfærður", Toast.LENGTH_SHORT).show()
                },
                onClearCache = {
                    cacheDir.listFiles()?.forEach { file ->
                        if (file.name.startsWith("temp_") || file.name.endsWith(".tmp")) {
                            file.delete()
                        }
                    }
                    Toast.makeText(this@MainActivity, "Skyndiminni hreinsað", Toast.LENGTH_SHORT).show()
                },
                onAbout = {
                    Toast.makeText(this@MainActivity, "SkanniApp v1.0.31 - Advanced OCR með AI lærdómi", Toast.LENGTH_LONG).show()
                },
                onThemeChanged = { mode ->
                    io.github.saeargeir.skanniapp.utils.SettingsManager.setThemeMode(this@MainActivity, mode)
                    // Optionally trigger UI update if needed
                },
                onLanguageChanged = { lang ->
                    io.github.saeargeir.skanniapp.utils.SettingsManager.setLanguage(this@MainActivity, lang)
                    recreate()
                }
            )
            "form" -> io.github.saeargeir.skanniapp.ui.InvoiceFormScreen(
                invoice = currentInvoice,
                onSave = { updatedInvoice: InvoiceRecord ->
                    // Save the updated invoice
                    currentInvoice?.let { old ->
                        // Report corrections to learning system
                        reportUserCorrections(old, updatedInvoice)
                        
                        invoiceStore.update(updatedInvoice.copy(id = old.id))
                        notes = invoiceStore.loadAll()
                    }
                    navScreen = "overview"
                },
                onBack = { navScreen = "overview" },
                onShare = {
                    val inv = currentInvoice
                    if (inv != null) {
                        val title = (inv.vendor.ifBlank { "Reikningur" }) + " - " + inv.date
                        val text = inv.ocrText ?: ("Seljandi: ${inv.vendor}\nUpphæð: ${inv.amount} kr\nVSK: ${inv.vat}\nNr: ${inv.invoiceNumber ?: ""}")
                        val pdfUri = io.github.saeargeir.skanniapp.utils.PdfUtils.saveTextAsPdf(this@MainActivity, title, text)
                        if (pdfUri != null) {
                            try {
                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(android.content.Intent.EXTRA_STREAM, pdfUri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(android.content.Intent.createChooser(share, "Deila PDF"))
                            } catch (e: Exception) {
                                Toast.makeText(this@MainActivity, "Gat ekki deilt PDF: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(this@MainActivity, "Gat ekki vistað PDF", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onOpenImage = {
                    val path = currentInvoice?.imagePath
                    if (!path.isNullOrBlank()) {
                        try {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                setDataAndType(android.net.Uri.parse(path), "image/*")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(this@MainActivity, "Gat ekki opnað mynd: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(this@MainActivity, "Engin mynd tengd við þessa færslu", Toast.LENGTH_SHORT).show()
                    }
                },
                onDelete = {
                    currentInvoice?.let { invoice ->
                        deleteNote(invoice.id)
                    }
                    navScreen = "overview"
                },
                onViewOverview = { navScreen = "overview" },
                onViewNotes = { navScreen = "overview" },
                onOpenScanner = { showScanner = true },
                onSignOut = {
                    auth?.signOut()
                    showAuth = true
                },
                onExportCsv = {
                    val csvFile = CsvExporter.exportMonthlyInvoiceReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                    if (csvFile != null) CsvExporter.shareViaCsv(this@MainActivity, csvFile)
                },
                onSendEmail = {
                    val csvFile = CsvExporter.exportMonthlyInvoiceReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                    if (csvFile != null) CsvExporter.sendViaEmail(this@MainActivity, csvFile)
                },
                onExportJson = {
                    val jsonFile = JsonExporter.exportMonthlyReport(this@MainActivity, notes, selectedMonth.year, selectedMonth.monthValue)
                    if (jsonFile != null) JsonExporter.share(this@MainActivity, jsonFile)
                }
            )
            // removed duplicate settings route
        }

        if (ocrText != null) {
            AlertDialog(
                onDismissRequest = { ocrText = null },
                confirmButton = {
                    TextButton(onClick = { ocrText = null }) { Text("OK") }
                },
                title = { Text("Texti fannst") },
                text = { Text(ocrText ?: "") }
            )
        }
    }

    // Normalize various date formats (DD/MM/YYYY, DD.MM.YYYY, YYYY-MM-DD) to ISO yyyy-MM-dd
    private fun normalizeDate(dateStr: String?): String {
        if (dateStr.isNullOrBlank()) return LocalDate.now().toString()
        val trimmed = dateStr.trim()
        val candidates = listOf(
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd.MM.yyyy"),
            DateTimeFormatter.ISO_LOCAL_DATE
        )
        candidates.forEach { fmt ->
            try {
                val parsed = LocalDate.parse(trimmed.replace(' ', '0'), fmt)
                return parsed.toString()
            } catch (_: Exception) { }
        }
        // Fallback: try to interpret as yyyy-MM-dd if looks like it
        return try {
            LocalDate.parse(trimmed).toString()
        } catch (_: Exception) {
            LocalDate.now().toString()
        }
    }

    private fun ensureMonthKey(dateIso: String): String = try {
        dateIso.substring(0, 7)
    } catch (_: Exception) {
        val now = LocalDate.now().toString()
        now.substring(0, 7)
    }

    // One-time fixer: enrich older saved invoices that have amount/vat = 0.0 or missing monthKey using their OCR text
    private fun runMissingAmountsMigration() {
        try {
            val store = InvoiceStore(this)
            val all = store.loadAll()
            var changed = false
            val updated = all.map { inv ->
                var invoice = inv
                var didChange = false

                // Fix amount from OCR text if 0.0
                if (invoice.amount == 0.0 && !invoice.ocrText.isNullOrBlank()) {
                    val m = Regex("AMOUNT:\\s*([0-9,./\\s]+)", RegexOption.IGNORE_CASE).find(invoice.ocrText!!)
                    val aiAmount = m?.groupValues?.get(1)
                        ?.trim()
                        ?.replace(" ", "")
                        ?.replace(",", "")
                        ?.replace(".", "")
                        ?.toDoubleOrNull()
                    if (aiAmount != null && aiAmount > 0) {
                        invoice = invoice.copy(amount = aiAmount)
                        didChange = true
                    }
                }

                // Fix VAT from OCR text if 0.0
                if (invoice.vat == 0.0 && !invoice.ocrText.isNullOrBlank()) {
                    val m = Regex("VAT:\\s*([0-9,./\\s]+)", RegexOption.IGNORE_CASE).find(invoice.ocrText!!)
                    val aiVat = m?.groupValues?.get(1)
                        ?.trim()
                        ?.replace(" ", "")
                        ?.replace(",", "")
                        ?.replace(".", "")
                        ?.toDoubleOrNull()
                    if (aiVat != null && aiVat >= 0) {
                        invoice = invoice.copy(vat = aiVat)
                        didChange = true
                    }
                }

                // Normalize date and monthKey
                val normalizedDate = normalizeDate(invoice.date)
                val normalizedMonthKey = ensureMonthKey(normalizedDate)
                if (invoice.date != normalizedDate || invoice.monthKey != normalizedMonthKey) {
                    invoice = invoice.copy(date = normalizedDate, monthKey = normalizedMonthKey)
                    didChange = true
                }

                if (didChange) changed = true
                invoice
            }
            if (changed) {
                store.saveAll(updated)
                android.util.Log.d("MainActivity", "Migration: Updated ${updated.size} invoices where needed")
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Migration failed", e)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun MainAppScreen(
        onSignOut: () -> Unit,
        onOpenScanner: () -> Unit
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("SkanniApp") },
                    actions = {
                        IconButton(onClick = onSignOut) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign Out")
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onOpenScanner,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Scan Invoice") }
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Welcome to SkanniApp",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        "Tap the + button to scan your first invoice",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            }
            
            // Banner ad neðst (aðeins ef ekki premium)
            BannerAdIfNotPremium(
                isPremium = false, // TODO: Implement premium check
                modifier = Modifier.fillMaxWidth()
            )
        }
        }
    }
    
    /**
     * Report user corrections to Firebase learning system
     */
    private fun reportUserCorrections(originalInvoice: InvoiceRecord, updatedInvoice: InvoiceRecord) {
        lifecycleScope.launch {
            try {
                // Report vendor correction
                if (originalInvoice.vendor != updatedInvoice.vendor && 
                    originalInvoice.vendor.isNotBlank() && updatedInvoice.vendor.isNotBlank()) {
                    IcelandicInvoiceParser.reportUserCorrection(
                        originalInvoice.vendor,
                        updatedInvoice.vendor,
                        CorrectionType.CHARACTER_SUBSTITUTION
                    )
                }
                
                // Report amount correction  
                if (originalInvoice.amount != updatedInvoice.amount && updatedInvoice.amount > 0) {
                    IcelandicInvoiceParser.reportUserCorrection(
                        "${originalInvoice.amount}",
                        "${updatedInvoice.amount}",
                        CorrectionType.AMOUNT_CORRECTION
                    )
                }
                
                // Report any other correction
                if (originalInvoice.invoiceNumber != updatedInvoice.invoiceNumber ||
                    originalInvoice.date != updatedInvoice.date ||
                    originalInvoice.vat != updatedInvoice.vat) {
                    firebaseLearningService.reportOCRCorrection(
                        "general_field",
                        "user_corrected",
                        CorrectionType.GENERAL_CORRECTION
                    )
                }
                
            } catch (e: Exception) {
                // Silent fail - learning is not critical for app function
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        if (::firebaseLearningService.isInitialized) {
            firebaseLearningService.cleanup()
        }
    }
}
