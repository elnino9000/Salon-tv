package com.salon.tv.homekey

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Google TV'de varsayılan ana ekranı değiştirmek çoğu cihazda mümkün değil.
 * Bu küçük erişilebilirlik hizmeti yalnızca HOME tuşunu dinler ve Salon'u açar.
 * Ekran içeriğini okumaz (canRetrieveWindowContent=false).
 * Salon kurulu değilse hiçbir şey yapmaz; HOME her zamanki gibi çalışır.
 */
class HomeKeyService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    private fun salonIntent(): Intent? =
        Intent(Intent.ACTION_MAIN)
            .setClassName(SALON, "$SALON.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            .takeIf { it.resolveActivity(packageManager) != null }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        val intent = salonIntent() ?: return false
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
            runCatching { startActivity(intent) }
        }
        return true
    }

    private companion object {
        const val SALON = "com.salon.tv"
    }
}
