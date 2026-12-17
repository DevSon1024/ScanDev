package com.devson.scandev.ui.scanner

import android.content.Context
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SessionConfig
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import com.devson.scandev.scanner.analyzer.BarcodeAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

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
                _uiState.update { it.copy(currentZoomRatio = zoomState.zoomRatio) }
            }
            zoomObserver = observer
            zoomLiveData.observe(lifecycleOwner, observer)

            val analyzer = BarcodeAnalyzer(
                maxSupportedZoomRatio = maxZoomRatio,
                isAutoZoomEnabled = { _uiState.value.isAutoZoomEnabled },
                onZoomSuggested = { suggestedRatio ->
                    val currentZoom = zoomLiveData.value
                    val minRatio = currentZoom?.minZoomRatio ?: minZoomRatio
                    val maxRatio = currentZoom?.maxZoomRatio ?: maxZoomRatio
                    val clamped = suggestedRatio.coerceIn(minRatio, maxRatio)
                    camera.cameraControl.setZoomRatio(clamped)
                    true
                },
                onBarcodeDetected = { barcode ->
                    _uiState.update { it.copy(latestScan = barcode) }
                }
            )
            activeAnalyzer = analyzer
            imageAnalysisUseCase.setAnalyzer(analysisExecutor, analyzer)

            _uiState.update {
                it.copy(
                    isCameraBound = true,
                    isTorchAvailable = camera.cameraInfo.hasFlashUnit(),
                    isTorchEnabled = false,
                    currentZoomRatio = initialZoom?.zoomRatio ?: 1f,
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
                    currentZoomRatio = 1f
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

    fun resetZoom() {
        val camera = boundCamera ?: return
        val zoomState = camera.cameraInfo.zoomState.value
        val minRatio = zoomState?.minZoomRatio ?: 1f
        val maxRatio = zoomState?.maxZoomRatio ?: 1f
        camera.cameraControl.setZoomRatio(1f.coerceIn(minRatio, maxRatio))
    }

    fun clearLatestScan() {
        _uiState.update { it.copy(latestScan = null) }
    }

    override fun onCleared() {
        imageAnalysisUseCase.clearAnalyzer()
        activeAnalyzer?.close()
        activeAnalyzer = null
        analysisExecutor.shutdown()
        boundCamera = null
        _surfaceRequests.value = null
        super.onCleared()
    }
}
