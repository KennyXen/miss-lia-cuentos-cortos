package continental.valdez.miss_lia_v0

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import continental.valdez.miss_lia_v0.data.story.CuentoInferenceManager
import continental.valdez.miss_lia_v0.ui.navigation.AppNavHost
import continental.valdez.miss_lia_v0.ui.theme.BackgroundTop
import continental.valdez.miss_lia_v0.ui.theme.MissLiaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MissLiaTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = BackgroundTop) {
                    AppNavHost()
                }
            }
        }

        if (BuildConfig.DEBUG && intent.getBooleanExtra(EXTRA_SELF_TEST, false)) {
            runInferenceSelfTest()
        }
    }

    /**
     * Temporary verification hook. Launch with
     * `adb shell am start -n continental.valdez.miss_lia_v0/.MainActivity --ez litertlm_selftest true`
     * and watch Logcat for the `CuentoInferenceManager` tag.
     */
    private fun runInferenceSelfTest() {
        lifecycleScope.launch {
            val manager = CuentoInferenceManager(
                context = applicationContext,
                maxOutputTokens = CuentoInferenceManager.SELF_TEST_MAX_OUTPUT_TOKENS,
            )
            try {
                if (manager.initialize()) manager.runSelfTest()
            } finally {
                manager.release()
            }
        }
    }

    private companion object {
        const val EXTRA_SELF_TEST = "litertlm_selftest"
    }
}
