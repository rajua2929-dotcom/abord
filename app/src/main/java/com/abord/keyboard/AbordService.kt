package com.abord.keyboard

import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

class AbordService : InputMethodService() {
    private var width = 0

    override fun onCreateInputView(): View {
        val screen = resources.displayMetrics
        width = minOf(screen.widthPixels, screen.heightPixels)

        val panel = FrameLayout(this)
        val image = ImageView(this)
        image.setImageResource(R.drawable.panel)
        image.scaleType = ImageView.ScaleType.FIT_XY
        panel.addView(image, FrameLayout.LayoutParams(px(1251), px(800)))

        // ছবির ভেতরের জায়গা: বাম, উপর, চওড়া, উচ্চতা
        reply(panel, "হ্যাঁ ফ্রি আছি", 150, 180, 978, 120)
        reply(panel, "আজ একটু ব্যস্ত", 150, 342, 978, 122)
        reply(panel, "৫টার পর ফ্রি হব", 215, 505, 845, 123)

        // নিচের মাঝের বাটন: কিবোর্ড বদলানো
        val change = View(this)
        change.contentDescription = "Keyboard bodlan"
        change.setOnClickListener {
            val manager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            manager.showInputMethodPicker()
        }
        place(panel, change, 460, 665, 475, 120)

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)
        root.setPadding(0, 0, 0, (48 * screen.density).toInt())
        root.addView(panel, FrameLayout.LayoutParams(px(1251), px(800), Gravity.CENTER_HORIZONTAL))
        return root
    }

    private fun px(value: Int) = value * width / 1251

    private fun reply(panel: FrameLayout, message: String, x: Int, y: Int, w: Int, h: Int) {
        val view = TextView(this)
        view.text = message
        view.textSize = 14f
        view.setTextColor(Color.WHITE)
        view.gravity = Gravity.CENTER
        view.setOnClickListener {
            currentInputConnection?.commitText(message, 1)
        }
        place(panel, view, x, y, w, h)
    }

    private fun place(panel: FrameLayout, view: View, x: Int, y: Int, w: Int, h: Int) {
        val params = FrameLayout.LayoutParams(px(w), px(h))
        params.leftMargin = px(x)
        params.topMargin = px(y)
        panel.addView(view, params)
    }
}
