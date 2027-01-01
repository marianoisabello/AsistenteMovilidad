package com.pampai.asistentemovilidad.feature.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pampai.asistentemovilidad.core.audio.SystemTtsAnnouncer
import com.pampai.asistentemovilidad.core.common.model.DetectedObstacle
import java.util.concurrent.Executors

/**
 * Detección y alerta de obstáculo (7.1 en arquitectura.md), reducida a un solo
 * dispositivo: usa la cámara del teléfono como bastón simulado (Sprint 1 del
 * plan de puesta en marcha de Seleccion_Algoritmos_ML_App_Movil.docx).
 */
@Composable
fun ObstacleDetectionScreen(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val appContext = remember { context.applicationContext }
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModelFactory = remember { ObstacleDetectionViewModelFactory(appContext) }
    val viewModel: ObstacleDetectionViewModel = viewModel(factory = viewModelFactory)
    val detections by viewModel.detections.collectAsStateWithLifecycle()
    val latency by viewModel.latency.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val screenAnnouncer = remember { SystemTtsAnnouncer(appContext) }
    DisposableEffect(Unit) { onDispose { screenAnnouncer.shutdown() } }
    LaunchedEffect(Unit) {
        screenAnnouncer.announce("Detección de obstáculos activada. Apuntá la cámara hacia adelante.")
    }

    Box(modifier.fillMaxSize()) {
        if (hasCameraPermission) {
            CameraPreviewWithAnalysis(
                lifecycleOwner = lifecycleOwner,
                onFrame = viewModel::onFrameAnalyzed,
                modifier = Modifier.fillMaxSize(),
            )
            DetectionOverlay(
                detections = detections,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
            )
            latency?.let { stats ->
                // Overlay de debug: solo visual, no lo lee TalkBack como contenido principal.
                Text(
                    text = "IA ${stats.p50Ms} ms · p95 ${stats.p95Ms} ms",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (onBack != null) {
                TextButton(
                    onClick = {
                        screenAnnouncer.announce("Volviendo a inicio")
                        onBack()
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .background(Color.Black.copy(alpha = 0.4f)),
                ) {
                    Text("← Volver", color = Color.White, fontSize = 20.sp)
                }
            }
        } else {
            Text(
                text = "La app necesita la cámara para detectar obstáculos.",
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        }
    }
}

@Composable
private fun CameraPreviewWithAnalysis(
    lifecycleOwner: LifecycleOwner,
    onFrame: (Bitmap) -> Unit,
    modifier: Modifier = Modifier,
) {
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener(
                {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { imageAnalysis ->
                            imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                onFrame(imageProxy.toUprightBitmap())
                                imageProxy.close()
                            }
                        }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}

@Composable
private fun DetectionOverlay(detections: List<DetectedObstacle>, modifier: Modifier = Modifier) {
    Column(modifier) {
        detections.take(3).forEach { obstacle ->
            Text(
                text = "${obstacle.label} · ${(obstacle.confidence * 100).toInt()}% · ${obstacle.side}",
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
