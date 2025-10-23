package `is`.iceveflausnir.skanniapp.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.media.Image
import android.util.Log
import android.util.Size
import androidx.camera.core.*
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import `is`.iceveflausnir.skanniapp.utils.IcelandicInvoiceParser
import `is`.iceveflausnir.skanniapp.utils.DocumentDetector
import `is`.iceveflausnir.skanniapp.ocr.AiOcrProcessor
import android.graphics.BitmapFactory
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.GlobalScope
import java.util.concurrent.Executors
import java.io.ByteArrayOutputStream
import android.hardware.camera2.CaptureRequest
import org.opencv.android.OpenCVLoader
import org.opencv.core.Point
import androidx.compose.ui.geometry.Offset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceScannerScreen(
    onClose: () -> Unit,
    onResult: (String, android.net.Uri?) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember { mutableStateOf(false) }
    
    // Camera and OCR state
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val aiOcrProcessor = remember { AiOcrProcessor(context) }
    val documentDetector = remember { DocumentDetector() }
    
    // Initialize OpenCV
    LaunchedEffect(Unit) {
        if (!OpenCVLoader.initDebug()) {
            Log.e("InvoiceScanner", "OpenCV initialization failed")
        } else {
            Log.d("InvoiceScanner", "OpenCV initialized successfully")
        }
    }
    
    // UI state
    var torchEnabled by remember { mutableStateOf(false) }
    var autoFlashEnabled by remember { mutableStateOf(false) }
    var processingImage by remember { mutableStateOf(false) }
    var captureInProgress by remember { mutableStateOf(false) }
    var analyzing by remember { mutableStateOf(true) }
    var liveStatus by remember { mutableStateOf("Leita að skjali...") }
    var lastPreviewText by remember { mutableStateOf("") }
    var detectedVendor by remember { mutableStateOf("") }
    var detectedAmount by remember { mutableStateOf("") }
    var documentDetected by remember { mutableStateOf(false) }
    var documentStableCount by remember { mutableStateOf(0) }
    var averageBrightness by remember { mutableStateOf(0f) }
    
    // Document detection state
    var documentCorners by remember { mutableStateOf<DocumentDetector.DocumentCorners?>(null) }
    var detectionConfidence by remember { mutableStateOf(0f) }
    
    // Text region detection state
    var textRegions by remember { mutableStateOf<List<Rect>>(emptyList()) }
    
    // Prevent overlapping OCR tasks
    var ocrInFlight by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    // Crop overlay state
    var showCropOverlay by remember { mutableStateOf(true) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var cropBox by remember { mutableStateOf<CropBox?>(null) }
    
    // Camera controls
    var cameraControl: CameraControl? by remember { mutableStateOf(null) }
    var cameraInfo: CameraInfo? by remember { mutableStateOf(null) }
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var lastCapturedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    
    // Constants
    val STABLE_THRESHOLD = 3
    
    // Initialize crop box when preview size is available
    LaunchedEffect(previewSize) {
        if (previewSize.width > 0 && previewSize.height > 0 && cropBox == null) {
            cropBox = CropBox(
                left = 0.2f,
                top = 0.2f, 
                right = 0.8f,
                bottom = 0.8f
            )
        }
    }
    
    // Helper functions
    fun setTorch(enabled: Boolean) {
        torchEnabled = enabled
        cameraControl?.enableTorch(enabled)
    }
    
    fun detectDocument(text: String): Boolean {
        val patterns = listOf(
            Regex("\\b\\d{1,3}[.,]\\d{3}\\s*kr\\b", RegexOption.IGNORE_CASE),
            Regex("\\btotal[:\\s]+\\d+", RegexOption.IGNORE_CASE),
            Regex("\\bupphæð[:\\s]+\\d+", RegexOption.IGNORE_CASE),
            Regex("\\bsamtals[:\\s]+\\d+", RegexOption.IGNORE_CASE)
        )
        
        Log.d("InvoiceScanner", "Document detection - text length: ${text.length}")
        val patternMatches = patterns.mapIndexed { index, pattern ->
            val matches = pattern.containsMatchIn(text)
            val foundText = if (matches) pattern.find(text)?.value else "none"
            Log.d("InvoiceScanner", "Pattern $index matches: $matches (found: '$foundText')")
            matches
        }
        
        val hasPattern = patternMatches.any { it }
        val isLongEnough = text.length > 50
        val isDocument = hasPattern && isLongEnough
        
        Log.d("InvoiceScanner", "Document detection result: hasPattern=$hasPattern, isLongEnough=$isLongEnough, isDocument=$isDocument")
        
        return isDocument
    }
    
    fun autoCapture() {
        if (!processingImage && !captureInProgress && imageCapture != null) {
            captureInProgress = true
            analyzing = false
            processingImage = true
            liveStatus = "Tek mynd..."
            
            Log.d("InvoiceScanner", "Starting real image capture...")
            
            // Create temporary file for the captured image
            val outputFileOptions = ImageCapture.OutputFileOptions.Builder(
                java.io.File(context.cacheDir, "captured_invoice_${System.currentTimeMillis()}.jpg")
            ).build()
            
            imageCapture!!.takePicture(
                outputFileOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onError(exception: ImageCaptureException) {
                        Log.e("InvoiceScanner", "Image capture failed", exception)
                        
                        // Always turn off flash after capture attempt (success or error)
                        if (torchEnabled) {
                            Log.d("InvoiceScanner", "Turning off flash after failed capture")
                            setTorch(false)
                        }
                        autoFlashEnabled = false
                        
                        processingImage = false
                        captureInProgress = false
                        analyzing = true
                        liveStatus = "Villa við myndatöku"
                    }
                    
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        Log.d("InvoiceScanner", "Image captured successfully: ${output.savedUri}")
                        liveStatus = "Greini mynd..."
                        
                        // Always turn off flash after successful capture
                        if (torchEnabled) {
                            Log.d("InvoiceScanner", "Turning off flash after successful capture")
                            setTorch(false)
                        }
                        autoFlashEnabled = false
                        
                        // Process the captured image with OCR
                        scope.launch {
                            try {
                                val imageUri = output.savedUri ?: android.net.Uri.fromFile(java.io.File(context.cacheDir, "captured_invoice_${System.currentTimeMillis()}.jpg"))
                                
                                // Load image as bitmap
                                val originalBitmap = BitmapFactory.decodeStream(
                                    context.contentResolver.openInputStream(imageUri)
                                )
                                
                                // Apply preprocessing
                                var processedBitmap = originalBitmap
                                
                                // 1. Apply perspective correction if document edges were detected
                                documentCorners?.let { corners ->
                                    if (corners.confidence > 0.6f) {
                                        Log.d("InvoiceScanner", "Applying perspective correction with confidence: ${corners.confidence}")
                                        val corrected = documentDetector.applyPerspectiveCorrection(processedBitmap, corners)
                                        if (corrected != null) {
                                            processedBitmap = corrected
                                            liveStatus = "Leiðrétti sjónarhorn..."
                                        }
                                    }
                                }
                                
                                // 2. Normalize contrast and brightness
                                Log.d("InvoiceScanner", "Normalizing image contrast and brightness")
                                processedBitmap = documentDetector.normalizeImage(processedBitmap)
                                liveStatus = "Betrumbæti mynd..."
                                
                                // Save processed bitmap to new file
                                val processedFile = java.io.File(context.cacheDir, "processed_invoice_${System.currentTimeMillis()}.jpg")
                                val outputStream = processedFile.outputStream()
                                processedBitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
                                outputStream.close()
                                
                                val processedUri = android.net.Uri.fromFile(processedFile)
                                val inputImage = InputImage.fromFilePath(context, processedUri)
                                
                                recognizer.process(inputImage)
                                    .addOnSuccessListener { visionText ->
                                        val ocrText = visionText.text
                                        Log.d("InvoiceScanner", "OCR completed on processed image. Text length: ${ocrText.length}")
                                        Log.d("InvoiceScanner", "Processed image OCR text: ${ocrText.take(300)}")
                                        
                                        // Store the processed image URI
                                        lastCapturedUri = processedUri
                                        
                                        // Return the result with both text and processed image URI
                                        processingImage = false
                                        captureInProgress = false
                                        onResult(ocrText, processedUri)
                                    }
                                    .addOnFailureListener { e ->
                                        Log.e("InvoiceScanner", "OCR failed on captured image", e)
                                        processingImage = false
                                        captureInProgress = false
                                        analyzing = true
                                        liveStatus = "Villa við OCR"
                                    }
                                    
                            } catch (e: Exception) {
                                Log.e("InvoiceScanner", "Error processing captured image", e)
                                processingImage = false
                                captureInProgress = false
                                analyzing = true
                                liveStatus = "Villa við vinnslu"
                            }
                        }
                    }
                }
            )
        }
    }

    // Convert ImageProxy (YUV_420_888) to NV21 byte array
    fun yuv420ToNv21(image: ImageProxy): ByteArray {
        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer

        val ySize = yBuffer.remaining()
        val nv21 = ByteArray(ySize + image.width * image.height / 2)

        // Copy Y
        yBuffer.get(nv21, 0, ySize)

        val u = uBuffer.duplicate()
        val v = vBuffer.duplicate()
        u.rewind(); v.rewind()

        val chromaRowStride = image.planes[1].rowStride
        val chromaPixelStride = image.planes[1].pixelStride
        var outputOffset = ySize

        // Interleave V and U to NV21 (VU order)
        val halfHeight = image.height / 2
        val halfWidth = image.width / 2
        for (row in 0 until halfHeight) {
            var uvBufferPos = row * chromaRowStride
            for (col in 0 until halfWidth) {
                val vByte = v.get(uvBufferPos)
                val uByte = u.get(uvBufferPos)
                nv21[outputOffset++] = vByte
                nv21[outputOffset++] = uByte
                uvBufferPos += chromaPixelStride
            }
        }
        return nv21
    }

    fun rotateBitmapIfNeeded(src: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return src
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }
    
    LaunchedEffect(Unit) {
        hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    
    if (!hasPermission) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Camera, contentDescription = null, modifier = Modifier.size(64.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Þarf leyfi fyrir myndavél", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Veita leyfi")
            }
        }
        return
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Receipt,
                            contentDescription = "SkanniApp Logo",
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Text("Skanna reikning")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) { 
                        Icon(Icons.Default.Close, contentDescription = null) 
                    }
                }
            )
        },
        bottomBar = {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "ICE Veflausnir",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        previewSize = size
                    },
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }
                    
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        
                        // Configure Preview with Camera2 interop for continuous AF
                        val previewBuilder = Preview.Builder()
                        Camera2Interop.Extender(previewBuilder).apply {
                            setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                            setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                        }
                        val preview = previewBuilder.build().apply {
                            setSurfaceProvider(previewView.surfaceProvider)
                        }
                        
                        // Configure analysis with higher target resolution and continuous AF
                        val analysisBuilder = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setTargetResolution(Size(1280, 720))
                        Camera2Interop.Extender(analysisBuilder).apply {
                            setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                            setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                        }
                        val analysis = analysisBuilder.build()
                        
                        // Configure ImageCapture with interop as well for future still shots
                        val imageCaptureBuilder = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        Camera2Interop.Extender(imageCaptureBuilder).apply {
                            setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                            setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                        }
                        imageCapture = imageCaptureBuilder.build()
                        
                        var lastAnalyzeTs = 0L
                        analysis.setAnalyzer(executor) { imageProxy: ImageProxy ->
                            try {
                                val mediaImage = imageProxy.image
                                if (mediaImage != null && analyzing && cropBox != null) {
                                    // Calculate brightness from Y plane (luminance)
                                    val yBuffer = imageProxy.planes[0].buffer
                                    val ySize = yBuffer.remaining()
                                    val yBytes = ByteArray(ySize)
                                    yBuffer.get(yBytes)
                                    
                                    // Sample every 100th pixel for performance
                                    var brightnessSum = 0L
                                    var sampleCount = 0
                                    for (i in yBytes.indices step 100) {
                                        brightnessSum += yBytes[i].toInt() and 0xFF
                                        sampleCount++
                                    }
                                    averageBrightness = if (sampleCount > 0) brightnessSum.toFloat() / sampleCount else 0f
                                    
                                    // Auto-enable flash if too dark (brightness < 60/255)
                                    // But don't disable if user manually enabled it
                                    if (averageBrightness < 60 && !torchEnabled) {
                                        Log.d("InvoiceScanner", "Low light detected (${averageBrightness.toInt()}), enabling flash")
                                        autoFlashEnabled = true
                                        setTorch(true)
                                    }
                                    
                                    // Document edge detection (every 1000ms to save CPU)
                                    val now = System.currentTimeMillis()
                                    if (now % 1000 < 500) {
                                        try {
                                            // Convert ImageProxy to Bitmap for document detection
                                            val bitmap = imageProxy.toBitmap()
                                            val corners = documentDetector.detectDocument(bitmap)
                                            documentCorners = corners
                                            detectionConfidence = corners?.confidence ?: 0f
                                            
                                            if (corners != null && corners.confidence > 0.6f) {
                                                Log.d("InvoiceScanner", "Document edges detected with confidence: ${corners.confidence}")
                                            }
                                        } catch (e: Exception) {
                                            Log.e("InvoiceScanner", "Document detection error: ${e.message}")
                                        }
                                    }
                                    if (!ocrInFlight && (now - lastAnalyzeTs > 500)) {
                                        lastAnalyzeTs = now
                                        ocrInFlight = true

                                        Log.d("InvoiceScanner", "Starting OCR analysis - analyzing: $analyzing, cropBox: $cropBox")

                                        // Create InputImage directly from MediaImage to avoid NV21 conversion issues
                                        val width = imageProxy.width
                                        val height = imageProxy.height
                                        val rotation = imageProxy.imageInfo.rotationDegrees
                                        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
                                        Log.d("InvoiceScanner", "Created InputImage from MediaImage: ${width}x${height}, rotation: ${rotation}")

                                        Log.d("InvoiceScanner", "Recognizer object: $recognizer")
                                        Log.d("InvoiceScanner", "Processing image with ML Kit...")

                                        recognizer.process(inputImage)
                                            .addOnSuccessListener { visionText ->
                                                Log.d("InvoiceScanner", "OCR Success callback triggered!")
                                                val t = visionText.text
                                                lastPreviewText = t
                                                
                                                // Extract text regions for visual overlay
                                                val regions = mutableListOf<Rect>()
                                                for (block in visionText.textBlocks) {
                                                    block.boundingBox?.let { regions.add(it) }
                                                }
                                                textRegions = regions
                                                Log.d("InvoiceScanner", "Detected ${regions.size} text regions")

                                                // Detailed logging for debugging
                                                Log.d("InvoiceScanner", "=== OCR Analysis ===")
                                                Log.d("InvoiceScanner", "Crop box: ${cropBox!!.left}, ${cropBox!!.top}, ${cropBox!!.right}, ${cropBox!!.bottom}")
                                                Log.d("InvoiceScanner", "Raw text length: ${t.length}")
                                                Log.d("InvoiceScanner", "Raw text preview: ${t.take(200)}")
                                                if (t.length > 200) Log.d("InvoiceScanner", "Raw text (full): $t")

                                                if (t.isBlank()) {
                                                    Log.w("InvoiceScanner", "No text detected in image")
                                                    liveStatus = "Enginn texti fannst"
                                                    detectedVendor = ""
                                                    detectedAmount = ""
                                                    documentDetected = false
                                                    documentStableCount = 0
                                                } else {
                                                    Log.d("InvoiceScanner", "Processing text with IcelandicInvoiceParser...")
                                                    val parsed = IcelandicInvoiceParser.parseInvoiceText(t)
                                                    Log.d("InvoiceScanner", "Parsed vendor: '${parsed.vendor}'")
                                                    Log.d("InvoiceScanner", "Parsed amount: ${parsed.amount}")
                                                    Log.d("InvoiceScanner", "Parsed date: '${parsed.date ?: "none"}'")
                                                    Log.d("InvoiceScanner", "Parsed items count: ${parsed.items.size}")
                                                    Log.d("InvoiceScanner", "Parsed items: ${parsed.items.joinToString("; ")}")
                                                    Log.d("InvoiceScanner", "Parser confidence: ${parsed.confidence}")

                                                    detectedVendor = parsed.vendor
                                                    detectedAmount = if (parsed.amount > 0) "${parsed.amount.toInt()} kr" else ""

                                                    val isDocument = detectDocument(t)
                                                    Log.d("InvoiceScanner", "Document detected: $isDocument")
                                                    Log.d("InvoiceScanner", "Document stable count: $documentStableCount")

                                                    if (isDocument) {
                                                        documentStableCount++
                                                        Log.d("InvoiceScanner", "Document stable count increased to: $documentStableCount")
                                                        if (documentStableCount >= STABLE_THRESHOLD) {
                                                            if (!documentDetected) {
                                                                Log.i("InvoiceScanner", "Document confirmed stable! Triggering auto-capture...")
                                                                documentDetected = true
                                                                autoCapture()
                                                            }
                                                        }
                                                    } else {
                                                        if (documentStableCount > 0) {
                                                            Log.d("InvoiceScanner", "Document detection lost, resetting count")
                                                        }
                                                        documentStableCount = 0
                                                        documentDetected = false
                                                    }

                                                    liveStatus = when {
                                                        documentDetected -> "📄 Skjal greint! Tek mynd..."
                                                        documentStableCount > 0 -> "📄 Greini skjal... (${documentStableCount}/${STABLE_THRESHOLD})"
                                                        detectionConfidence > 0.6f -> "🔍 Fann skjalamörk (${(detectionConfidence * 100).toInt()}%)"
                                                        textRegions.size > 5 -> "📝 Les ${textRegions.size} textasvæði..."
                                                        detectedVendor.isNotEmpty() -> "🏪 ${detectedVendor}"
                                                        detectedAmount.isNotEmpty() -> "💰 ${detectedAmount}"
                                                        averageBrightness < 60 -> "💡 Kveiki á ljósi..."
                                                        else -> "📝 Les texta..."
                                                    }

                                                    Log.d("InvoiceScanner", "Status updated to: $liveStatus")
                                                }
                                                Log.d("InvoiceScanner", "=== End OCR Analysis ===")
                                            }
                                            .addOnFailureListener { e ->
                                                Log.e("InvoiceScanner", "OCR Failure callback triggered!")
                                                Log.e("InvoiceScanner", "Text recognition failed", e)
                                                liveStatus = "OCR villa: ${e.message}"
                                            }
                                            .addOnCompleteListener { task ->
                                                Log.d("InvoiceScanner", "OCR Complete callback triggered! Success: ${task.isSuccessful}")
                                                if (!task.isSuccessful) {
                                                    Log.e("InvoiceScanner", "OCR task failed", task.exception)
                                                }
                                                ocrInFlight = false
                                                // Close the image after processing completes
                                                try { imageProxy.close() } catch (_: Exception) {}
                                            }
                                    }
                                }
                            } finally {
                                // Do not close here; closed in onComplete to ensure ML Kit can access the image
                            }
                        }
                        
                        try {
                            cameraProvider.unbindAll()
                            val camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis,
                                imageCapture
                            )
                            cameraControl = camera.cameraControl
                            cameraInfo = camera.cameraInfo
                            setTorch(false)
                            Log.d("InvoiceScanner", "Camera bound with target analysis resolution 1280x720 and continuous AF enabled")
                        } catch (e: Exception) {
                            Log.e("Camera", "Camera binding failed", e)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    
                    previewView
                }
            )
            
            // Document edge detection overlay
            if (documentCorners != null && detectionConfidence > 0.6f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val corners = documentCorners!!
                    val scaleX = size.width / previewSize.width.toFloat()
                    val scaleY = size.height / previewSize.height.toFloat()
                    
                    // Draw document boundary
                    val path = androidx.compose.ui.graphics.Path()
                    path.moveTo(
                        (corners.topLeft.x * scaleX).toFloat(),
                        (corners.topLeft.y * scaleY).toFloat()
                    )
                    path.lineTo(
                        (corners.topRight.x * scaleX).toFloat(),
                        (corners.topRight.y * scaleY).toFloat()
                    )
                    path.lineTo(
                        (corners.bottomRight.x * scaleX).toFloat(),
                        (corners.bottomRight.y * scaleY).toFloat()
                    )
                    path.lineTo(
                        (corners.bottomLeft.x * scaleX).toFloat(),
                        (corners.bottomLeft.y * scaleY).toFloat()
                    )
                    path.close()
                    
                    // Green outline for detected document
                    drawPath(
                        path = path,
                        color = Color.Green,
                        style = Stroke(width = 4.dp.toPx())
                    )
                    
                    // Semi-transparent green fill
                    drawPath(
                        path = path,
                        color = Color.Green.copy(alpha = 0.2f)
                    )
                }
            }
            
            // Text region detection overlay
            if (textRegions.isNotEmpty() && previewSize.width > 0) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val scaleX = size.width / previewSize.width.toFloat()
                    val scaleY = size.height / previewSize.height.toFloat()
                    
                    textRegions.forEach { rect ->
                        drawRect(
                            color = Color.Cyan.copy(alpha = 0.3f),
                            topLeft = Offset(
                                rect.left.toFloat() * scaleX,
                                rect.top.toFloat() * scaleY
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                rect.width().toFloat() * scaleX,
                                rect.height().toFloat() * scaleY
                            )
                        )
                        drawRect(
                            color = Color.Cyan,
                            topLeft = Offset(
                                rect.left.toFloat() * scaleX,
                                rect.top.toFloat() * scaleY
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                rect.width().toFloat() * scaleX,
                                rect.height().toFloat() * scaleY
                            ),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
            
            // Top-right: Flash/Torch button only  
            FilledIconButton(
                onClick = { setTorch(!torchEnabled) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    Icons.Default.Bolt, 
                    contentDescription = "Kveikja/Slökkva ljósi", 
                    tint = if (torchEnabled) MaterialTheme.colorScheme.primary else Color.Gray
                )
            }
            
            // Simple large scan button at bottom
            Button(
                onClick = {
                    // Manual capture - take picture and analyze it
                    Log.d("InvoiceScanner", "=== SCAN BUTTON CLICKED ===")
                    Log.d("InvoiceScanner", "imageCapture: $imageCapture")
                    Log.d("InvoiceScanner", "processingImage: $processingImage")
                    Log.d("InvoiceScanner", "captureInProgress: $captureInProgress")
                    
                    if (imageCapture != null && !processingImage && !captureInProgress) {
                        Log.d("InvoiceScanner", "✓ Conditions met - Starting image capture...")
                        captureInProgress = true
                        processingImage = true
                        liveStatus = "Tek mynd..."
                        
                        val captureFile = java.io.File(context.cacheDir, "manual_capture_${System.currentTimeMillis()}.jpg")
                        Log.d("InvoiceScanner", "Capture file: ${captureFile.absolutePath}")
                        
                        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(captureFile).build()
                        
                        Log.d("InvoiceScanner", "Calling takePicture...")
                        imageCapture!!.takePicture(
                            outputFileOptions,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onError(exception: ImageCaptureException) {
                                    Log.e("InvoiceScanner", "=== IMAGE CAPTURE ERROR ===", exception)
                                    
                                    // Always turn off flash after capture attempt
                                    if (torchEnabled) {
                                        Log.d("InvoiceScanner", "Turning off flash after failed capture")
                                        setTorch(false)
                                    }
                                    autoFlashEnabled = false
                                    
                                    processingImage = false
                                    captureInProgress = false
                                    liveStatus = "Villa við myndatöku"
                                }
                                
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    Log.d("InvoiceScanner", "=== IMAGE SAVED SUCCESSFULLY ===")
                                    Log.d("InvoiceScanner", "Saved URI: ${output.savedUri}")
                                    liveStatus = "Vista mynd..."
                                    
                                    // Always turn off flash after successful capture
                                    if (torchEnabled) {
                                        Log.d("InvoiceScanner", "Turning off flash after successful capture")
                                        setTorch(false)
                                    }
                                    autoFlashEnabled = false
                                    
                                    // Strax eftir að mynd er vistuð, skila niðurstöðu og fela skannara.
                                    val imageUri = output.savedUri ?: android.net.Uri.fromFile(
                                        java.io.File(context.cacheDir, "manual_capture_${System.currentTimeMillis()}.jpg")
                                    )
                                    Log.d("InvoiceScanner", "Returning early with imageUri: $imageUri")
                                    lastCapturedUri = imageUri
                                    processingImage = false
                                    captureInProgress = false
                                    // Skila auðum texta - MainActivity sér um AI OCR í bakgrunni
                                    onResult("", imageUri)
                                    Log.d("InvoiceScanner", "onResult called (background OCR in MainActivity)")
                                }
                            }
                        )
                    } else {
                        Log.w("InvoiceScanner", "✗ Cannot capture - imageCapture=$imageCapture, processingImage=$processingImage, captureInProgress=$captureInProgress")
                    }
                },
                enabled = !processingImage && !captureInProgress,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .fillMaxWidth(0.85f)
                    .height(64.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    Icons.Default.Camera, 
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "SKANNA NÓTU",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }            // Processing overlay
            if (processingImage) {
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Vinnur úr mynd...",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Data class fyrir crop box
 */
data class CropBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun toRect(): Rect {
        return Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
    }
}

/**
 * Composable fyrir crop overlay
 */
@Composable
fun CropOverlay(
    cropBox: CropBox?,
    modifier: Modifier = Modifier,
    onCropChanged: (CropBox) -> Unit = {}
) {
    // Basic crop overlay implementation
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        cropBox?.let { box ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 4.dp.toPx()
                
                // Draw crop rectangle
                drawRect(
                    color = Color.Green,
                    topLeft = androidx.compose.ui.geometry.Offset(box.left, box.top),
                    size = androidx.compose.ui.geometry.Size(
                        box.right - box.left,
                        box.bottom - box.top
                    ),
                    style = Stroke(width = strokeWidth)
                )
                
                // Draw corner handles
                val handleSize = 20.dp.toPx()
                listOf(
                    androidx.compose.ui.geometry.Offset(box.left, box.top),
                    androidx.compose.ui.geometry.Offset(box.right, box.top),
                    androidx.compose.ui.geometry.Offset(box.left, box.bottom),
                    androidx.compose.ui.geometry.Offset(box.right, box.bottom)
                ).forEach { corner ->
                    drawCircle(
                        color = Color.Green,
                        radius = handleSize / 2,
                        center = corner
                    )
                }
            }
        }
    }
}

/**
 * Extension function to convert ImageProxy to Bitmap
 */
private fun ImageProxy.toBitmap(): Bitmap {
    val buffer = planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}
