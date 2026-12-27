package com.abord.keyboard

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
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
