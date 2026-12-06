package com.qionevale.seagullthinking.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qionevale.seagullthinking.overlay.OverlayController

/**
 * 从悬浮窗点进来的分析页。
 *
 * 它和 App 内的分析页是同一个 [AnalysisScreen]，草稿也共享：
 * 在 App 里写了一半，切出去看广告，再点悬浮窗回来，接着原来的位置填。
 */
class OverlayAnalysisActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            SeagullTheme(settings) {
                AnalysisScreen(
                    vm = vm,
                    fromOverlay = true,
                    onClose = { finish() },
                    onSaved = {
                        OverlayController.stop(this)
                        Toast.makeText(this, "已存入「记录」", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                )
            }
        }    }
}
