package com.devson.scandev.ui.scanner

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
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devson.scandev.scanner.analyzer.BarcodeAnalyzer
import com.devson.scandev.scanner.analyzer.GalleryBarcodeDecoder
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.parser.PayloadParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ScannerViewModel : ViewModel() {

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
                        Size(1280, 720),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()
        )
        .build()

    private var boundCamera: Camera? = null
    private var activeAnalyzer: BarcodeAnalyzer? = null
    private var focusClearJob: Job? = null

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
                isAutoZoomEnabled = { _uiState.value.isAutoZoomEnabled },
                isScanningPaused = { _uiState.value.isScanningPaused },
                onZoomSuggested = { suggestedRatio ->
                    val currentZoom = zoomLiveData.value
                    val minRatio = currentZoom?.minZoomRatio ?: minZoomRatio
                    val maxRatio = currentZoom?.maxZoomRatio ?: maxZoomRatio
                    val clamped = suggestedRatio.coerceIn(minRatio, maxRatio)
                    camera.cameraControl.setZoomRatio(clamped)
                    true
                },
                onBarcodeDetected = ::handleDetectedBarcode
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
                    focusPoint = null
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
        _uiState.update { it.copy(isAutoZoomEnabled = !it.isAutoZoomEnabled) }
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
            val result = GalleryBarcodeDecoder.decodeFromUri(context.applicationContext, uri)
            result.fold(
                onSuccess = { barcode ->
                    if (barcode != null) {
                        _uiState.update { it.copy(isGalleryDecoding = false) }
                        handleDetectedBarcode(barcode)
                    } else {
                        _uiState.update {
                            it.copy(
                                isGalleryDecoding = false,
                                snackbarMessage = "No QR or barcode found in image"
                            )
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

    private fun handleDetectedBarcode(barcode: DetectedBarcode) {
        val parsed = PayloadParser.parse(barcode)
        _uiState.update {
            it.copy(
                latestScan = barcode,
                activePayload = parsed,
                isScanningPaused = true
            )
        }
    }

    fun dismissResultSheet() {
        _uiState.update {
            it.copy(
                activePayload = null,
                latestScan = null,
                isScanningPaused = false
            )
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearLatestScan() {
        _uiState.update { it.copy(latestScan = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        focusClearJob?.cancel()
        imageAnalysisUseCase.clearAnalyzer()
        activeAnalyzer?.close()
        activeAnalyzer = null
        analysisExecutor.shutdown()
        boundCamera = null
        _surfaceRequests.value = null
        super.onCleared()
    }

    private companion object {
        const val FOCUS_INDICATOR_DURATION_MS = 1000L
    }
}
