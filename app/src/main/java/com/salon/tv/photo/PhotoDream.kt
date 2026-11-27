package com.salon.tv.photo

import android.service.dreams.DreamService

/** Sistem ekran koruyucusu: "Salon fotoğrafları". */
class PhotoDream : DreamService() {
    private var view: PhotoShowView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        view = PhotoShowView(this).also { setContentView(it) }
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        view?.start()
    }

    override fun onDreamingStopped() {
        view?.stop()
        super.onDreamingStopped()
    }
}
