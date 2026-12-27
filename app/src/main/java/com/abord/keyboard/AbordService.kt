package com.abord.keyboard

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

class AbordService : InputMethodService() {
    private var width = 0
    private val replyViews = mutableListOf<TextView>()
    private var page = 0
    private var request = 0
    private var loading = false
    private lateinit var typingView: View
    private lateinit var keys: View

    // পরে AI যোগ হলে এই অংশ থেকেই নতুন ৩টা সাজেশন আসবে
    private val presets = listOf(
        listOf("হ্যাঁ ফ্রি আছি", "আজ একটু ব্যস্ত", "৫টার পর ফ্রি হব"),
        listOf("ঠিক আছে", "একটু পরে জানাচ্ছি", "কাল কথা বলি?"),
        listOf("দারুণ!", "আচ্ছা, বুঝেছি", "কী প্ল্যান বল")
    )

    override fun onCreateInputView(): View {
        val screen = resources.displayMetrics
        width = minOf(screen.widthPixels, screen.heightPixels)
        replyViews.clear()

        val panel = FrameLayout(this)
        keys = panel
        val image = ImageView(this)
        image.setImageResource(R.drawable.panel)
        image.scaleType = ImageView.ScaleType.FIT_XY
        panel.addView(image, FrameLayout.LayoutParams(px(1251), px(800)))

        // বার: x, y, w, h
        replyBar(panel, 1, "#38D5FF", 150, 180, 978, 120)
        replyBar(panel, 2, "#D76BFF", 150, 342, 978, 122)
        replyBar(panel, 3, "#38D5FF", 215, 505, 845, 123)
        showSuggestions(presets[page])

        // বাম কোণা: কিবোর্ড বদলানো
        iconButton(panel, R.drawable.ic_switch, "কিবোর্ড বদলান", 0, 645, 200, 155) {
            val manager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            manager.showInputMethodPicker()
        }
        // ডান কোণা: নতুন সাজেশন
        iconButton(panel, R.drawable.ic_refresh, "নতুন সাজেশন", 1051, 645, 200, 155) {
            generate()
        }
        // উপরের ডান কোণা: Settings
        iconButton(panel, R.drawable.ic_settings, "Settings", 1096, 0, 155, 165) {
            startActivity(Intent(this, AiSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        // নিচের মাঝখান (স্পেস বারের জায়গা): স্ক্রিনশট থেকে রিপ্লাই
        val shot = View(this)
        shot.contentDescription = "স্ক্রিনশট থেকে রিপ্লাই"
        shot.setOnClickListener { shoot() }
        place(panel, shot, 460, 665, 475, 120)

        // উপরের বাম কোণা: টাইপিং কিবোর্ড
        val typing = TypingKeyboard(this, width, {
            showTyping(false)
        }, {
            startActivity(Intent(this, AiSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }).view
        val open = TextView(this)
        open.text = "ABC"
        open.textSize = 14f
        open.setTextColor(Color.WHITE)
        open.gravity = Gravity.CENTER
        open.setOnClickListener { showTyping(true) }
        place(panel, open, 0, 0, 155, 165)
        typingView = typing

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)
        root.setPadding(0, 0, 0, (48 * screen.density).toInt())
        root.addView(panel, FrameLayout.LayoutParams(px(1251), px(800), Gravity.CENTER_HORIZONTAL))
        root.addView(typing, FrameLayout.LayoutParams(px(1251), px(800), Gravity.CENTER_HORIZONTAL))
        showTyping(false)
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!restarting) {
            request++
            loading = false
            showSuggestions(presets[page])
        }
    }

    private fun generate() {
        if (loading) return
        val screen = AbordAccessibilityService.instance?.incoming()
        if (screen.isNullOrBlank()) {
            fallback(if (screen == null) "Screen Read OFF" else "মেসেজ পাওয়া যায়নি")
            return
        }
        ask(begin(), screen, null)
    }

    private fun showTyping(show: Boolean) {
        typingView.visibility = if (show) View.VISIBLE else View.GONE
        keys.visibility = if (show) View.GONE else View.VISIBLE
    }

    private fun shoot() {
        if (loading) return
        if (!Ai.prefs(this).getBoolean("shot", false)) {
            Toast.makeText(this, "Settings-এ Screenshot Reply অন করুন", Toast.LENGTH_SHORT).show()
            return
        }
        val service = AbordAccessibilityService.instance
        if (service == null) {
            fallback("Screen Read OFF")
            return
        }
        val place = IntArray(2)
        keys.getLocationOnScreen(place)
        val id = begin()
        service.screenshot(place[1]) { image ->
            if (id != request) return@screenshot
            if (image == null) {
                loading = false
                fallback("Screenshot নেওয়া যায়নি (Android 11+ লাগবে)")
            } else ask(id, "Reply to the latest incoming message in this screenshot.", image)
        }
    }

    private fun begin(): Int {
        loading = true
        showSuggestions(listOf("…", "…", "…"))
        return ++request
    }

    private fun ask(id: Int, screen: String, image: String?) {
        Thread {
            val result = runCatching { Ai.suggest(applicationContext, screen, image) }
            Handler(Looper.getMainLooper()).post {
                if (id == request) {
                    loading = false
                    result.onSuccess { showSuggestions(it) }
                        .onFailure { fallback("AI পাওয়া যায়নি: ${it.message}") }
                }
            }
        }.start()
    }

    private fun fallback(reason: String) {
        page = (page + 1) % presets.size
        showSuggestions(presets[page])
        Toast.makeText(this, reason, Toast.LENGTH_SHORT).show()
    }

    private fun showSuggestions(list: List<String>) {
        replyViews.zip(list).forEach { (view, message) -> view.text = message }
    }

    private fun px(value: Int) = value * width / 1251

    private fun replyBar(panel: FrameLayout, number: Int, color: String,
                         x: Int, y: Int, w: Int, h: Int) {
        val text = TextView(this)
        text.textSize = 12f
        text.setTextColor(Color.WHITE)
        text.gravity = Gravity.CENTER
        text.maxLines = 2
        text.ellipsize = TextUtils.TruncateAt.END
        text.includeFontPadding = false
        text.setPadding(px(170), 0, px(170), 0)
        text.setOnClickListener {
            if (!loading) currentInputConnection?.commitText(text.text, 1)
        }
        place(panel, text, x, y, w, h)
        replyViews.add(text)

        val badge = TextView(this)
        badge.text = number.toString()
        badge.textSize = 10f
        badge.setTextColor(Color.parseColor(color))
        badge.gravity = Gravity.CENTER
        badge.includeFontPadding = false
        badge.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#CC0B1020"))
            setStroke(px(5), Color.parseColor(color))
        }
        place(panel, badge, x + 90, y + (h - 64) / 2, 64, 64)
    }

    private fun iconButton(panel: FrameLayout, icon: Int, label: String,
                           x: Int, y: Int, w: Int, h: Int, action: () -> Unit) {
        val button = ImageView(this)
        button.setImageResource(icon)
        button.contentDescription = label
        button.scaleType = ImageView.ScaleType.FIT_CENTER
        button.setPadding(px(40), px(20), px(40), px(10))
        button.setOnClickListener { action() }
        place(panel, button, x, y, w, h)
    }

    private fun place(panel: FrameLayout, view: View, x: Int, y: Int, w: Int, h: Int) {
        val params = FrameLayout.LayoutParams(px(w), px(h))
        params.leftMargin = px(x)
        params.topMargin = px(y)
        panel.addView(view, params)
    }
}
