package com.example.kanjiunlock

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Shows the quiz as a full-screen overlay window ("display over other apps").
 *
 * Android blocks apps from opening an activity out of the blue while in the background, even
 * with the overlay permission on some versions. Adding a window directly only needs the overlay
 * permission, so this works right after unlock. Must be called on the main thread.
 */
object OverlayPrompt {
    private var root: View? = null
    private var windowManager: WindowManager? = null
    private var owner: OverlayOwner? = null

    fun isShowing(): Boolean = root != null

    /** Returns true if the overlay is on screen, false if it could not be shown. */
    fun show(context: Context): Boolean {
        val app = context.applicationContext
        if (!Settings.canDrawOverlays(app)) return false

        val levels = Prefs.levels(app)
        val types = Prefs.types(app)
        val all = WordRepository.all(app)
        val words = all.filter { it.level in levels && it.type in types }
        if (words.isEmpty()) return false
        val vocabPool = all.filter { it.type == WordRepository.VOCAB }

        dismiss() // replace any prompt that is still showing from earlier

        val wm = app.getSystemService(WindowManager::class.java)
        val viewOwner = OverlayOwner()

        val frame = object : FrameLayout(app) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) dismiss()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        frame.setViewTreeLifecycleOwner(viewOwner)
        frame.setViewTreeSavedStateRegistryOwner(viewOwner)
        frame.addView(
            ComposeView(app).apply {
                setContent {
                    KanjiTheme {
                        PromptScreen(words = words, vocabPool = vocabPool, onClose = { dismiss() })
                    }
                }
            }
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        )

        return try {
            wm.addView(frame, params)
            root = frame
            windowManager = wm
            owner = viewOwner
            true
        } catch (e: Exception) {
            viewOwner.destroy()
            false
        }
    }

    fun dismiss() {
        val view = root ?: return
        root = null
        runCatching { windowManager?.removeView(view) }
        owner?.destroy()
        owner = null
    }
}

/** Minimal lifecycle + saved-state owner so Compose can run inside a plain window. */
private class OverlayOwner : SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    init {
        controller.performAttach()
        controller.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }
}
