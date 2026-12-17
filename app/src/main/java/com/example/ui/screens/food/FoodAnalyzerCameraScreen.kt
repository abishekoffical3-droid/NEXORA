package com.example.ui.screens.food

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.ai.BarcodeLookupResult
import com.example.ai.DetectedFoodItem
import com.example.ai.FoodLearningStore
import com.example.ai.FoodNutritionAnalysis
import com.example.ai.FoodNutritionCalculator
import com.example.ai.FoodSafetyAndDietEngine
import com.example.ai.FoodVisionNutritionEngine
import com.example.ai.NutritionGoalProfile
import com.example.ai.OpenFoodFactsService
import com.example.ai.RickyAiService
import com.example.data.model.LoggedMealItem
import com.example.data.repository.NexoraPreferences
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraNeonPurpleGlow
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt

private enum class FoodScanMode(val label: String) {
    PLATE_FUSION("Plate Fusion"),
    BARCODE("Barcode <1s"),
    MENU_SCAN("Menu Scan"),
    RECIPE_ANALYZER("Recipe AI")
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun FoodAnalyzerCameraScreen(
    rickyAiService: RickyAiService,
    loggedMeals: List<LoggedMealItem> = emptyList(),
    stepsCaloriesBurned: Int = 0,
    preferences: NexoraPreferences = NexoraPreferences(),
    onSaveNutritionTargets: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onLogMealToCloud: (FoodNutritionAnalysis, String) -> Unit = { _, _ -> },
    onDeleteLoggedMeal: (String) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val visionEngine = remember { FoodVisionNutritionEngine() }
    val learningStore = remember(context) { FoodLearningStore(context) }

    val barcodeScanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            captureExecutor.shutdown()
            runCatching { barcodeScanner.close() }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            Toast.makeText(context, "Camera permission needed to scan food meals", Toast.LENGTH_SHORT).show()
        }
    }

    // CameraX & Pro Modes state
    var scanMode by remember { mutableStateOf(FoodScanMode.PLATE_FUSION) }
    var selectedGoalProfile by remember { mutableStateOf(NutritionGoalProfile.BALANCED) }
    var passiveFusedBarcode by remember { mutableStateOf<String?>(null) }
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }

    // Analysis & Editing state
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isManualMealMode by remember { mutableStateOf(false) }
    var isBarcodeResultMode by remember { mutableStateOf(false) }
    var activeBarcode by remember { mutableStateOf<String?>(null) }
    var lastAnalysisSource by remember { mutableStateOf("AI_SCAN") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var analysisResult by remember { mutableStateOf<FoodNutritionAnalysis?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeScanToken by remember { mutableIntStateOf(0) }
    val barcodeLock = remember { AtomicBoolean(false) }

    var editingItem by remember { mutableStateOf<DetectedFoodItem?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var showMealHistoryDialog by remember { mutableStateOf(false) }
    var showTargetsDialog by remember { mutableStateOf(false) }
    var showManualBarcodeDialog by remember { mutableStateOf(false) }
    var showRecipeDialog by remember { mutableStateOf(false) }
    var duplicateCandidate by remember { mutableStateOf<Pair<FoodNutritionAnalysis, LoggedMealItem>?>(null) }

    val todayStr = remember { LocalDate.now().toString() }
    val todayConsumedKcal = remember(loggedMeals, todayStr) {
        loggedMeals.filter { it.date == todayStr }.sumOf { it.calories }
    }

    fun resetScan() {
        activeScanToken++
        barcodeLock.set(false)
        passiveFusedBarcode = null
        capturedBitmap = null
        isManualMealMode = false
        isBarcodeResultMode = false
        activeBarcode = null
        isAnalyzing = false
        analysisResult = null
        errorMessage = null
        editingItem = null
        showAddItemDialog = false
    }

    fun startFoodAnalysis(bitmap: Bitmap) {
        val token = ++activeScanToken
        val modeAtCapture = scanMode
        val fusedCode = passiveFusedBarcode
        capturedBitmap = bitmap
        isManualMealMode = false
        isBarcodeResultMode = false
        lastAnalysisSource = if (modeAtCapture == FoodScanMode.MENU_SCAN) "MENU_AI" else "AI_FUSION"
        isAnalyzing = true
        analysisResult = null
        errorMessage = null

        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    if (modeAtCapture == FoodScanMode.MENU_SCAN) {
                        visionEngine.analyzeRestaurantMenu(bitmap, selectedGoalProfile)
                    } else {
                        visionEngine.analyzeFoodImage(
                            rawBitmap = bitmap,
                            fusedBarcode = fusedCode,
                            goalProfile = selectedGoalProfile,
                            learningStore = learningStore
                        )
                    }
                }
                if (token == activeScanToken) {
                    analysisResult = result
                }
            } catch (e: Exception) {
                if (token == activeScanToken) {
                    errorMessage = e.localizedMessage
                        ?: "Could not verify food nutrition from image. Check lighting or connection and retry."
                }
            } finally {
                if (token == activeScanToken) {
                    isAnalyzing = false
                }
            }
        }
    }

    fun startRecipeAnalysis(recipeText: String) {
        val token = ++activeScanToken
        capturedBitmap = null
        isManualMealMode = true
        isBarcodeResultMode = false
        lastAnalysisSource = "RECIPE_AI"
        isAnalyzing = true
        analysisResult = null
        errorMessage = null

        scope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    visionEngine.analyzeRecipeText(recipeText, selectedGoalProfile)
                }
                if (token == activeScanToken) {
                    analysisResult = res
                }
            } catch (e: Exception) {
                if (token == activeScanToken) {
                    errorMessage = e.localizedMessage ?: "Recipe analysis failed."
                }
            } finally {
                if (token == activeScanToken) {
                    isAnalyzing = false
                }
            }
        }
    }

    fun startBarcodeLookup(barcodeValue: String) {
        val token = ++activeScanToken
        capturedBitmap = null
        isManualMealMode = false
        isBarcodeResultMode = true
        activeBarcode = barcodeValue
        lastAnalysisSource = "BARCODE"
        isAnalyzing = true
        analysisResult = null
        errorMessage = null

        scope.launch {
            when (val res = OpenFoodFactsService.lookupBarcode(barcodeValue, selectedGoalProfile)) {
                is BarcodeLookupResult.Success -> {
                    if (token == activeScanToken) {
                        analysisResult = learningStore.applyLearnedCorrections(res.analysis, selectedGoalProfile)
                    }
                }
                is BarcodeLookupResult.NotFound -> {
                    if (token == activeScanToken) {
                        errorMessage = res.reason
                    }
                }
                is BarcodeLookupResult.Error -> {
                    if (token == activeScanToken) {
                        errorMessage = res.message
                    }
                }
            }
            if (token == activeScanToken) {
                isAnalyzing = false
            }
        }
    }

    fun commitMealToCloud(food: FoodNutritionAnalysis) {
        onLogMealToCloud(food, lastAnalysisSource)
        Toast.makeText(
            context,
            "Logged '${food.foodName}' (${food.calories} kcal, Grade ${food.foodGrade}) to NEXORA!",
            Toast.LENGTH_SHORT
        ).show()
    }

    // Photo picker fallback (Zero-permission Android Photo Picker)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) { loadBitmapFromUri(context, uri) }
                if (bitmap != null) {
                    startFoodAnalysis(bitmap)
                } else {
                    Toast.makeText(context, "Unable to read selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BackHandler(enabled = capturedBitmap != null || isManualMealMode || isBarcodeResultMode) {
        resetScan()
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Bind CameraX with passive barcode detection even in Plate Fusion mode!
    LaunchedEffect(lensFacing, scanMode, hasCameraPermission, capturedBitmap, isManualMealMode, isBarcodeResultMode) {
        val view = previewView
        if (!hasCameraPermission || view == null || capturedBitmap != null || isManualMealMode || isBarcodeResultMode) {
            return@LaunchedEffect
        }

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(view.surfaceProvider)
            }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            imageCapture = capture

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            try {
                cameraProvider.unbindAll()
                val enableBarcodeAnalyzer = scanMode == FoodScanMode.BARCODE || scanMode == FoodScanMode.PLATE_FUSION
                val cam = if (enableBarcodeAnalyzer) {
                    val analysisUseCase = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysisUseCase.setAnalyzer(captureExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage == null || (scanMode == FoodScanMode.BARCODE && barcodeLock.get())) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        barcodeScanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                if (!raw.isNullOrBlank()) {
                                    if (scanMode == FoodScanMode.BARCODE) {
                                        if (barcodeLock.compareAndSet(false, true)) {
                                            scope.launch(Dispatchers.Main) {
                                                startBarcodeLookup(raw)
                                            }
                                        }
                                    } else {
                                        // Passive Multi-Scan Fusion: store detected barcode silently
                                        passiveFusedBarcode = raw
                                    }
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    }
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        capture,
                        analysisUseCase
                    )
                } else {
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        capture
                    )
                }

                boundCamera = cam
                if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                    isTorchOn = false
                } else {
                    cam.cameraControl.enableTorch(isTorchOn)
                }
            } catch (e: Exception) {
                Log.e("CameraX", "Camera bind failed", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (capturedBitmap == null && !isManualMealMode && !isBarcodeResultMode) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).also { view ->
                            previewView = view
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Camera Permission Required",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Grant camera access to use Multi-Scan Fusion, Menu Scanner, Barcode <1s, or open Recipe Analyzer.",
                        color = Color(0xFFA1A1B5),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                    ) {
                        Text("Grant Permission", color = Color.White)
                    }
                }
            }

            // Top Camera HUD + Multi-Mode Switcher + Budget Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    } else {
                        Box(modifier = Modifier.size(48.dp))
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0x88181824))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (scanMode) {
                                    FoodScanMode.BARCODE -> Icons.Default.QrCodeScanner
                                    FoodScanMode.MENU_SCAN -> Icons.Default.RestaurantMenu
                                    FoodScanMode.RECIPE_ANALYZER -> Icons.Default.MenuBook
                                    else -> Icons.Default.Restaurant
                                },
                                contentDescription = null,
                                tint = NexoraPurpleHighlight,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.foodVisionTitle,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { showMealHistoryDialog = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x88181824))
                                .testTag("hud_meal_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = strings.mealHistoryTitle,
                                tint = Color.White
                            )
                        }

                        if (hasCameraPermission && lensFacing == CameraSelector.LENS_FACING_BACK) {
                            IconButton(
                                onClick = {
                                    val nextTorch = !isTorchOn
                                    isTorchOn = nextTorch
                                    boundCamera?.cameraControl?.enableTorch(nextTorch)
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isTorchOn) NexoraPurplePrimary else Color(0x66000000))
                                    .testTag("torch_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    contentDescription = if (isTorchOn) "Turn Flashlight Off" else "Turn Flashlight On",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = "Switch Camera",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Pro Mode Tabs (Plate Fusion | Barcode <1s | Menu Scan | Recipe AI) + Calorie Budget Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x99121220))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FoodScanMode.entries.forEach { mode ->
                            val active = scanMode == mode
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) NexoraPurplePrimary else Color.Transparent)
                                    .clickable {
                                        if (mode == FoodScanMode.RECIPE_ANALYZER) {
                                            showRecipeDialog = true
                                        } else {
                                            barcodeLock.set(false)
                                            scanMode = mode
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("scan_mode_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x99121220))
                            .border(1.dp, NexoraSuccessGreen.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable { showTargetsDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("hud_calorie_budget_pill"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$todayConsumedKcal / ${preferences.dailyCalorieTarget}",
                            color = NexoraSuccessGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Camera Viewfinder Guidance Overlay
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(
                            width = if (scanMode == FoodScanMode.BARCODE) 290.dp else 280.dp,
                            height = if (scanMode == FoodScanMode.BARCODE) 150.dp else 280.dp
                        )
                        .border(
                            2.dp,
                            when {
                                scanMode == FoodScanMode.BARCODE || passiveFusedBarcode != null -> NexoraSuccessGreen.copy(alpha = 0.85f)
                                scanMode == FoodScanMode.MENU_SCAN -> Color(0xFF38BDF8).copy(alpha = 0.8f)
                                else -> NexoraPurpleHighlight.copy(alpha = 0.65f)
                            },
                            RoundedCornerShape(24.dp)
                        )
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when {
                        scanMode == FoodScanMode.BARCODE -> "Fast Barcode Scan + Nepal Offline DB"
                        scanMode == FoodScanMode.MENU_SCAN -> "Frame restaurant menu clearly to extract healthy options"
                        passiveFusedBarcode != null -> "Multi-Scan Fusion Locked: Barcode $passiveFusedBarcode + Photo"
                        else -> "Multi-Scan Fusion: Frame plate or packaged label"
                    },
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x88000000))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                if (scanMode == FoodScanMode.BARCODE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showManualBarcodeDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("manual_barcode_entry_button")
                    ) {
                        Text("Type Barcode Manually", color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            // Bottom Shutter & Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp, start = 28.dp, end = 28.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x88181824))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .testTag("pick_food_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Choose meal photo from gallery",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (scanMode == FoodScanMode.BARCODE) {
                                    listOf(NexoraSuccessGreen, NexoraPurplePrimary)
                                } else {
                                    listOf(NexoraPurplePrimary, NexoraNeonPurpleGlow)
                                }
                            )
                        )
                        .border(4.dp, Color.White, CircleShape)
                        .clickable(enabled = hasCameraPermission || scanMode == FoodScanMode.BARCODE) {
                            if (scanMode == FoodScanMode.BARCODE) {
                                showManualBarcodeDialog = true
                            } else {
                                val capture = imageCapture
                                if (capture != null) {
                                    capture.takePicture(
                                        captureExecutor,
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val bmp = imageProxyToBitmap(image)
                                                image.close()
                                                scope.launch(Dispatchers.Main) {
                                                    startFoodAnalysis(bmp)
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                Log.e("CameraX", "Capture failed", exception)
                                                scope.launch(Dispatchers.Main) {
                                                    Toast.makeText(
                                                        context,
                                                        "Capture failed. Try again or pick from gallery.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    )
                                } else {
                                    Toast.makeText(context, "Camera initializing...", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        .testTag("capture_food_photo_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (scanMode == FoodScanMode.BARCODE) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Type or scan barcode",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        isManualMealMode = true
                        isBarcodeResultMode = false
                        lastAnalysisSource = "MANUAL"
                        capturedBitmap = null
                        errorMessage = null
                        analysisResult = null
                        showAddItemDialog = true
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x88181824))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .testTag("manual_food_entry_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Build meal manually from USDA & Nepal DB",
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { resetScan() },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Camera",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Food AI Pro",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = { resetScan() },
                            colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Scan", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                item {
                    DailyCalorieBudgetCard(
                        loggedMeals = loggedMeals,
                        preferences = preferences,
                        stepsCaloriesBurned = stepsCaloriesBurned,
                        onOpenTargetsDialog = { showTargetsDialog = true },
                        onOpenMealHistory = { showMealHistoryDialog = true }
                    )
                }

                if ((isBarcodeResultMode || lastAnalysisSource == "RECIPE_AI") && isAnalyzing && capturedBitmap == null) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = NexoraSuccessGreen,
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 3.dp
                                )
                                Column {
                                    Text(
                                        text = if (lastAnalysisSource == "RECIPE_AI") {
                                            "Analyzing Recipe Ingredients..."
                                        } else {
                                            "Looking up Barcode ${activeBarcode.orEmpty()}..."
                                        },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (lastAnalysisSource == "RECIPE_AI") {
                                            "Breaking down portions, allergens, NOVA group & sugar types"
                                        } else {
                                            "Checking NEXORA Nepal Offline DB & OpenFoodFacts v2"
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                capturedBitmap?.let { bmp ->
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Scanned Food Image",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            if (isAnalyzing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xAA0A0A14)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = NexoraPurpleHighlight,
                                            modifier = Modifier.size(46.dp),
                                            strokeWidth = 3.5.dp
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Multi-Scan AI: Portion geometry, English/Nepali OCR, allergens, additives & NOVA...",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                errorMessage?.let { err ->
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = NexoraErrorRed.copy(alpha = 0.55f)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Analysis error",
                                        tint = NexoraErrorRed,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Food Analysis Incomplete",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    capturedBitmap?.let { bmp ->
                                        Button(
                                            onClick = { startFoodAnalysis(bmp) },
                                            colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { showAddItemDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add USDA / Nepal Item", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (isManualMealMode && analysisResult == null && !isAnalyzing && errorMessage == null) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Manual USDA & Nepal Meal Builder",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Add weighed Nepali dishes & USDA ingredients or use Recipe AI for ingredient lists.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showAddItemDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Item", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { showRecipeDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Recipe AI", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                analysisResult?.let { food ->
                    item {
                        FoodNutritionDashboardCards(
                            food = food,
                            loggedMeals = loggedMeals,
                            preferences = preferences,
                            selectedGoalProfile = selectedGoalProfile,
                            onSelectGoalProfile = { goal ->
                                selectedGoalProfile = goal
                                analysisResult = FoodSafetyAndDietEngine.enrichAnalysis(
                                    analysis = food,
                                    goalProfile = goal,
                                    preserveBaseScore = false
                                )
                            },
                            onEditItem = { item -> editingItem = item },
                            onDeleteItem = { itemId ->
                                val updated = food.items.filterNot { it.id == itemId }
                                analysisResult = FoodNutritionCalculator.recalculateMealAnalysis(food, updated, selectedGoalProfile)
                            },
                            onOpenAddItem = { showAddItemDialog = true },
                            onLogMeal = {
                                val dup = learningStore.findPotentialDuplicateMeal(food, loggedMeals)
                                if (dup != null) {
                                    duplicateCandidate = food to dup
                                } else {
                                    commitMealToCloud(food)
                                }
                            }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    // Edit Portion + Continuous Learning Hook
    editingItem?.let { targetItem ->
        EditFoodItemDialog(
            item = targetItem,
            onDismiss = { editingItem = null },
            onSave = { updatedItem ->
                learningStore.recordUserCorrection(targetItem.name, updatedItem)
                val current = analysisResult
                if (current != null) {
                    val updatedList = current.items.map {
                        if (it.id == updatedItem.id) updatedItem else it
                    }
                    analysisResult = FoodNutritionCalculator.recalculateMealAnalysis(current, updatedList, selectedGoalProfile)
                        .copy(autoCorrectionApplied = true)
                }
                Toast.makeText(context, "Saved & learned accuracy for '${updatedItem.name}'", Toast.LENGTH_SHORT).show()
                editingItem = null
            }
        )
    }

    if (showAddItemDialog) {
        AddFoodIngredientDialog(
            onDismiss = { showAddItemDialog = false },
            onAddItem = { newItem ->
                val current = analysisResult
                if (current == null || current.items.isEmpty()) {
                    lastAnalysisSource = "MANUAL"
                }
                analysisResult = if (current != null && current.items.isNotEmpty()) {
                    FoodNutritionCalculator.recalculateMealAnalysis(current, current.items + newItem, selectedGoalProfile)
                } else {
                    FoodNutritionCalculator.buildMealFromItems(
                        mealName = newItem.name,
                        rawItems = listOf(newItem),
                        healthScore = 82,
                        summary = "Built from verified ingredient composition and validated via Atwater 4-4-9 energy rules.",
                        rickyTip = "Add another ingredient or tap edit on any row to fine-tune gram weights.",
                        scanSourceMode = "USDA / Nepal DB",
                        goalProfile = selectedGoalProfile
                    )
                }
                errorMessage = null
                showAddItemDialog = false
            }
        )
    }

    if (showRecipeDialog) {
        RecipeAnalyzerDialog(
            onAnalyze = { text ->
                showRecipeDialog = false
                startRecipeAnalysis(text)
            },
            onDismiss = { showRecipeDialog = false }
        )
    }

    duplicateCandidate?.let { (food, existing) ->
        AlertDialog(
            onDismissRequest = { duplicateCandidate = null },
            title = { Text("Smart Duplicate Check", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "You already logged '${existing.foodName}' (${existing.calories} kcal) earlier today. Do you want to log this additional serving anyway?",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        duplicateCandidate = null
                        commitMealToCloud(food)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                ) {
                    Text("Log Extra Serving", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicateCandidate = null }) {
                    Text("Skip Duplicate")
                }
            }
        )
    }

    if (showMealHistoryDialog) {
        MealHistoryDialog(
            meals = loggedMeals,
            onDeleteMeal = { mealId -> onDeleteLoggedMeal(mealId) },
            onDismiss = { showMealHistoryDialog = false }
        )
    }

    if (showTargetsDialog) {
        NutritionTargetsDialog(
            preferences = preferences,
            onSave = { cal, prot, carbs, fat ->
                onSaveNutritionTargets(cal, prot, carbs, fat)
                Toast.makeText(context, "Daily targets updated: $cal kcal", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showTargetsDialog = false }
        )
    }

    if (showManualBarcodeDialog) {
        ManualBarcodeLookupDialog(
            onLookup = { code ->
                showManualBarcodeDialog = false
                startBarcodeLookup(code)
            },
            onDismiss = { showManualBarcodeDialog = false }
        )
    }
}

@Composable
private fun RecipeAnalyzerDialog(
    onAnalyze: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var recipeInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Recipe Analyzer", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste ingredients in English or Nepali (e.g. '1 cup basmati rice, 1 bowl yellow dal, 2 eggs, 1 tsp ghee'):",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = recipeInput,
                    onValueChange = { recipeInput = it },
                    label = { Text("Recipe / Ingredients List") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (recipeInput.isNotBlank()) onAnalyze(recipeInput.trim()) },
                enabled = recipeInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
            ) {
                Text("Analyze Recipe", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    val rotation = image.imageInfo.rotationDegrees
    val rotated = if (rotation != 0) {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    } else {
        decoded
    }
    return downscaleForVisionIfNeeded(rotated, 1600)
}

private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val w = info.size.width.coerceAtLeast(1)
                val h = info.size.height.coerceAtLeast(1)
                val maxDim = max(w, h)
                if (maxDim > 1600) {
                    val scale = 1600f / maxDim.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
            downscaleForVisionIfNeeded(decoded, 1600)
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            if (maxDim > 1600) {
                while (maxDim / sampleSize > 1600) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null
            downscaleForVisionIfNeeded(decoded, 1600)
        }
    } catch (e: Exception) {
        Log.e("FoodScanner", "Failed to load gallery image", e)
        null
    }
}

private fun downscaleForVisionIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val currentMax = max(w, h)
    if (currentMax <= maxDim) return bitmap
    val scale = maxDim.toFloat() / currentMax.toFloat()
    return Bitmap.createScaledBitmap(
        bitmap,
        (w * scale).roundToInt().coerceAtLeast(1),
        (h * scale).roundToInt().coerceAtLeast(1),
        true
    )
}
