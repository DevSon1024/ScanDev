package com.devson.scandev.ui.scanner

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.SessionConfig
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ScannerViewModel : ViewModel() {

    private val _surfaceRequests = MutableStateFlow<SurfaceRequest?>(null)
    val surfaceRequests: StateFlow<SurfaceRequest?> = _surfaceRequests.asStateFlow()

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val previewUseCase = Preview.Builder().build().apply {
        setSurfaceProvider { request ->
            _surfaceRequests.value = request
        }
    }

    private var boundCamera: Camera? = null

    suspend fun bindToCamera(appContext: Context, lifecycleOwner: LifecycleOwner) {
        var cameraProvider: ProcessCameraProvider? = null
        val sessionConfig = SessionConfig(useCases = listOf(previewUseCase))

        try {
            cameraProvider = ProcessCameraProvider.awaitInstance(appContext)
            val camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                sessionConfig
            )
            boundCamera = camera
            _uiState.update {
                it.copy(
                    isCameraBound = true,
                    isTorchAvailable = camera.cameraInfo.hasFlashUnit(),
                    isTorchEnabled = false,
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
                    errorMessage = e.localizedMessage ?: "Unable to start camera preview."
                )
            }
        } finally {
            cameraProvider?.unbind(sessionConfig)
            boundCamera = null
            _surfaceRequests.value = null
            _uiState.update {
                it.copy(
                    isCameraBound = false,
                    isTorchAvailable = false,
                    isTorchEnabled = false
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

    override fun onCleared() {
        boundCamera = null
        _surfaceRequests.value = null
        super.onCleared()
    }
}
