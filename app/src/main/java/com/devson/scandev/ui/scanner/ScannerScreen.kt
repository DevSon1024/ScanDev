package com.devson.scandev.ui.scanner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devson.scandev.scanner.action.PayloadActionDispatcher
import com.devson.scandev.scanner.model.ScanMode
import com.devson.scandev.scanner.util.BoundingBoxMapper
import com.devson.scandev.ui.scanner.components.BatchQueueBottomSheet
import com.devson.scandev.ui.scanner.components.MultiScanResultBottomSheet
import com.devson.scandev.ui.scanner.components.ScanResultBottomSheet
import com.devson.scandev.ui.scanner.components.ScannerHudOverlay
import java.util.Locale

@Composable
fun ScannerScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    sharedImageUri: Uri? = null,
    onSharedImageHandled: () -> Unit = {},
    viewModel: ScannerViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val surfaceRequest by viewModel.surfaceRequests.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentScanMode by rememberUpdatedState(uiState.scanMode)
    val currentLiveBarcodes by rememberUpdatedState(uiState.liveDetectedBarcodes)
    val currentHapticsEnabled by rememberUpdatedState(uiState.settings.isHapticsEnabled)
    val hitPaddingPx = with(density) { 12.dp.toPx() }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.decodeGalleryImage(context, uri)
        }
    }

    LaunchedEffect(lifecycleOwner) {
        viewModel.bindToCamera(context.applicationContext, lifecycleOwner)
    }

    LaunchedEffect(sharedImageUri) {
        val uri = sharedImageUri ?: return@LaunchedEffect
        viewModel.decodeGalleryImage(context, uri)
        onSharedImageHandled()
    }

    LaunchedEffect(uiState.latestScan?.timestampMs) {
        if (uiState.latestScan != null && uiState.settings.isHapticsEnabled) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(uiState.autoOpenUrlEvent) {
        val urlPayload = uiState.autoOpenUrlEvent ?: return@LaunchedEffect
        PayloadActionDispatcher.dispatchPrimaryAction(context, urlPayload)
            .onFailure { error ->
                viewModel.showSnackbar(error.localizedMessage ?: "Unable to open URL")
            }
        viewModel.consumeAutoOpenUrl()
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            viewModel.onPinchZoom(zoom)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (currentScanMode == ScanMode.MULTI) {
                            val hitBarcode = currentLiveBarcodes.firstOrNull { barcode ->
                                val box = barcode.boundingBox ?: return@firstOrNull false
                                val mapped = BoundingBoxMapper.mapToCanvas(
                                    boundingBox = box,
                                    imageWidth = barcode.imageWidth,
                                    imageHeight = barcode.imageHeight,
                                    rotationDegrees = barcode.rotationDegrees,
                                    canvasWidth = size.width.toFloat(),
                                    canvasHeight = size.height.toFloat()
                                ) ?: return@firstOrNull false
                                offset.x in (mapped.left - hitPaddingPx)..(mapped.right + hitPaddingPx) &&
                                    offset.y in (mapped.top - hitPaddingPx)..(mapped.bottom + hitPaddingPx)
                            }
                            if (hitBarcode != null) {
                                if (currentHapticsEnabled) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                viewModel.selectLiveBarcode(hitBarcode)
                                return@detectTapGestures
                            }
                        }
                        viewModel.onTapToFocus(
                            surfacePoint = offset,
                            viewfinderWidth = size.width.toFloat(),
                            viewfinderHeight = size.height.toFloat()
                        )
                    }
                }
        ) {
            surfaceRequest?.let { request ->
                CameraXViewfinder(
                    surfaceRequest = request,
                    implementationMode = ImplementationMode.EXTERNAL,
                    modifier = Modifier.fillMaxSize()
                )
            }

            ScannerHudOverlay(
                scanMode = uiState.scanMode,
                latestScan = uiState.latestScan,
                detectedBarcodes = uiState.liveDetectedBarcodes,
                focusPoint = uiState.focusPoint,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF101318).copy(alpha = 0.80f),
                contentColor = Color.White,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScanMode.entries.forEach { mode ->
                        val selected = uiState.scanMode == mode
                        Surface(
                            onClick = { viewModel.setScanMode(mode) },
                            shape = RoundedCornerShape(24.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                Color.White
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (mode) {
                                        ScanMode.SINGLE -> "Single"
                                        ScanMode.MULTI -> "Multi"
                                        ScanMode.BATCH -> "Batch"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF101318).copy(alpha = 0.72f),
                contentColor = Color.White,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.scanMode != ScanMode.MULTI) {
                        Surface(
                            onClick = viewModel::toggleAutoZoom,
                            shape = RoundedCornerShape(20.dp),
                            color = if (uiState.isAutoZoomEnabled) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            } else {
                                Color.Transparent
                            },
                            contentColor = Color.White,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CenterFocusStrong,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (uiState.isAutoZoomEnabled) "Auto-Zoom" else "Manual",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = viewModel::resetZoom,
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1fx", uiState.currentZoomRatio),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SnackbarHost(hostState = snackbarHostState)

            AnimatedVisibility(
                visible = uiState.scanMode == ScanMode.MULTI,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                val count = uiState.liveDetectedBarcodes.size
                ExtendedFloatingActionButton(
                    onClick = {
                        if (count > 0) {
                            if (uiState.settings.isHapticsEnabled) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            viewModel.captureVisibleBarcodes()
                        }
                    },
                    containerColor = if (count > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color(0xFF1F242D).copy(alpha = 0.85f)
                    },
                    contentColor = if (count > 0) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        Color.White.copy(alpha = 0.6f)
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Camera,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = "Capture ($count)",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                )
            }

            AnimatedVisibility(
                visible = uiState.scanMode == ScanMode.BATCH && uiState.batchItems.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Surface(
                    onClick = viewModel::openBatchSheet,
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    tonalElevation = 6.dp,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DynamicFeed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${uiState.batchItems.size} scanned",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF101318).copy(alpha = 0.82f),
                contentColor = Color.White,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Scan history",
                            tint = Color.White
                        )
                    }

                    if (uiState.isTorchAvailable) {
                        IconButton(
                            onClick = viewModel::toggleTorch,
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (uiState.isTorchEnabled) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = if (uiState.isTorchEnabled) {
                                    Icons.Rounded.FlashlightOn
                                } else {
                                    Icons.Rounded.FlashlightOff
                                },
                                contentDescription = if (uiState.isTorchEnabled) {
                                    "Turn off flashlight"
                                } else {
                                    "Turn on flashlight"
                                },
                                tint = if (uiState.isTorchEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White
                                }
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (!uiState.isGalleryDecoding) {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isGalleryDecoding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Gallery",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (uiState.isMultiSheetVisible && uiState.capturedMultiPayloads.isNotEmpty()) {
            MultiScanResultBottomSheet(
                payloads = uiState.capturedMultiPayloads,
                onDismiss = viewModel::dismissMultiSheet,
                onInspectItem = viewModel::inspectMultiItem,
                onCopySingle = { payload ->
                    PayloadActionDispatcher.copyToClipboard(context, payload.formatName, payload.rawValue)
                        .onSuccess { msg -> if (msg != null) viewModel.showSnackbar(msg) }
                        .onFailure { err ->
                            viewModel.showSnackbar(err.localizedMessage ?: "Unable to copy")
                        }
                },
                onCopySelected = { text ->
                    PayloadActionDispatcher.copyToClipboard(context, "Captured Codes", text)
                        .onSuccess { msg -> if (msg != null) viewModel.showSnackbar(msg) }
                        .onFailure { err ->
                            viewModel.showSnackbar(err.localizedMessage ?: "Unable to copy")
                        }
                },
                onShareSelected = { text ->
                    PayloadActionDispatcher.shareText(context, text)
                        .onFailure { err ->
                            viewModel.showSnackbar(err.localizedMessage ?: "Unable to share")
                        }
                },
                onSaveSelected = { selectedPayloads ->
                    viewModel.savePayloadsToHistory(selectedPayloads)
                }
            )
        }

        if (uiState.isBatchSheetVisible) {
            BatchQueueBottomSheet(
                items = uiState.batchItems,
                onDismiss = viewModel::dismissBatchSheet,
                onInspectItem = viewModel::inspectBatchItem,
                onRemoveItem = viewModel::removeBatchItem,
                onCopyAll = {
                    val joined = uiState.batchItems.joinToString("\n") { it.rawValue }
                    PayloadActionDispatcher.copyToClipboard(context, "Batch Scans", joined)
                        .onSuccess { msg -> if (msg != null) viewModel.showSnackbar(msg) }
                        .onFailure { err ->
                            viewModel.showSnackbar(err.localizedMessage ?: "Unable to copy")
                        }
                },
                onShareAll = {
                    val joined = uiState.batchItems.joinToString("\n") { it.rawValue }
                    PayloadActionDispatcher.shareText(context, joined)
                        .onFailure { err ->
                            viewModel.showSnackbar(err.localizedMessage ?: "Unable to share")
                        }
                },
                onClearAll = viewModel::clearBatchItems
            )
        }

        uiState.activePayload?.let { payload ->
            ScanResultBottomSheet(
                payload = payload,
                onDismiss = viewModel::dismissResultSheet,
                onPrimaryAction = {
                    PayloadActionDispatcher.dispatchPrimaryAction(context, payload)
                        .onSuccess { msg ->
                            if (msg != null) viewModel.showSnackbar(msg)
                        }
                        .onFailure { error ->
                            viewModel.showSnackbar(error.localizedMessage ?: "Unable to perform action")
                        }
                },
                onCopyRaw = {
                    PayloadActionDispatcher.copyToClipboard(context, "Scanned Value", payload.rawValue)
                        .onSuccess { msg ->
                            if (msg != null) viewModel.showSnackbar(msg)
                        }
                        .onFailure { error ->
                            viewModel.showSnackbar(error.localizedMessage ?: "Unable to copy")
                        }
                },
                onShare = {
                    PayloadActionDispatcher.shareText(context, payload.rawValue)
                        .onFailure { error ->
                            viewModel.showSnackbar(error.localizedMessage ?: "Unable to share")
                        }
                }
            )
        }

        uiState.errorMessage?.let { message ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
