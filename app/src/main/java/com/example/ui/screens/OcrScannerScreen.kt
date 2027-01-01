package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.ui.components.ShareHelper
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.OcrStep
import com.example.ui.viewmodel.OcrUiState
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScannerScreen(
    state: OcrUiState,
    onBack: () -> Unit,
    onBitmapCaptured: (Bitmap) -> Unit,
    onGalleryImageSelected: (Context, android.net.Uri) -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onPriceTextChanged: (String) -> Unit,
    onCurrencySelected: (Currency) -> Unit,
    onToggleEditing: (Boolean) -> Unit,
    onOpenManualEntry: () -> Unit,
    onRetake: () -> Unit,
    onConfirmConvert: () -> Unit,
    onConsumeScanEvent: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onGalleryImageSelected(context, uri)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(state.scanSucceededEvent) {
        if (state.scanSucceededEvent) {
            if (state.preferences.vibrateOnScan) {
                triggerScanHaptic(context)
            }
            onConsumeScanEvent()
        }
    }

    BackHandler(enabled = state.step == OcrStep.CONFIRMATION) {
        onRetake()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.step == OcrStep.CONFIRMATION) "Precio detectado" else "Escanear precio",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.step == OcrStep.CONFIRMATION) onRetake() else onBack()
                        },
                        modifier = Modifier.testTag("ocr_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.step) {
                OcrStep.CAMERA -> {
                    CameraCaptureSection(
                        hasCameraPermission = hasCameraPermission,
                        errorMessage = state.errorMessage,
                        onRequestPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onBitmapCaptured = onBitmapCaptured,
                        onPickFromGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onManualEntry = onOpenManualEntry
                    )
                }

                OcrStep.PROCESSING -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = ApricotAccent)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Analizando precio en tu dispositivo...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "OCR 100 % local · No se suben fotos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OcrStep.CONFIRMATION -> {
                    OcrConfirmationSection(
                        state = state,
                        onSelectCandidate = onSelectCandidate,
                        onPriceTextChanged = onPriceTextChanged,
                        onCurrencySelected = onCurrencySelected,
                        onToggleEditing = onToggleEditing,
                        onRetake = onRetake,
                        onConfirmConvert = onConfirmConvert
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraCaptureSection(
    hasCameraPermission: Boolean,
    errorMessage: String?,
    onRequestPermission: () -> Unit,
    onBitmapCaptured: (Bitmap) -> Unit,
    onPickFromGallery: () -> Unit,
    onManualEntry: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var torchEnabled by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var captureInProgress by remember { mutableStateOf(false) }

    val adaptive = LocalKambioAdaptive.current
    if (!hasCameraPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(adaptive.horizontalPadding),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = KambioRadius.CardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.widthIn(max = adaptive.dialogMaxWidth)
            ) {
                Column(
                    modifier = Modifier.padding(KambioSpacing.EmptyStatePadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .background(ApricotAccent.copy(alpha = if (isDark) 0.20f else 0.14f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = if (isDark) ApricotBright else PetrolDeep,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "Permiso de cámara requerido",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Solo usamos la cámara localmente para leer etiquetas de precios. Nunca subimos fotografías. También puedes elegir una imagen desde tu galería.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRequestPermission,
                        shape = KambioRadius.InputShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApricotAccent,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("ocr_grant_camera_button")
                    ) {
                        Text("Permitir cámara", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onPickFromGallery,
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("ocr_gallery_no_cam_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(KambioSpacing.Small))
                        Text("Seleccionar de galería")
                    }
                    OutlinedButton(
                        onClick = onManualEntry,
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text("Ingresar precio manualmente")
                    }
                }
            }
        }
        return
    }

    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            imageCapture = capture
            try {
                cameraProvider.unbindAll()
                cameraRef = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture
                )
            } catch (_: Exception) {
                cameraRef = null
            }
        }, executor)

        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PetrolDarker)
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // True transparent cutout OCR Focus Overlay
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                val frameWidth = size.width * 0.80f
                val frameHeight = size.height * 0.24f
                val left = (size.width - frameWidth) / 2f
                val top = (size.height - frameHeight) / 2f

                drawRect(color = Color.Black.copy(alpha = 0.48f))
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(28f, 28f),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = ApricotAccent,
                    topLeft = Offset(left, top),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(28f, 28f),
                    style = Stroke(width = 6f)
                )
            }

            // Guide label & torch button
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = KambioSpacing.Standard,
                        start = KambioSpacing.ScreenHorizontal,
                        end = KambioSpacing.ScreenHorizontal
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)
            ) {
                Surface(
                    shape = KambioRadius.InputShape,
                    color = PetrolDarker.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = "Alinea el precio dentro del recuadro",
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = KambioSpacing.Standard, vertical = KambioSpacing.Small)
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        shape = KambioRadius.InputShape,
                        color = CoralAccent,
                        modifier = Modifier.testTag("ocr_error_banner")
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = KambioSpacing.Standard, vertical = KambioSpacing.Small)
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    torchEnabled = !torchEnabled
                    cameraRef?.cameraControl?.enableTorch(torchEnabled)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .background(PetrolDarker.copy(alpha = 0.78f), CircleShape)
                    .testTag("ocr_torch_button")
            ) {
                Icon(
                    imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = "Alternar linterna",
                    tint = if (torchEnabled) ApricotAccent else PureWhite
                )
            }
        }

        // Bottom Controls Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .padding(KambioSpacing.Standard),
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    OutlinedButton(
                        onClick = onPickFromGallery,
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("ocr_pick_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(KambioSpacing.Small))
                        Text("Galería")
                    }

                    Button(
                        onClick = {
                            val capture = imageCapture ?: return@Button
                            if (captureInProgress) return@Button
                            captureInProgress = true
                            capture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        captureInProgress = false
                                        val bitmap = imageProxyToRotatedBitmap(image)
                                        image.close()
                                        if (bitmap != null) {
                                            onBitmapCaptured(bitmap)
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        captureInProgress = false
                                    }
                                }
                            )
                        },
                        enabled = !captureInProgress,
                        shape = KambioRadius.InputShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApricotAccent,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 52.dp)
                            .testTag("ocr_take_photo_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(KambioSpacing.Small))
                        Text(
                            text = if (captureInProgress) "Capturando..." else "Tomar foto",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "Procesado localmente en tu teléfono · Sin subir imágenes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                }
            }
        }
    }
}

@Composable
private fun OcrConfirmationSection(
    state: OcrUiState,
    onSelectCandidate: (Int) -> Unit,
    onPriceTextChanged: (String) -> Unit,
    onCurrencySelected: (Currency) -> Unit,
    onToggleEditing: (Boolean) -> Unit,
    onRetake: () -> Unit,
    onConfirmConvert: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.isEditingPrice) {
        if (state.isEditingPrice) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val adaptive = LocalKambioAdaptive.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (adaptive.isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.maxSingleColumnWidth)
                    .padding(horizontal = adaptive.horizontalPadding, vertical = KambioSpacing.SectionGap),
                horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap)
            ) {
                // Left Bento Pane (6/12): Warning + Candidates + Editable Detected Price
                LazyColumn(
                    modifier = Modifier
                        .weight(6f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(bottom = KambioSpacing.BottomStandard),
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                ) {
                    if (state.isLowConfidence) {
                        item {
                            Surface(
                                shape = KambioRadius.SubCardShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ocr_low_confidence_banner")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                                    modifier = Modifier.padding(KambioSpacing.CardPadding)
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CoralAccent)
                                    Text(
                                        text = "No estamos seguros del precio detectado. Verifica el valor antes de continuar.",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                    if (state.candidates.size > 1) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)) {
                                Text(
                                    text = "Se detectaron varios precios. Selecciona uno:",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)) {
                                    itemsIndexed(state.candidates) { idx, candidate ->
                                        FilterChip(
                                            selected = idx == state.selectedCandidateIndex,
                                            onClick = { onSelectCandidate(idx) },
                                            label = { Text(candidate.rawText) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = KambioRadius.CardShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(KambioSpacing.CardPadding),
                                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                            ) {
                                Text(
                                    text = "Verifica el precio antes de convertir",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = state.editablePriceText,
                                    onValueChange = onPriceTextChanged,
                                    singleLine = true,
                                    prefix = {
                                        Text(
                                            text = state.detectedCurrency?.symbol?.plus(" ") ?: "",
                                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (isDark) ApricotBright else PetrolDeep
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = KambioRadius.InputShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag("ocr_detected_price_input")
                                )
                                if (state.detectedCurrency == null) {
                                    Text(
                                        text = "No se identificó la moneda. Selecciona una.",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CoralAccent,
                                        modifier = Modifier.testTag("ocr_missing_currency_text")
                                    )
                                } else {
                                    Text(
                                        text = "Moneda detectada",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(state.preferences.favoriteCurrencies) { _, currency ->
                                        FilterChip(
                                            selected = state.detectedCurrency == currency,
                                            onClick = { onCurrencySelected(currency) },
                                            label = { Text(currency.shortLabel) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("ocr_currency_${currency.code}")
                                        )
                                    }
                                }
                                if (state.errorMessage != null) {
                                    Text(
                                        text = state.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoralAccent
                                    )
                                }
                            }
                        }
                    }
                }

                // Right Bento Pane (6/12): Multi-currency conversions + Actions
                LazyColumn(
                    modifier = Modifier
                        .weight(6f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(bottom = KambioSpacing.BottomStandard),
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                ) {
                    if (state.conversions.isNotEmpty()) {
                        item {
                            val heroGradient = Brush.linearGradient(listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker))
                            Surface(
                                shape = KambioRadius.CardShape,
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ocr_conversions_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(heroGradient)
                                        .padding(KambioSpacing.HeroCardPadding),
                                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                                ) {
                                    state.conversions.forEach { (currency, value) ->
                                        val isSource = currency == state.detectedCurrency
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = currency.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = PureWhite.copy(alpha = 0.82f)
                                            )
                                            Text(
                                                text = MoneyFormatter.formatWithCurrency(value, currency, style, decimals),
                                                style = if (isSource || currency == Currency.VES) {
                                                    MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily)
                                                } else {
                                                    MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily)
                                                },
                                                fontWeight = FontWeight.Bold,
                                                color = if (currency == Currency.VES) ApricotBright else PureWhite
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(KambioSpacing.Micro))
                                    Text(
                                        text = "Tasa usada: ${MoneyFormatter.formatNumber(state.rates.usdToVes, style, decimals)} Bs/USD",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PureWhite.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            OutlinedButton(
                                onClick = { onToggleEditing(true) },
                                shape = KambioRadius.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("ocr_edit_price_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(KambioSpacing.Small))
                                Text("Editar precio")
                            }
                            Button(
                                onClick = onConfirmConvert,
                                enabled = state.parsedAmount != null && state.detectedCurrency != null,
                                shape = KambioRadius.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ApricotAccent,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("ocr_confirm_convert_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(KambioSpacing.Small))
                                Text("Convertir", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            OutlinedButton(
                                onClick = onRetake,
                                shape = KambioRadius.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(KambioSpacing.Small))
                                Text("Escanear otro")
                            }
                            if (state.conversions.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        val text = buildString {
                                            appendLine("Precio escaneado")
                                            appendLine()
                                            state.conversions.forEach { (cur, value) ->
                                                appendLine(MoneyFormatter.formatWithCurrency(value, cur, style, decimals))
                                            }
                                            appendLine()
                                            append("Tasa usada: ${MoneyFormatter.formatNumber(state.rates.usdToVes, style, decimals)} Bs/USD")
                                        }
                                        ShareHelper.shareText(
                                            context = context,
                                            text = text,
                                            chooserTitle = "Compartir precio escaneado",
                                            darkTheme = isDark
                                        )
                                    },
                                    shape = KambioRadius.InputShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(KambioSpacing.Small))
                                    Text("Compartir")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.maxSingleColumnWidth),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = KambioSpacing.ScreenTop,
                    bottom = KambioSpacing.BottomStandard
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
            ) {
            if (state.isLowConfidence) {
                item {
                    Surface(
                        shape = KambioRadius.SubCardShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ocr_low_confidence_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                            modifier = Modifier.padding(KambioSpacing.CardPadding)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CoralAccent)
                            Text(
                                text = "No estamos seguros del precio detectado. Verifica el valor antes de continuar.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            if (state.candidates.size > 1) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)) {
                        Text(
                            text = "Se detectaron varios precios. Selecciona uno:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)) {
                            itemsIndexed(state.candidates) { idx, candidate ->
                                FilterChip(
                                    selected = idx == state.selectedCandidateIndex,
                                    onClick = { onSelectCandidate(idx) },
                                    label = { Text(candidate.rawText) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Detected Price Editable Card
            item {
                Surface(
                    shape = KambioRadius.CardShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(KambioSpacing.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                    ) {
                        Text(
                            text = "Verifica el precio antes de convertir",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = state.editablePriceText,
                            onValueChange = onPriceTextChanged,
                            singleLine = true,
                            prefix = {
                                Text(
                                    text = state.detectedCurrency?.symbol?.plus(" ") ?: "",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = if (isDark) ApricotBright else PetrolDeep
                                )
                            },
                            textStyle = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = KambioRadius.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("ocr_detected_price_input")
                        )

                        if (state.detectedCurrency == null) {
                            Text(
                                text = "No se identificó la moneda. Selecciona una.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = CoralAccent,
                                modifier = Modifier.testTag("ocr_missing_currency_text")
                            )
                        } else {
                            Text(
                                text = "Moneda detectada",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(state.preferences.favoriteCurrencies) { _, currency ->
                                FilterChip(
                                    selected = state.detectedCurrency == currency,
                                    onClick = { onCurrencySelected(currency) },
                                    label = { Text(currency.shortLabel) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ocr_currency_${currency.code}")
                                )
                            }
                        }

                        if (state.errorMessage != null) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralAccent
                            )
                        }
                    }
                }
            }

            // Multi-currency Conversions Preview
            if (state.conversions.isNotEmpty()) {
                item {
                    val heroGradient = Brush.linearGradient(listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker))
                    Surface(
                        shape = KambioRadius.CardShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ocr_conversions_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(heroGradient)
                                .padding(KambioSpacing.HeroCardPadding),
                            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                        ) {
                            state.conversions.forEach { (currency, value) ->
                                val isSource = currency == state.detectedCurrency
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = currency.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PureWhite.copy(alpha = 0.82f)
                                    )
                                    Text(
                                        text = MoneyFormatter.formatWithCurrency(value, currency, style, decimals),
                                        style = if (isSource || currency == Currency.VES) {
                                            MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily)
                                        } else {
                                            MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily)
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = if (currency == Currency.VES) ApricotBright else PureWhite
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(KambioSpacing.Micro))
                            Text(
                                text = "Tasa usada: ${MoneyFormatter.formatNumber(state.rates.usdToVes, style, decimals)} Bs/USD",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }

            // Action Buttons: Editar precio & Convertir
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    OutlinedButton(
                        onClick = { onToggleEditing(true) },
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("ocr_edit_price_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(KambioSpacing.Small))
                        Text("Editar precio")
                    }

                    Button(
                        onClick = onConfirmConvert,
                        enabled = state.parsedAmount != null && state.detectedCurrency != null,
                        shape = KambioRadius.InputShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApricotAccent,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("ocr_confirm_convert_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(KambioSpacing.Small))
                        Text("Convertir", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Secondary actions: Scan again & Share
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    OutlinedButton(
                        onClick = onRetake,
                        shape = KambioRadius.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(KambioSpacing.Small))
                        Text("Escanear otro")
                    }
                    if (state.conversions.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val text = buildString {
                                    appendLine("Precio escaneado")
                                    appendLine()
                                    state.conversions.forEach { (cur, value) ->
                                        appendLine(MoneyFormatter.formatWithCurrency(value, cur, style, decimals))
                                    }
                                    appendLine()
                                    append("Tasa usada: ${MoneyFormatter.formatNumber(state.rates.usdToVes, style, decimals)} Bs/USD")
                                }
                                ShareHelper.shareText(
                                    context = context,
                                    text = text,
                                    chooserTitle = "Compartir precio escaneado",
                                    darkTheme = isDark
                                )
                            },
                            shape = KambioRadius.InputShape,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(KambioSpacing.Small))
                            Text("Compartir")
                        }
                    }
                }
            }
        }
        }
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
    return try {
        val rawBitmap = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees
        if (rotation == 0) {
            rawBitmap
        } else {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
        }
    } catch (_: Exception) {
        null
    }
}

@Suppress("DEPRECATION")
private fun triggerScanHaptic(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator?.vibrate(45L)
            }
        }
    }
}
