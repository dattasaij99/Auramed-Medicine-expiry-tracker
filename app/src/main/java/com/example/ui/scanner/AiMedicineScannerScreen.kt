package com.example.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.ScannedMedicineData
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.inventory.UiState
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberExpiring
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonExpired
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.GoldHairline
import com.example.ui.theme.GoldTintContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOnGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted
import kotlinx.coroutines.launch

enum class ScanSide {
    FRONT, BACK
}

@Composable
fun AiMedicineScannerScreen(
    initialSide: ScanSide,
    frontBitmap: Bitmap?,
    backBitmap: Bitmap?,
    scanState: UiState<ScannedMedicineData>?,
    onSetFrontBitmap: (Bitmap?) -> Unit,
    onSetBackBitmap: (Bitmap?) -> Unit,
    onAnalyseClick: () -> Unit,
    onBack: () -> Unit,
    onSwitchToManual: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSideName by rememberSaveable(initialSide) { mutableStateOf(initialSide.name) }
    val activeSide = ScanSide.entries.firstOrNull { it.name == activeSideName } ?: ScanSide.FRONT
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCaptureSideName by rememberSaveable { mutableStateOf(ScanSide.FRONT.name) }
    var cameraPermissionMessage by remember { mutableStateOf<String?>(null) }
    var imageErrorMessage by remember { mutableStateOf<String?>(null) }
    var isDecodingImage by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUriString?.let(Uri::parse)
        val targetSide = ScanSide.entries.firstOrNull { it.name == pendingCaptureSideName } ?: ScanSide.FRONT
        if (success && uri != null) {
            isDecodingImage = true
            imageErrorMessage = null
            scope.launch {
                try {
                    val bitmap = ScannerImageUtils.decodeCompressedBitmap(context, uri)
                    if (targetSide == ScanSide.FRONT) onSetFrontBitmap(bitmap)
                    else onSetBackBitmap(bitmap)
                } catch (e: Exception) {
                    imageErrorMessage = e.localizedMessage ?: "Could not load captured photo."
                } finally {
                    isDecodingImage = false
                }
            }
        }
    }

    fun launchCameraFor(side: ScanSide) {
        cameraPermissionMessage = null
        imageErrorMessage = null
        pendingCaptureSideName = side.name
        runCatching {
            val uri = ScannerImageUtils.createCaptureUri(context, side.name.lowercase())
            pendingCaptureUriString = uri.toString()
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            imageErrorMessage = err.localizedMessage ?: "Unable to open camera on this device."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val targetSide = ScanSide.entries.firstOrNull { it.name == pendingCaptureSideName } ?: ScanSide.FRONT
            launchCameraFor(targetSide)
        } else {
            cameraPermissionMessage =
                "Camera permission is required to scan directly. Grant it in App Settings, or upload a photo from your gallery below."
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val targetSide = activeSide
            isDecodingImage = true
            imageErrorMessage = null
            scope.launch {
                try {
                    val bitmap = ScannerImageUtils.decodeCompressedBitmap(context, uri)
                    if (targetSide == ScanSide.FRONT) onSetFrontBitmap(bitmap)
                    else onSetBackBitmap(bitmap)
                } catch (e: Exception) {
                    imageErrorMessage = e.localizedMessage ?: "Could not load selected image."
                } finally {
                    isDecodingImage = false
                }
            }
        }
    }

    fun requestCameraOrLaunch(side: ScanSide) {
        pendingCaptureSideName = side.name
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraFor(side)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isAnalysing = scanState is UiState.Loading
    val hasAnyImage = frontBitmap != null || backBitmap != null
    val currentBitmap = if (activeSide == ScanSide.FRONT) frontBitmap else backBitmap

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("scanner_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = IvoryText
                            )
                        }
                        Column {
                            Text(
                                text = "AI Medicine Scanner",
                                style = MaterialTheme.typography.headlineSmall,
                                color = IvoryText,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Scan front & back packaging",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted
                            )
                        }
                    }
                    Surface(
                        onClick = onSwitchToManual,
                        modifier = Modifier.testTag("scanner_manual_entry_link"),
                        shape = RoundedCornerShape(50),
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Text(
                            text = "Manual",
                            style = MaterialTheme.typography.labelMedium,
                            color = LuminousGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Two clearly separated tabs: Front Side Scan | Back Side Scan
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(ObsidianSurface)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ScanSideTab(
                            title = "Front Side Scan",
                            isReady = frontBitmap != null,
                            selected = activeSide == ScanSide.FRONT,
                            onClick = { activeSideName = ScanSide.FRONT.name },
                            testTag = "scanner_tab_front",
                            modifier = Modifier.weight(1f)
                        )
                        ScanSideTab(
                            title = "Back Side Scan",
                            isReady = backBitmap != null,
                            selected = activeSide == ScanSide.BACK,
                            onClick = { activeSideName = ScanSide.BACK.name },
                            testTag = "scanner_tab_back",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Progress indicator showing both sides readiness
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StepPill(
                            label = "1. Front",
                            done = frontBitmap != null,
                            active = activeSide == ScanSide.FRONT,
                            modifier = Modifier.weight(1f)
                        )
                        StepPill(
                            label = "2. Back",
                            done = backBitmap != null,
                            active = activeSide == ScanSide.BACK,
                            modifier = Modifier.weight(1f)
                        )
                        StepPill(
                            label = "3. Analyse",
                            done = scanState is UiState.Success,
                            active = isAnalysing,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Side instruction
                    Text(
                        text = if (activeSide == ScanSide.FRONT) {
                            "Capture the front side of your medicine packaging."
                        } else {
                            "Now capture the back side to identify additional medicine details."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChampagneMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Active Side Preview Area
                    AnimatedContent(
                        targetState = activeSide to currentBitmap,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "scanner_preview"
                    ) { (side, bitmap) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .testTag("scanner_preview_card"),
                            shape = RoundedCornerShape(22.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (bitmap != null) ChampagneGold else GoldHairline
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isDecodingImage) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(color = ChampagneGold)
                                        Text(
                                            text = "Preparing image…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChampagneMuted
                                        )
                                    }
                                } else if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "${side.name} packaging preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // Corner readiness chip
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp),
                                        shape = RoundedCornerShape(50),
                                        color = ObsidianVoid.copy(alpha = 0.85f),
                                        border = BorderStroke(1.dp, EmeraldSafe.copy(alpha = 0.65f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = EmeraldSafe,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (side == ScanSide.FRONT) "Front captured" else "Back captured",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = IvoryText
                                            )
                                        }
                                    }
                                    // Independent remove action
                                    IconButton(
                                        onClick = {
                                            if (side == ScanSide.FRONT) onSetFrontBitmap(null)
                                            else onSetBackBitmap(null)
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .clip(CircleShape)
                                            .background(ObsidianVoid.copy(alpha = 0.82f))
                                            .testTag("scanner_remove_image_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Remove ${side.name} image",
                                            tint = CrimsonExpired
                                        )
                                    }
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(GoldTintContainer)
                                                .border(1.dp, GoldHairline, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DocumentScanner,
                                                contentDescription = null,
                                                tint = LuminousGold,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                        Text(
                                            text = if (side == ScanSide.FRONT) {
                                                "No Front Image Yet"
                                            } else {
                                                "No Back Image Yet"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IvoryText
                                        )
                                        Text(
                                            text = if (side == ScanSide.FRONT) {
                                                "Frame the medicine name & strip clearly in good light."
                                            } else {
                                                "Show expiry date, batch number, tablet count & manufacturer."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Capture / Retake & Gallery Upload Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { requestCameraOrLaunch(activeSide) },
                            enabled = !isAnalysing && !isDecodingImage,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("scanner_capture_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ChampagneGold),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = GoldTintContainer,
                                contentColor = IvoryText
                            )
                        ) {
                            Icon(
                                imageVector = if (currentBitmap != null) Icons.Outlined.Refresh else Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = LuminousGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (currentBitmap != null) "Retake" else "Camera",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                cameraPermissionMessage = null
                                imageErrorMessage = null
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isAnalysing && !isDecodingImage,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("scanner_gallery_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ObsidianElevated,
                                contentColor = IvoryText
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = ChampagneMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Gallery",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Dual thumbnail review strip (both images kept independently)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniSideThumbnail(
                                label = "Front",
                                bitmap = frontBitmap,
                                selected = activeSide == ScanSide.FRONT,
                                onClick = { activeSideName = ScanSide.FRONT.name },
                                modifier = Modifier.weight(1f)
                            )
                            MiniSideThumbnail(
                                label = "Back",
                                bitmap = backBitmap,
                                selected = activeSide == ScanSide.BACK,
                                onClick = { activeSideName = ScanSide.BACK.name },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Permission / Decoding / API Error Feedback
                    val displayBanner = cameraPermissionMessage ?: imageErrorMessage
                    if (displayBanner != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = AmberContainer,
                            border = BorderStroke(1.dp, AmberBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = AmberExpiring,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = displayBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberExpiring
                                )
                            }
                        }
                    }

                    if (scanState is UiState.Error) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scanner_api_error_card"),
                            shape = RoundedCornerShape(16.dp),
                            color = CrimsonContainer,
                            border = BorderStroke(1.dp, CrimsonBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = CrimsonExpired,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Scan could not complete",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = IvoryText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = scanState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneMuted
                                    )
                                }
                            }
                        }
                    }

                    // Helpful reminder about dosage safety rule
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = GoldTintContainer,
                        border = BorderStroke(1.dp, GoldHairline)
                    ) {
                        Text(
                            text = "Note: For your safety, AI extracts packaging details only. You will always enter Dosage manually before saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LuminousGold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }

                    // Analyse Medicine CTA
                    GoldPrimaryButton(
                        text = when {
                            isAnalysing -> "Analysing Packaging…"
                            frontBitmap != null && backBitmap != null -> "Analyse Medicine (2 Sides)"
                            hasAnyImage -> "Analyse Medicine"
                            else -> "Capture Front or Back First"
                        },
                        leadingIcon = Icons.Outlined.AutoAwesome,
                        enabled = hasAnyImage && !isAnalysing && !isDecodingImage,
                        isLoading = isAnalysing,
                        onClick = onAnalyseClick,
                        testTag = "analyse_medicine_button"
                    )

                    if (activeSide == ScanSide.FRONT && frontBitmap != null && backBitmap == null && !isAnalysing) {
                        OutlinedButton(
                            onClick = { activeSideName = ScanSide.BACK.name },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scanner_next_back_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GoldHairline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuminousGold)
                        ) {
                            Text("Continue to Back Side Scan →", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanSideTab(
    title: String,
    isReady: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) ChampagneGold else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isReady) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Captured",
                    tint = if (selected) ObsidianOnGold else EmeraldSafe,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) ObsidianOnGold else ChampagneMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StepPill(
    label: String,
    done: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = when {
        done -> GoldTintContainer
        active -> ObsidianElevated
        else -> ObsidianSurface
    }
    val border = when {
        done -> ChampagneGold
        active -> LuminousGold.copy(alpha = 0.6f)
        else -> ObsidianBorder
    }
    val textColor = when {
        done -> LuminousGold
        active -> IvoryText
        else -> SlateMuted
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = if (done || active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MiniSideThumbnail(
    label: String,
    bitmap: Bitmap?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ObsidianCardHigh else ObsidianElevated)
            .border(
                1.dp,
                if (selected) ChampagneGold else ObsidianBorder,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianVoid),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "$label side preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = SlateMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = IvoryText,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (bitmap != null) "Ready" else "Not set",
                style = MaterialTheme.typography.labelSmall,
                color = if (bitmap != null) EmeraldSafe else SlateMuted
            )
        }
    }
}
