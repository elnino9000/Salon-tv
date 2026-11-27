package com.salon.tv.photo

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent

/** Salon ana ekranında kumandaya bir süre dokunulmayınca açılan gösteri; herhangi bir tuş kapatır. */
class PhotoShowActivity : Activity() {
    private lateinit var view: PhotoShowView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        view = PhotoShowView(this)
        setContentView(view)
    }

    override fun onStart() { super.onStart(); view.start() }
    override fun onStop() { view.stop(); super.onStop(); finish() }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP) finish()
        return true
    }
}
