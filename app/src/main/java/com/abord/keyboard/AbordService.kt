package com.abord.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout

class AbordService : InputMethodService() {
    override fun onCreateInputView(): View {
        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(32, 32, 32, 96)

        val hello = Button(this)
        hello.text = "Hello likhun"
        hello.setOnClickListener {
            currentInputConnection?.commitText("Hello from Abord", 1)
        }

        val change = Button(this)
        change.text = "Keyboard bodlan"
        change.setOnClickListener {
            val manager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            manager.showInputMethodPicker()
        }

        panel.addView(hello)
        panel.addView(change)
        return panel
    }
}
