package rock.paper.scissors

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {

    companion object {
        init {
            System.loadLibrary("janken-lib")
        }

        // C++ constants
        private const val N_VAL_1 = 2
        private const val N_VAL_2 = 5
        private const val STATE_SIZE_1 = 3 * N_VAL_1 + 1
        private const val STATE_SIZE_2 = 3 * N_VAL_2 + 1
        private const val TOTAL_STATE_SIZE = 7 + 16 + 31
        private const val TOTAL_WEIGHT_SIZE = 21 + 48 + 93
        private const val COUNTER_SIZE = 3
        private const val N_MODELS = 3
        private const val TOTAL_V_SIZE = COUNTER_SIZE * N_MODELS
    }

    // Game State Variables
    private val x = IntArray(TOTAL_STATE_SIZE)
    private val w = IntArray(TOTAL_WEIGHT_SIZE)
    private val v = IntArray(TOTAL_V_SIZE)
    private val fw = IntArray(COUNTER_SIZE)

    // UI State
    private var statusText by mutableStateOf("")
    private var scoreText by mutableStateOf("")

    external fun playRound(
        playerMove: Int, x: IntArray, w: IntArray, v: IntArray, fw: IntArray
    ): IntArray

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Initialize native state
        x[STATE_SIZE_1 - 1] = -1
        x[STATE_SIZE_1 + STATE_SIZE_2 - 1] = -1
        x[TOTAL_STATE_SIZE - 1] = -1

        // Initialize UI state
        statusText = getString(R.string.initial_status)
        updateScoreView()

        setContent {
            MaterialTheme {
                JankenGameScreen(
                    score = scoreText, status = statusText, onMoveSelected = ::processMove
                )
            }
        }
    }

    private fun processMove(playerMove: Int) {
        val results: IntArray = playRound(playerMove, x, w, v, fw)
        val resultCode = results[0]
        val machineMove = results[1]
        val pred = results[2]
        val playerHand = getHandName(playerMove)
        val machineHand = getHandName(machineMove)
        val predictionHand = getHandName(pred)

        val resultText = when (resultCode) {
            0 -> getString(R.string.you_won)
            1 -> getString(R.string.draw)
            else -> getString(R.string.machine_won)
        }

        statusText = """
            ${getString(R.string.status_line_1, playerHand, machineHand)}
            ${getString(R.string.status_line_2, predictionHand)}
            $resultText
            """.trimIndent()

        updateScoreView()
    }

    private fun getHandName(move: Int): String {
        return when (move) {
            1 -> getString(R.string.rock)
            2 -> getString(R.string.scissors)
            3 -> getString(R.string.paper)
            else -> ""
        }
    }

    private fun updateScoreView() {
        scoreText = getString(R.string.score, fw[0], fw[1], fw[2])
    }
}

@Composable
fun JankenGameScreen(score: String, status: String, onMoveSelected: (Int) -> Unit) {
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
                text = score,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            Text(
                text = status,
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
                    .background(Color(0xFFEEEEEE))
                    .padding(8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onMoveSelected(1)
                    }, modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.rock))
                }
                Button(
                    onClick = {
                        onMoveSelected(3)
                    }, modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.paper))
                }
                Button(
                    onClick = {
                        onMoveSelected(2)
                    }, modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.scissors))
                }
            }
        }
    }
}