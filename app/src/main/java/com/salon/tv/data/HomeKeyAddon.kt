package com.salon.tv.data

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/** Ayrı paket olarak (ADB ile) kurulan HOME tuşu eklentisinin durumu. */
object HomeKeyAddon {
    const val PKG = "com.salon.tv.homekey"
    private val SERVICE = ComponentName(PKG, "$PKG.HomeKeyService")

    enum class State { NOT_INSTALLED, OFF, ON }

    fun state(ctx: Context): State {
        val installed = runCatching { ctx.packageManager.getPackageInfo(PKG, 0); true }.getOrDefault(false)
        if (!installed) return State.NOT_INSTALLED
        val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return if (list.split(':').any { ComponentName.unflattenFromString(it) == SERVICE }) State.ON else State.OFF
    }
}
