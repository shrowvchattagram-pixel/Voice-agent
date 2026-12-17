package com.example.voiceagent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AgentService : AccessibilityService() {

    companion object {
        var instance: AgentService? = null

        // এই অ্যাপগুলোতে এজেন্ট কখনো কাজ করবে না। আরও নাম এখানে যোগ করা যায়।
        val BLOCKED = listOf(
            "com.bKash.customerapp",
            "com.konasl.nagad",
            "com.dutchbanglabank.rocket",
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user"
        )
    }

    private var currentPackage: String = ""

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.packageName?.toString()?.let { currentPackage = it }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun isBlocked(): Boolean {
        val pkg = currentPackage.lowercase()
        return BLOCKED.any { it.lowercase() == pkg } ||
            pkg.contains("bank") || pkg.contains("wallet") || pkg.contains("pay")
    }

    // প্যাকেজের নাম দিয়ে অ্যাপ খোলা
    fun openApp(packageName: String): Boolean {
        if (BLOCKED.contains(packageName)) return false
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return true
    }

    // স্ক্রিনে যে লেখাটা আছে সেটাতে ট্যাপ করা
    fun tapByText(text: String): Boolean {
        if (isBlocked()) return false
        val root = rootInActiveWindow ?: return false
        val nodes = root.findAccessibilityNodeInfosByText(text)
        for (node in nodes) {
            var target: AccessibilityNodeInfo? = node
            while (target != null && !target.isClickable) target = target.parent
            if (target != null) {
                return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
        return false
    }

    // স্ক্রিনের একটা বিন্দুতে ট্যাপ করা
    fun tapAt(x: Float, y: Float): Boolean {
        if (isBlocked()) return false
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    // ফোকাস করা বক্সে লেখা টাইপ করা
    fun typeText(text: String): Boolean {
        if (isBlocked()) return false
        val root = rootInActiveWindow ?: return false
        val field = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text
            )
        }
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun scroll(down: Boolean): Boolean {
        if (isBlocked()) return false
        val root = rootInActiveWindow ?: return false
        val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                     else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return findScrollable(root)?.performAction(action) ?: false
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findScrollable(child)?.let { return it }
        }
        return null
    }

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    // স্ক্রিনের লেখা পড়া, যাতে Claude পরের ধাপ ঠিক করতে পারে
    fun readScreen(): String {
        val root = rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo) {
            n.text?.let { if (it.isNotBlank()) sb.append(it).append(" | ") }
            for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it) }
        }
        walk(root)
        return sb.toString().take(3000)
    }
}
