package com.massi.testamolla

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager

/** Schermo intero o barra in alto: lo sceglie chi usa l'app nelle Opzioni. Lo stesso file in ogni app, cambia solo il package. */
object Pieno {
    fun acceso(a: Activity) = a.getSharedPreferences("schermo", 0).getBoolean("intero", false)
    fun metti(a: Activity, si: Boolean) { a.getSharedPreferences("schermo", 0).edit().putBoolean("intero", si).apply(); applica(a, true) }
    /** Da chiamare quando la finestra torna davanti: Android rimette le barre dopo la tastiera e le finestrelle. */
    @Suppress("DEPRECATION") fun applica(a: Activity, anche: Boolean = false) { val si = acceso(a); if (!si && !anche) return; val w = a.window
        if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (Build.VERSION.SDK_INT >= 30) w.insetsController?.let { if (si) { it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; it.hide(WindowInsets.Type.systemBars()) } else it.show(WindowInsets.Type.systemBars()) }
        else { val f = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION; val d = w.decorView; d.systemUiVisibility = if (si) d.systemUiVisibility or f else d.systemUiVisibility and f.inv() }
        w.decorView.requestApplyInsets() }
}
