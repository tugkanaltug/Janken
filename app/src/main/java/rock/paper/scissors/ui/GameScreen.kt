package rock.paper.scissors.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import kotlinx.coroutines.delay
import rock.paper.scissors.GestureRecognizerHelper
import rock.paper.scissors.R
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// C++ interop and constants
private external fun playRound(
    playerMove: Int, x: IntArray, w: IntArray, v: IntArray, fw: IntArray
): IntArray

private const val N_VAL_1 = 2
private const val N_VAL_2 = 5
private const val STATE_SIZE_1 = 3 * N_VAL_1 + 1
private const val STATE_SIZE_2 = 3 * N_VAL_2 + 1
private const val TOTAL_STATE_SIZE = 7 + 16 + 31
private const val TOTAL_WEIGHT_SIZE = 21 + 48 + 93
private const val COUNTER_SIZE = 3
private const val N_MODELS = 3
private const val TOTAL_V_SIZE = COUNTER_SIZE * N_MODELS

// Load the native library
private fun loadNativeLibrary() {
    System.loadLibrary("janken-lib")
}

@Composable
fun GameScreen() {
    loadNativeLibrary()

    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val previewView = remember { PreviewView(context) }
    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }

    // Game State Variables
    val x = remember {
        IntArray(TOTAL_STATE_SIZE).apply {
            this[STATE_SIZE_1 - 1] = -1; this[STATE_SIZE_1 + STATE_SIZE_2 - 1] =
            -1; this[TOTAL_STATE_SIZE - 1] = -1
        }
    }
    val w = remember { IntArray(TOTAL_WEIGHT_SIZE) }
    val v = remember { IntArray(TOTAL_V_SIZE) }
    val fw = remember { IntArray(COUNTER_SIZE) }

    // UI State
    var statusText by remember { mutableStateOf(context.getString(R.string.initial_status)) }
    var scoreText by remember { mutableStateOf(context.getString(R.string.score, 0, 0, 0)) }
    var recognizedGesture by remember { mutableStateOf("") }
    var isMoveBlocked by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }

    fun getHandName(move: Int): String {
        return when (move) {
            1 -> context.getString(R.string.rock)
            2 -> context.getString(R.string.scissors)
            3 -> context.getString(R.string.paper)
            else -> ""
        }
    }

    fun updateScoreView() {
        scoreText = context.getString(R.string.score, fw[0], fw[1], fw[2])
    }

    fun processMove(playerMove: Int) {
        if (isMoveBlocked) return

        val results: IntArray = playRound(playerMove, x, w, v, fw)
        val resultCode = results[0]
        val machineMove = results[1]
        val pred = results[2]
        val playerHand = getHandName(playerMove)
        val machineHand = getHandName(machineMove)
        val predictionHand = getHandName(pred)

        val resultText = when (resultCode) {
            0 -> context.getString(R.string.you_won)
            1 -> context.getString(R.string.draw)
            else -> context.getString(R.string.machine_won)
        }

        statusText = """
            ${context.getString(R.string.status_line_1, playerHand, machineHand)}
            ${context.getString(R.string.status_line_2, predictionHand)}
            $resultText
            """.trimIndent()

        updateScoreView()
        isMoveBlocked = true
    }

    LaunchedEffect(isMoveBlocked) {
        if (isMoveBlocked) {
            countdown = 5
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
            isMoveBlocked = false
        }
    }

    val gestureRecognizerHelper = remember {
        GestureRecognizerHelper(context, object : GestureRecognizerHelper.GestureListener {
            override fun onError(error: String) {
                statusText = error
            }

            override fun onResults(result: com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult) {
                val gesture = result.gestures().firstOrNull()?.first()?.categoryName()
                if (gesture != null) {
                    recognizedGesture = gesture
                    val move = when (gesture) {
                        "Closed_Fist" -> 1 // Rock
                        "Victory" -> 2     // Scissors
                        "Open_Palm" -> 3   // Paper
                        else -> 0
                    }
                    if (move != 0) {
                        processMove(move)
                    }
                }
            }
        })
    }

    fun analyzeImage(imageProxy: ImageProxy) {
        if (isMoveBlocked) {
            imageProxy.close()
            return
        }
        try {
            val bitmapBuffer =
                createBitmap(imageProxy.width, imageProxy.height, Bitmap.Config.ARGB_8888)
            bitmapBuffer.copyPixelsFromBuffer(imageProxy.planes[0].buffer)

            val matrix = Matrix().apply {
                postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                postScale(-1f, 1f, imageProxy.width.toFloat(), imageProxy.height.toFloat())
            }

            val rotatedBitmap = Bitmap.createBitmap(
                bitmapBuffer, 0, 0, bitmapBuffer.width, bitmapBuffer.height, matrix, true
            )

            val mpImage = BitmapImageBuilder(rotatedBitmap).build()
            gestureRecognizerHelper.recognizeLiveStream(mpImage)
        } finally {
            imageProxy.close()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(previewView) {
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .setTargetRotation(previewView.display.rotation)
                .build()

            val imageAnalysis = ImageAnalysis.Builder()
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .setTargetRotation(previewView.display.rotation)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, ::analyzeImage)
                }

            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                cameraProvider.unbindAll()
                preview.surfaceProvider = previewView.surfaceProvider
                cameraProvider.bindToLifecycle(
                    lifecycleOwner, cameraSelector, preview, imageAnalysis
                )
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Surface(
        modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp)
        ) {
            Text(
                text = scoreText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            Text(
                text = statusText,
                fontSize = 16.sp,
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
                    .background(Color(0xFFEEEEEE))
                    .padding(8.dp)
            )
            /*Text(
                text = "Recognized gesture: $recognizedGesture",
                fontSize = 16.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )*/
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
                if (isMoveBlocked) {
                    Text(
                        text = "$countdown",
                        fontSize = 120.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { processMove(1) },
                    enabled = !isMoveBlocked,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.rock))
                }
                Button(
                    onClick = { processMove(3) },
                    enabled = !isMoveBlocked,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.paper))
                }
                Button(
                    onClick = { processMove(2) },
                    enabled = !isMoveBlocked,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.scissors))
                }
            }
        }
    }
}