package com.abord.keyboard

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class AiSettingsActivity : Activity() {
    private val cyan = Color.parseColor("#38D5FF")
    private val purple = Color.parseColor("#D76BFF")
    private lateinit var status: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(stroke: Int, fill: String = "#14202E") = GradientDrawable().apply {
        setColor(Color.parseColor(fill))
        setStroke(dp(1), stroke)
        cornerRadius = dp(10).toFloat()
    }

    private fun LinearLayout.add(view: View, weight: Float = 0f) {
        val width = if (weight > 0) 0 else LinearLayout.LayoutParams.MATCH_PARENT
        addView(
            view,
            LinearLayout.LayoutParams(width, -2, weight).apply {
                setMargins(dp(3), dp(5), dp(3), dp(5))
            }
        )
    }

    private fun label(value: String, color: Int = Color.WHITE, size: Float = 14f) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun button(value: String, color: Int, action: () -> Unit) = label(value).apply {
        gravity = Gravity.CENTER
        minHeight = dp(48)
        background = box(color)
        setOnClickListener { action() }
    }

    private fun input(hintText: String, value: String) = EditText(this).apply {
        hint = hintText
        setText(value)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.GRAY)
        textSize = 14f
        setSingleLine()
        minHeight = dp(48)
        setPadding(dp(12), 0, dp(12), 0)
        background = box(Color.GRAY)
    }

    private fun row(views: List<View>) = LinearLayout(this).apply {
        views.forEach { add(it, 1f) }
    }

    private fun chips(
        options: List<String>,
        start: String,
        color: Int,
        pick: (String) -> Unit
    ): LinearLayout {
        val views = mutableListOf<TextView>()
        fun paint(selected: String) = views.forEach {
            val on = it.text.toString() == selected
            it.background = box(if (on) color else Color.GRAY, if (on) "#26415A" else "#14202E")
        }
        options.forEach { name ->
            views.add(button(name, color) { paint(name); pick(name) }.apply { textSize = 11f })
        }
        paint(start)
        return row(views)
    }

    private fun card(parent: LinearLayout, title: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(10), dp(10), dp(10), dp(10))
        background = box(cyan, "#101B28")
        add(label(title, cyan, 17f))
        parent.add(this)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = Ai.prefs(this)
        var provider = Ai.get(this, "provider", "Gemini")
        var mode = Ai.get(this, "mode", "ফ্রেন্ডলি")
        var gender = Ai.get(this, "gender", "Neutral")
        var fallback = Ai.get(this, "fallback", "Auto")
        var testing = false

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(24))
        }
        page.add(button("←  ABORD AI SETTINGS", cyan) { finish() })
        status = button("", cyan) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        page.add(status)

        val api = card(page, "API & CONNECTION")
        val base = input("Base URL (https://.../v1)", Ai.get(this, "base"))
        val model = input("Model", "")
        val key = input("API Key", "").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val led = label("")
        fun light(ok: Boolean, message: String = if (ok) "API VALIDATED" else "NOT VALIDATED") {
            led.text = "● $message"
            led.setTextColor(Color.parseColor(if (ok) "#00E676" else "#FF3B5C"))
        }
        fun load() {
            base.visibility = if (provider == "Custom") View.VISIBLE else View.GONE
            model.setText(
                Ai.get(
                    this,
                    "model_$provider",
                    Ai.providers.getValue(provider).models.firstOrNull() ?: ""
                )
            )
            key.setText(Ai.get(this, "key_$provider"))
            light(prefs.getBoolean("ok_$provider", false))
        }
        api.add(chips(Ai.providers.keys.toList(), provider, cyan) { provider = it; load() })
        api.add(base)
        api.add(model)
        api.add(button("Model ▾", Color.GRAY) {
            val menu = PopupMenu(this, model)
            Ai.providers.getValue(provider).models.forEach { menu.menu.add(it) }
            menu.setOnMenuItemClickListener { model.setText(it.title); true }
            menu.show()
        })
        api.add(key)
        api.add(button("Show / Hide", Color.GRAY) {
            key.transformationMethod = if (key.transformationMethod == null)
                PasswordTransformationMethod.getInstance() else null
        })
        api.add(led)
        load()
        key.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = light(false)
        })
        val testBtn = button("TEST & SAVE", cyan) {
            if (testing) return@button
            val name = provider
            val secret = key.text.toString().trim()
            val chosen = model.text.toString().trim()
            val url = if (name == "Custom") base.text.toString().trim() else Ai.providers.getValue(name).base
            if (secret.isEmpty() || chosen.isEmpty()) {
                light(false, "Key / Model required")
            } else {
                testing = true
                light(false, "Testing…")
                Thread {
                    val result = runCatching { Ai.chat(url, secret, chosen, "Reply with OK.", "Test") }
                    runOnUiThread {
                        testing = false
                        val edit = prefs.edit().putBoolean("ok_$name", result.isSuccess)
                        if (result.isSuccess) {
                            edit.putString("provider", name)
                                .putString("key_$name", secret)
                                .putString("model_$name", chosen)
                            if (name == "Custom") edit.putString("base", url)
                        }
                        edit.apply()
                        if (name == provider) {
                            light(
                                result.isSuccess,
                                if (result.isSuccess) {
                                    "API VALIDATED"
                                } else {
                                    val err = result.exceptionOrNull()
                                    if (err?.javaClass?.simpleName == "Exception") {
                                        err.message ?: "Failed"
                                    } else {
                                        "Failed: ${err?.javaClass?.simpleName ?: "Error"}"
                                    }
                                }
                            )
                        }
                    }
                }.start()
            }
        }
        api.add(
            row(
                listOf(
                    testBtn,
                    button("CLEAR", purple) {
                        prefs.edit().remove("key_$provider").remove("ok_$provider").apply()
                        key.setText("")
                    }
                )
            )
        )

        val reply = card(page, "AI REPLY MODE")
        reply.add(chips(listOf("প্রেমিক / প্রেমিকা", "ফ্রেন্ডলি", "অফিশিয়াল"), mode, purple) { mode = it })
        reply.add(label("Gender"))
        reply.add(chips(listOf("Male", "Female", "Neutral"), gender, cyan) { gender = it })

        val lang = card(page, "AUTO LANGUAGE & SCREEN CONTEXT")
        val auto = Switch(this).apply {
            text = "Auto-detect SMS Language"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("auto", true)
        }
        lang.add(auto)
        lang.add(label("Fallback Language"))
        lang.add(chips(listOf("Auto", "Bangla", "English"), fallback, cyan) { fallback = it })

        page.add(button("SAVE PREFERENCES", purple) {
            prefs.edit()
                .putString("provider", provider)
                .putString("mode", mode)
                .putString("gender", gender)
                .putString("fallback", fallback)
                .putBoolean("auto", auto.isChecked)
                .apply()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        })

        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(Color.parseColor("#0A0F18"))
            addView(page)
        })
    }

    override fun onResume() {
        super.onResume()
        val on = AbordAccessibilityService.instance != null
        status.text = "● SCREEN READ: ${if (on) "ON" else "OFF"}"
        status.setTextColor(Color.parseColor(if (on) "#00E676" else "#FF3B5C"))
    }
}
