// DECK — criado por Dhionathan Ribeiro. © 2026 Dhionathan Ribeiro. Gratuito e de código aberto; PROIBIDA A VENDA (veja LICENSE).
// Feito para ajudar as pessoas a ter uma internet e um computador melhores. O autor não autoriza a venda em nenhum momento.
package com.dhionathan.deck

import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.dhionathan.deck.ui.DeckApp

class MainActivity : ComponentActivity() {
    private val vm: DeckViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        immersive()
        setContent {
            val dim by vm.dim.collectAsState()
            val eco by vm.eco.collectAsState()
            LaunchedEffect(eco) { refreshRate(if (eco) 60f else 0f) }
            val resting by vm.resting.collectAsState()
            LaunchedEffect(dim, resting) {
                window.attributes = window.attributes.apply {
                    screenBrightness = when {
                        dim -> 0.05f
                        resting -> 0.12f // relógio: brilho baixo
                        else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                }
            }
            DeckApp(vm)
        }
    }

    // Todo toque passa por aqui e reinicia a contagem do modo descanso.
    // Com o relógio na tela, quem decide é ele: toque acorda, deslizar troca o estilo.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && !vm.resting.value) vm.wake()
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() { super.onResume(); immersive(); vm.onResume() }
    override fun onStart() { super.onStart(); vm.onStart() }
    override fun onStop() { super.onStop(); vm.onStop() }

    /**
     * A tela do celular pode rodar a 120 Hz; a 60 Hz gasta bem menos e o deck continua suave.
     * 0 = deixa o sistema decidir.
     */
    private fun refreshRate(hz: Float) {
        @Suppress("DEPRECATION")
        val d = if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay
        val cur = d?.mode
        val mode = if (hz <= 0f || cur == null) null else d.supportedModes
            .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .minByOrNull { kotlin.math.abs(it.refreshRate - hz) }
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = mode?.modeId ?: 0
            preferredRefreshRate = if (mode != null) mode.refreshRate else 0f
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    private fun immersive() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
