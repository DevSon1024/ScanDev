package com.devson.scandev.ui.scanner

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SessionConfig
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.viewModelScope
import com.devson.scandev.data.local.ScanDevDatabase
import com.devson.scandev.data.local.ScanHistoryRepository
import com.devson.scandev.data.preferences.SettingsRepository
import com.devson.scandev.scanner.analyzer.BarcodeAnalyzer
import com.devson.scandev.scanner.analyzer.GalleryBarcodeDecoder
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.model.ScanMode
import com.devson.scandev.scanner.model.ScannedPayload
import com.devson.scandev.scanner.parser.PayloadParser
import com.devson.scandev.scanner.util.ScanFeedbackPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val historyRepository = ScanHistoryRepository(
        ScanDevDatabase.getInstance(application).scanHistoryDao()
    )
    private val feedbackPlayer = ScanFeedbackPlayer()

    private val _surfaceRequests = MutableStateFlow<SurfaceRequest?>(null)
    val surfaceRequests: StateFlow<SurfaceRequest?> = _surfaceRequests.asStateFlow()

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val previewUseCase = Preview.Builder().build().apply {
        setSurfaceProvider { request ->
            _surfaceRequests.value = request
        }
    }

    private val imageAnalysisUseCase = ImageAnalysis.Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(1920, 1080),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()
        )
        .build()

    private var boundCamera: Camera? = null
    private var activeAnalyzer: BarcodeAnalyzer? = null
    private var focusClearJob: Job? = null
    private var latestScanClearJob: Job? = null
    private var lastBatchInsertMs: Long = 0L
    private val multiTtlCache = LinkedHashMap<String, DetectedBarcode>()

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        isAutoZoomEnabled = settings.isAutoZoomEnabled
                    )
                }
            }
        }
    }

    suspend fun bindToCamera(appContext: Context, lifecycleOwner: LifecycleOwner) {
        var cameraProvider: ProcessCameraProvider? = null
        val sessionConfig = SessionConfig(useCases = listOf(previewUseCase, imageAnalysisUseCase))
        var zoomObserver: Observer<ZoomState>? = null
        var boundZoomLiveData = boundCamera?.cameraInfo?.zoomState

        try {
            cameraProvider = ProcessCameraProvider.awaitInstance(appContext)
            val camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                sessionConfig
            )
            boundCamera = camera

            val zoomLiveData = camera.cameraInfo.zoomState
            boundZoomLiveData = zoomLiveData
            val initialZoom = zoomLiveData.value
            val minZoomRatio = initialZoom?.minZoomRatio ?: 1f
            val maxZoomRatio = initialZoom?.maxZoomRatio ?: 1f

            val observer = Observer<ZoomState> { zoomState ->
                _uiState.update {
                    it.copy(
                        currentZoomRatio = zoomState.zoomRatio,
                        minZoomRatio = zoomState.minZoomRatio,
                        maxZoomRatio = zoomState.maxZoomRatio
                    )
                }
            }
            zoomObserver = observer
            zoomLiveData.observe(lifecycleOwner, observer)

            val analyzer = BarcodeAnalyzer(
                maxSupportedZoomRatio = maxZoomRatio,
                isAutoZoomEnabled = {
                    _uiState.value.settings.isAutoZoomEnabled && _uiState.value.scanMode != ScanMode.MULTI
                },
                isScanningPaused = { _uiState.value.isScanningPaused },
                isMultiMode = { _uiState.value.scanMode == ScanMode.MULTI },
                debounceMsProvider = {
                    if (_uiState.value.scanMode == ScanMode.BATCH) BATCH_DEBOUNCE_MS else SINGLE_DEBOUNCE_MS
                },
                onZoomSuggested = { suggestedRatio ->
                    val currentZoom = zoomLiveData.value
                    val minRatio = currentZoom?.minZoomRatio ?: minZoomRatio
                    val maxRatio = currentZoom?.maxZoomRatio ?: maxZoomRatio
                    val clamped = suggestedRatio.coerceIn(minRatio, maxRatio)
                    camera.cameraControl.setZoomRatio(clamped)
                    true
                },
                onBarcodesDetected = ::handleDetectedBarcodes
            )
            activeAnalyzer = analyzer
            imageAnalysisUseCase.setAnalyzer(analysisExecutor, analyzer)

            _uiState.update {
                it.copy(
                    isCameraBound = true,
                    isTorchAvailable = camera.cameraInfo.hasFlashUnit(),
                    isTorchEnabled = false,
                    currentZoomRatio = initialZoom?.zoomRatio ?: 1f,
                    minZoomRatio = minZoomRatio,
                    maxZoomRatio = maxZoomRatio,
                    errorMessage = null
                )
            }
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isCameraBound = false,
                    isTorchAvailable = false,
                    isTorchEnabled = false,
                    currentZoomRatio = 1f,
                    minZoomRatio = 1f,
                    maxZoomRatio = 1f,
                    errorMessage = e.localizedMessage ?: "Unable to start camera preview."
                )
            }
        } finally {
            zoomObserver?.let { observer ->
                boundZoomLiveData?.removeObserver(observer)
            }
            imageAnalysisUseCase.clearAnalyzer()
            activeAnalyzer?.close()
            activeAnalyzer = null
            cameraProvider?.unbind(sessionConfig)
            boundCamera = null
            _surfaceRequests.value = null
            _uiState.update {
                it.copy(
                    isCameraBound = false,
                    isTorchAvailable = false,
                    isTorchEnabled = false,
                    currentZoomRatio = 1f,
                    minZoomRatio = 1f,
                    maxZoomRatio = 1f,
                    focusPoint = null,
                    latestScan = null,
                    liveDetectedBarcodes = emptyList(),
                    isScanningPaused = false
                )
            }
        }
    }

    fun toggleTorch() {
        val camera = boundCamera ?: return
        if (!camera.cameraInfo.hasFlashUnit()) return

        val nextState = !_uiState.value.isTorchEnabled
        camera.cameraControl.enableTorch(nextState)
        _uiState.update { it.copy(isTorchEnabled = nextState) }
    }

    fun toggleAutoZoom() {
        val next = !_uiState.value.isAutoZoomEnabled
        _uiState.update { it.copy(isAutoZoomEnabled = next) }
        viewModelScope.launch {
            settingsRepository.setAutoZoomEnabled(next)
        }
    }

    fun setScanMode(mode: ScanMode) {
        latestScanClearJob?.cancel()
        multiTtlCache.clear()
        if (mode == ScanMode.MULTI && _uiState.value.currentZoomRatio > 1.05f) {
            resetZoom()
        }
        _uiState.update {
            it.copy(
                scanMode = mode,
                liveDetectedBarcodes = emptyList(),
                capturedMultiPayloads = emptyList(),
                isMultiSheetVisible = false,
                isBatchSheetVisible = false,
                activePayload = null,
                latestScan = null,
                isScanningPaused = false
            )
        }
    }

    fun captureVisibleBarcodes() {
        val visible = _uiState.value.liveDetectedBarcodes
        if (visible.isEmpty()) return

        if (_uiState.value.settings.isBeepEnabled) {
            feedbackPlayer.playBeep()
        }

        val parsed = visible.map(PayloadParser::parse)
        _uiState.update {
            it.copy(
                capturedMultiPayloads = parsed,
                isMultiSheetVisible = true,
                isScanningPaused = true
            )
        }
    }

    fun selectLiveBarcode(barcode: DetectedBarcode) {
        val state = _uiState.value
        val parsed = PayloadParser.parse(barcode)

        if (state.settings.isBeepEnabled) {
            feedbackPlayer.playBeep()
        }
        if (state.settings.isSaveHistoryEnabled) {
            viewModelScope.launch {
                historyRepository.insertPayload(parsed, barcode.timestampMs)
            }
        }

        _uiState.update {
            it.copy(
                latestScan = barcode,
                activePayload = parsed,
                isScanningPaused = true
            )
        }
    }

    fun inspectMultiItem(payload: ScannedPayload) {
        _uiState.update {
            it.copy(
                isMultiSheetVisible = false,
                activePayload = payload,
                isScanningPaused = true
            )
        }
    }

    fun dismissMultiSheet() {
        _uiState.update {
            it.copy(
                capturedMultiPayloads = emptyList(),
                isMultiSheetVisible = false,
                isScanningPaused = false
            )
        }
    }

    fun savePayloadsToHistory(payloads: List<ScannedPayload>) {
        if (payloads.isEmpty()) return
        viewModelScope.launch {
            val baseTime = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                payloads.forEachIndexed { index, payload ->
                    historyRepository.insertPayload(payload, baseTime + index)
                }
            }
            _uiState.update {
                it.copy(snackbarMessage = "Saved ${payloads.size} codes to history")
            }
        }
    }

    fun openBatchSheet() {
        _uiState.update { it.copy(isBatchSheetVisible = true, isScanningPaused = true) }
    }

    fun dismissBatchSheet() {
        _uiState.update { it.copy(isBatchSheetVisible = false, isScanningPaused = false) }
    }

    fun inspectBatchItem(payload: ScannedPayload) {
        _uiState.update {
            it.copy(
                isBatchSheetVisible = false,
                activePayload = payload,
                isScanningPaused = true
            )
        }
    }

    fun removeBatchItem(index: Int) {
        _uiState.update { state ->
            if (index !in state.batchItems.indices) return@update state
            val updated = state.batchItems.toMutableList().apply { removeAt(index) }
            state.copy(
                batchItems = updated,
                isBatchSheetVisible = if (updated.isEmpty()) false else state.isBatchSheetVisible,
                isScanningPaused = if (updated.isEmpty()) false else state.isScanningPaused
            )
        }
    }

    fun clearBatchItems() {
        _uiState.update {
            it.copy(
                batchItems = emptyList(),
                isBatchSheetVisible = false,
                isScanningPaused = false
            )
        }
    }

    fun onPinchZoom(zoomFactor: Float) {
        val camera = boundCamera ?: return
        if (!zoomFactor.isFinite() || zoomFactor <= 0f) return

        val state = _uiState.value
        val clamped = (state.currentZoomRatio * zoomFactor).coerceIn(
            state.minZoomRatio,
            state.maxZoomRatio
        )
        camera.cameraControl.setZoomRatio(clamped)
    }

    fun resetZoom() {
        val camera = boundCamera ?: return
        val state = _uiState.value
        camera.cameraControl.setZoomRatio(1f.coerceIn(state.minZoomRatio, state.maxZoomRatio))
    }

    fun onTapToFocus(surfacePoint: Offset, viewfinderWidth: Float, viewfinderHeight: Float) {
        if (viewfinderWidth <= 0f || viewfinderHeight <= 0f) return

        focusClearJob?.cancel()
        _uiState.update { it.copy(focusPoint = surfacePoint) }
        focusClearJob = viewModelScope.launch {
            delay(FOCUS_INDICATOR_DURATION_MS)
            _uiState.update { it.copy(focusPoint = null) }
        }

        val camera = boundCamera ?: return
        val factory = SurfaceOrientedMeteringPointFactory(viewfinderWidth, viewfinderHeight)
        val meteringPoint = factory.createPoint(surfacePoint.x, surfacePoint.y)
        val action = FocusMeteringAction.Builder(meteringPoint)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        camera.cameraControl.startFocusAndMetering(action)
    }

    fun decodeGalleryImage(context: Context, uri: Uri) {
        if (_uiState.value.isGalleryDecoding) return

        viewModelScope.launch {
            _uiState.update { it.copy(isGalleryDecoding = true) }
            val result = GalleryBarcodeDecoder.decodeAllFromUri(context.applicationContext, uri)
            result.fold(
                onSuccess = { barcodes ->
                    when {
                        barcodes.isEmpty() -> {
                            _uiState.update {
                                it.copy(
                                    isGalleryDecoding = false,
                                    snackbarMessage = "No QR or barcode found in image"
                                )
                            }
                        }
                        barcodes.size == 1 -> {
                            _uiState.update { it.copy(isGalleryDecoding = false) }
                            selectLiveBarcode(barcodes.first())
                        }
                        else -> {
                            val parsed = barcodes.map(PayloadParser::parse)
                            _uiState.update {
                                it.copy(
                                    isGalleryDecoding = false,
                                    capturedMultiPayloads = parsed,
                                    isMultiSheetVisible = true,
                                    isScanningPaused = true
                                )
                            }
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isGalleryDecoding = false,
                            snackbarMessage = error.localizedMessage ?: "Unable to decode selected image"
                        )
                    }
                }
            )
        }
    }

    private fun handleDetectedBarcodes(barcodes: List<DetectedBarcode>) {
        val state = _uiState.value
        if (state.scanMode == ScanMode.MULTI) {
            val now = System.currentTimeMillis()
            for (barcode in barcodes) {
                multiTtlCache[barcode.rawValue] = barcode
            }
            val iterator = multiTtlCache.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (now - entry.value.timestampMs > MULTI_TTL_MS) {
                    iterator.remove()
                }
            }
            val stabilized = multiTtlCache.values
                .sortedBy { it.boundingBox?.top ?: Int.MAX_VALUE }
            _uiState.update { it.copy(liveDetectedBarcodes = stabilized) }
            return
        }

        val barcode = barcodes.firstOrNull() ?: return
        val parsed = PayloadParser.parse(barcode)

        if (state.settings.isBeepEnabled) {
            feedbackPlayer.playBeep()
        }

        if (state.settings.isSaveHistoryEnabled) {
            viewModelScope.launch {
                historyRepository.insertPayload(parsed, barcode.timestampMs)
            }
        }

        if (state.scanMode == ScanMode.BATCH) {
            val topValue = state.batchItems.firstOrNull()?.rawValue
            val isImmediateDuplicate =
                topValue == parsed.rawValue && (barcode.timestampMs - lastBatchInsertMs) < BATCH_DEBOUNCE_MS
            if (!isImmediateDuplicate) {
                lastBatchInsertMs = barcode.timestampMs
                _uiState.update {
                    it.copy(
                        latestScan = barcode,
                        batchItems = listOf(parsed) + it.batchItems,
                        isScanningPaused = false
                    )
                }
                scheduleLatestScanClear()
            }
        } else {
            if (state.settings.isAutoOpenUrls && parsed is ScannedPayload.WebUrl) {
                _uiState.update {
                    it.copy(
                        latestScan = barcode,
                        autoOpenUrlEvent = parsed
                    )
                }
                scheduleLatestScanClear()
            } else {
                latestScanClearJob?.cancel()
                _uiState.update {
                    it.copy(
                        latestScan = barcode,
                        activePayload = parsed,
                        isScanningPaused = true
                    )
                }
            }
        }
    }

    private fun scheduleLatestScanClear() {
        latestScanClearJob?.cancel()
        latestScanClearJob = viewModelScope.launch {
            delay(LATEST_SCAN_FLASH_MS)
            _uiState.update { state ->
                if (state.isScanningPaused) state else state.copy(latestScan = null)
            }
        }
    }

    fun dismissResultSheet() {
        latestScanClearJob?.cancel()
        val hasMultiCapture = _uiState.value.capturedMultiPayloads.isNotEmpty()
        _uiState.update {
            it.copy(
                activePayload = null,
                latestScan = null,
                isMultiSheetVisible = hasMultiCapture,
                isScanningPaused = hasMultiCapture
            )
        }
    }

    fun consumeAutoOpenUrl() {
        _uiState.update { it.copy(autoOpenUrlEvent = null) }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        focusClearJob?.cancel()
        latestScanClearJob?.cancel()
        imageAnalysisUseCase.clearAnalyzer()
        activeAnalyzer?.close()
        activeAnalyzer = null
        analysisExecutor.shutdown()
        feedbackPlayer.release()
        multiTtlCache.clear()
        boundCamera = null
        _surfaceRequests.value = null
        super.onCleared()
    }

    private companion object {
        const val FOCUS_INDICATOR_DURATION_MS = 1000L
        const val LATEST_SCAN_FLASH_MS = 700L
        const val SINGLE_DEBOUNCE_MS = 1500L
        const val BATCH_DEBOUNCE_MS = 2000L
        const val MULTI_TTL_MS = 500L
    }
}
