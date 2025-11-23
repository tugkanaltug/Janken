package rock.paper.scissors

import android.content.Context
import android.os.SystemClock
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult

class GestureRecognizerHelper(
    val context: Context, val listener: GestureListener
) {
    private var gestureRecognizer: GestureRecognizer? = null

    init {
        setupGestureRecognizer()
    }

    private fun setupGestureRecognizer() {
        try {
            val baseOptions = BaseOptions.builder().setDelegate(Delegate.CPU)
                .setModelAssetPath("gesture_recognizer.task").build()
            val options = GestureRecognizer.GestureRecognizerOptions.builder()//
                .setBaseOptions(baseOptions)//
                .setMinHandDetectionConfidence(0.5f)//
                .setMinTrackingConfidence(0.5f)//
                .setMinHandPresenceConfidence(0.5f)//
                .setNumHands(1)//
                .setRunningMode(RunningMode.LIVE_STREAM)//
                .setResultListener(::onResults)//
                .setErrorListener(::onError).build()
            gestureRecognizer = GestureRecognizer.createFromOptions(context, options)
        } catch (ex: Exception) {
            ex.printStackTrace()
            listener.onError("Gesture recognizer failed to initialize. See error logs for details")
        }
    }

    fun recognizeLiveStream(mpImage: MPImage) {
        gestureRecognizer?.recognizeAsync(mpImage, SystemClock.uptimeMillis())
    }

    private fun onResults(result: GestureRecognizerResult, input: MPImage) {
        listener.onResults(result)
    }

    private fun onError(error: Exception) {
        listener.onError(error.message ?: "Unknown error")
    }

    interface GestureListener {
        fun onError(error: String)
        fun onResults(result: GestureRecognizerResult)
    }
}
