package com.salon.tv

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.salon.tv.data.Store

/**
 * Google TV'de varsayılan ana ekranı değiştirmek çoğu cihazda mümkün değil.
 * Bu küçük erişilebilirlik hizmeti yalnızca HOME tuşunu dinler ve Salon'u açar.
 * Ekran içeriğini okumaz (canRetrieveWindowContent=false).
 */
class HomeKeyService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (!Store(this).homeKey) return false
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            )
        }
        return true
    }
}
