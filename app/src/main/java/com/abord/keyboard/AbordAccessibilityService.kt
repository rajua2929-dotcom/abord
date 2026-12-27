package com.abord.keyboard

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.util.Base64
import android.view.Display
import java.io.ByteArrayOutputStream
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AbordAccessibilityService : AccessibilityService() {
    companion object { var instance: AbordAccessibilityService? = null }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    // বাটন চাপলে একবার ছবি নেয়। ফোনে সেভ হয় না।
    fun screenshot(keyboardTop: Int, done: (String?) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) return done(null)
        runCatching {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    done(runCatching { encode(result, keyboardTop) }.getOrNull())
                }
                override fun onFailure(errorCode: Int) = done(null)
            })
        }.onFailure { done(null) }
    }

    // স্ট্যাটাস বার আর কিবোর্ড কেটে ছোট JPEG বানায়
    private fun encode(result: ScreenshotResult, keyboardTop: Int): String {
        val buffer = result.hardwareBuffer
        val full = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)!!
            .copy(Bitmap.Config.ARGB_8888, false)
        buffer.close()
        val top = full.height * 4 / 100
        val bottom = keyboardTop.coerceIn(top + 1, full.height)
        val chat = Bitmap.createBitmap(full, 0, top, full.width, bottom - top)
        val small = Bitmap.createScaledBitmap(chat, 720, chat.height * 720 / chat.width, true)
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    // শুধু Refresh চাপলে পড়ে। বাম পাশের বাবলকে incoming ধরা হয় (অনুমান)।
    fun incoming(): String {
        val root = rootInActiveWindow ?: return ""
        if (root.packageName == packageName) return ""
        val screen = resources.displayMetrics
        val found = mutableListOf<Pair<Int, String>>()
        val time = Regex("^[0-9০-৯: .]+([AaPp][Mm])?$")
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || node.isPassword || node.isEditable) return
            val text = node.text?.toString()?.trim().orEmpty()
            val box = Rect()
            node.getBoundsInScreen(box)
            if (node.isVisibleToUser && text.length > 1 && !time.matches(text) &&
                box.top > screen.heightPixels * 0.12 &&
                box.left < screen.widthPixels * 0.25 && box.right < screen.widthPixels * 0.92
            ) found.add(box.bottom to text)
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)
        return found.sortedBy { it.first }.takeLast(5).joinToString("\n") { it.second }
    }
}
