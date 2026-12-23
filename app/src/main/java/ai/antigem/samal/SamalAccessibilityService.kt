package ai.antigem.samal

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Merged Buddy Device Control Bridge inside AntiGem (SAMAL Cortex):
 * Inspects live UI tree, taps coordinates or matching text, swipes, types text, and runs global actions.
 */
class SamalAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile private var instance: SamalAccessibilityService? = null
        @Volatile var lastPackage: String = ""
            private set

        fun get(): SamalAccessibilityService? = instance
        fun isConnected(): Boolean = instance != null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.packageName?.toString()?.let { lastPackage = it }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun isPaused(): Boolean =
        applicationContext.getSharedPreferences("samal_hub", Context.MODE_PRIVATE)
            .getBoolean("automation_paused", false)

    fun readScreenTree(): String {
        val root = rootInActiveWindow ?: return "(No active window)"
        val sb = StringBuilder()
        sb.append("Package: ").append(root.packageName).append('\n')
        var count = 0
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || count > 140) return
            val t = node.text
            val cd = node.contentDescription
            val useful = !t.isNullOrEmpty() || !cd.isNullOrEmpty() ||
                node.isClickable || node.isEditable || node.isScrollable
            if (useful) {
                count++
                val r = Rect()
                node.getBoundsInScreen(r)
                val cls = node.className?.toString()?.substringAfterLast('.') ?: ""
                sb.append("#").append(count).append(" [").append(cls).append("]")
                if (!t.isNullOrEmpty()) sb.append(" \"").append(t).append("\"")
                if (!cd.isNullOrEmpty()) sb.append(" (desc: ").append(cd).append(")")
                if (node.isClickable) sb.append(" {click}")
                if (node.isEditable) sb.append(" {edit}")
                if (node.isScrollable) sb.append(" {scroll}")
                sb.append(" @(").append(r.centerX()).append(',').append(r.centerY()).append(")\n")
            }
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)
        return sb.toString()
    }

    fun tapAt(x: Float, y: Float): Boolean {
        if (isPaused() || Build.VERSION.SDK_INT < 24) return false
        val p = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(p, 0, 60)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 350L): Boolean {
        if (isPaused() || Build.VERSION.SDK_INT < 24) return false
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val stroke = GestureDescription.StrokeDescription(p, 0, durationMs.coerceIn(80L, 2500L))
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun tapByText(query: String): Boolean {
        if (isPaused() || query.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val q = query.trim().lowercase()
        fun find(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (n == null) return null
            if (n.text?.toString()?.lowercase()?.contains(q) == true ||
                n.contentDescription?.toString()?.lowercase()?.contains(q) == true) return n
            for (i in 0 until n.childCount) find(n.getChild(i))?.let { return it }
            return null
        }
        val match = find(root) ?: return false
        var target: AccessibilityNodeInfo? = match
        while (target != null && !target.isClickable) target = target.parent
        if (target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        val r = Rect()
        match.getBoundsInScreen(r)
        return tapAt(r.centerX().toFloat(), r.centerY().toFloat())
    }

    fun typeText(text: String): Boolean {
        if (isPaused()) return false
        val root = rootInActiveWindow ?: return false
        fun findEditable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (n == null) return null
            if (n.isEditable) return n
            for (i in 0 until n.childCount) findEditable(n.getChild(i))?.let { return it }
            return null
        }
        val edit = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
            ?: findEditable(root) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun runGlobal(action: String): Boolean {
        if (isPaused()) return false
        return when (action.trim().lowercase()) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            else -> false
        }
    }
}
