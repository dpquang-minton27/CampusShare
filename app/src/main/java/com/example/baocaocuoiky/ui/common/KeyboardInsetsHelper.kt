package com.example.baocaocuoiky.ui.common

import android.graphics.Rect
import android.view.View
import android.view.Window
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * Insets handler shared by Activities that do not already manage the IME.
 * With a ScrollView, the bottom inset lets focused fields scroll above the
 * keyboard. With a fixed bottom button, it keeps the button above the IME.
 */
object KeyboardInsetsHelper {
    fun apply(
        window: Window,
        root: View,
        onImeVisibilityChanged: (Boolean) -> Unit = {}
    ) {
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val left = root.paddingLeft
        val top = root.paddingTop
        val right = root.paddingRight
        val bottom = root.paddingBottom
        var wasImeVisible = false

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())

            view.updatePadding(
                left = left + bars.left,
                top = top + bars.top,
                right = right + bars.right,
                bottom = bottom + maxOf(bars.bottom, ime.bottom)
            )
            onImeVisibilityChanged(imeVisible)

            // Request a one-time scroll after the viewport shrinks.
            if (imeVisible && !wasImeVisible) {
                view.post {
                    val focused = view.findFocus()
                    if (focused != null && focused !== view && focused.hasFocus()) {
                        focused.requestRectangleOnScreen(
                            Rect(0, 0, focused.width, focused.height), false
                        )
                    }
                }
            }
            wasImeVisible = imeVisible
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }
}
