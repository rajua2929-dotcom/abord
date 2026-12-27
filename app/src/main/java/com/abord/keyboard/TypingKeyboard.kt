package com.abord.keyboard

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

// keys.jpg (1251x800)-এর উপর টাইপিং কিবোর্ড
class TypingKeyboard(
    private val service: InputMethodService,
    private val width: Int,
    private val openAi: () -> Unit,
    private val openSettings: () -> Unit
) {
    private val letters = "q w e r t y u i o p a s d f g h j k l ? z x c v b n m".split(" ")
    private val numbers = "1 2 3 4 5 6 7 8 9 0 @ # ৳ _ & - + ( ) / * \" ' : ; ! %".split(" ")
    private val emojis = ("😀 😂 🤣 😊 😍 🥰 😘 😎 🤔 😅 😢 😭 😡 🥺 😴 🙄 😇 🤗 " +
        "😉 🙂 ❤️ 👍 🙏 🔥 🎉 💔 👋").split(" ")
    private var page = letters
    private var shift = 0 // 0 বন্ধ, 1 একবার, 2 caps lock
    private val cells = mutableListOf<TextView>()
    private lateinit var numberKey: TextView
    private lateinit var shiftKey: TextView
    val view = FrameLayout(service)

    init {
        val image = ImageView(service)
        image.setImageResource(R.drawable.keys)
        image.scaleType = ImageView.ScaleType.FIT_XY
        view.addView(image, FrameLayout.LayoutParams(px(1251), px(800)))

        for (i in 0..9) cell(18 + i * 125, 172, 123, 140)
        for (i in 0..9) cell(18 + i * 125, 332, 123, 146)
        for (i in 0..6) cell(204 + i * 125, 497, 124, 145)

        key("AI", 0, 0, 155, 165) { openAi() }
        key("⚙", 1096, 0, 155, 165) { openSettings() }
        shiftKey = key("", 18, 497, 180, 145) {
            shift = (shift + 1) % 3
            refresh()
        }
        deleteKey(key("⌫", 1085, 497, 160, 145) {})
        key("🌐", 18, 650, 180, 145) {
            (service.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                as InputMethodManager).showInputMethodPicker()
        }
        numberKey = key("123", 206, 650, 124, 145) {
            page = if (page == letters) numbers else letters
            refresh()
        }
        key("😊", 331, 650, 124, 145) {
            page = if (page == emojis) letters else emojis
            refresh()
        }
        key("", 455, 650, 490, 145) { type(" ") }
        val dot = key(".", 950, 650, 130, 145) { type(".") }
        dot.setOnLongClickListener { type(","); true }
        key("⏎", 1085, 650, 160, 145) { service.sendKeyChar('\n') }
        refresh()
    }

    private fun px(value: Int) = value * width / 1251

    private fun type(text: String) {
        service.currentInputConnection?.commitText(text, 1)
    }

    private fun cell(x: Int, y: Int, w: Int, h: Int) {
        val index = cells.size
        cells.add(key("", x, y, w, h) {
            val value = page[index]
            type(if (page == letters && shift > 0) value.uppercase() else value)
            if (shift == 1) {
                shift = 0
                refresh()
            }
        })
    }

    private fun key(label: String, x: Int, y: Int, w: Int, h: Int, action: () -> Unit): TextView {
        val key = TextView(service)
        key.text = label
        key.textSize = 18f
        key.setTextColor(Color.WHITE)
        key.gravity = android.view.Gravity.CENTER
        key.includeFontPadding = false
        key.background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), ColorDrawable(0x5538D5FF))
        }
        key.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
        val params = FrameLayout.LayoutParams(px(w), px(h))
        params.leftMargin = px(x)
        params.topMargin = px(y)
        view.addView(key, params)
        return key
    }

    // চেপে ধরে রাখলে একটানা মোছে
    private fun deleteKey(key: View) {
        val handler = Handler(Looper.getMainLooper())
        val repeat = object : Runnable {
            override fun run() {
                service.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                handler.postDelayed(this, 60)
            }
        }
        key.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    service.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                    handler.postDelayed(repeat, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    handler.removeCallbacks(repeat)
                }
            }
            true
        }
    }

    private fun refresh() {
        cells.forEachIndexed { i, cell ->
            cell.text = if (page == letters && shift > 0) page[i].uppercase() else page[i]
        }
        numberKey.text = if (page == letters) "123" else "ABC"
        shiftKey.text = if (shift == 2) "CAPS" else ""
        if (shift == 1) shiftKey.text = "●"
    }
}
