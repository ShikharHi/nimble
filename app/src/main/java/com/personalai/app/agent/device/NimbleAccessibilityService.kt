package com.personalai.app.agent.device

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Optional user-enabled bridge for on-screen actions.
 * It is inert until the user explicitly enables Nimble in Android Accessibility settings.
 */
class NimbleAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) { /* read on demand */ }
    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun snapshot(maxNodes: Int = 60): String {
        val root = rootInActiveWindow ?: return "No active app window is available."
        val lines = mutableListOf<String>()
        var nextIndex = 0
        fun visit(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || lines.size >= maxNodes) return
            val index = nextIndex++
            val label = listOf(node.text?.toString(), node.contentDescription?.toString())
                .filterNot { it.isNullOrBlank() }.distinct().joinToString(" | ")
            val bounds = Rect().also(node::getBoundsInScreen)
            lines += "#$index depth=$depth class=${node.className} clickable=${node.isClickable} editable=${node.isEditable} bounds=${bounds.flattenToString()} label=${label.take(180)}"
            for (i in 0 until node.childCount) visit(node.getChild(i), depth + 1)
        }
        visit(root, 0)
        return "Foreground package: ${root.packageName}\n" + lines.joinToString("\n")
    }

    fun clickNode(index: Int): String {
        val node = findNode(index) ?: return "Element #$index was not found. Take a fresh UI snapshot."
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) target = target.parent
        val success = target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        return if (success) "Tapped element #$index." else "Element #$index is not clickable."
    }

    fun setNodeText(index: Int, text: String): String {
        require(text.length <= 8000) { "Text is too long." }
        val node = findNode(index) ?: return "Element #$index was not found. Take a fresh UI snapshot."
        if (!node.isEditable) return "Element #$index is not an editable field."
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        val success = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (success) "Entered text in element #$index." else "Android rejected text entry for element #$index."
    }

    fun scroll(direction: String): String {
        val root = rootInActiveWindow ?: return "No active app window is available."
        val action = when (direction) {
            "forward" -> AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            "backward" -> AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            else -> return "Direction must be forward or backward."
        }
        fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.isScrollable && node.performAction(action)) return node
            for (i in 0 until node.childCount) findScrollable(node.getChild(i))?.let { return it }
            return null
        }
        return if (findScrollable(root) != null) "Scrolled $direction." else "No scrollable element accepted the action."
    }

    fun launch(packageName: String): String {
        require(packageName.matches(Regex("[A-Za-z0-9_.]{3,255}"))) { "Invalid Android package name." }
        val intent: Intent = packageManager.getLaunchIntentForPackage(packageName)
            ?: return "No launchable app found for package $packageName."
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        return "Opened app $packageName."
    }

    private fun findNode(targetIndex: Int): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        var index = 0
        fun visit(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (index++ == targetIndex) return node
            for (i in 0 until node.childCount) visit(node.getChild(i))?.let { return it }
            return null
        }
        return visit(root)
    }

    companion object {
        @Volatile private var instance: NimbleAccessibilityService? = null
        fun available(): Boolean = instance != null
        suspend fun snapshotOnMain(): String = withContext(Dispatchers.Main) {
            instance?.snapshot() ?: "Accessibility service is disabled. Enable Nimble in Android Settings > Accessibility."
        }
        suspend fun clickOnMain(index: Int): String = withContext(Dispatchers.Main) {
            instance?.clickNode(index) ?: "Accessibility service is disabled. Enable Nimble in Android Settings > Accessibility."
        }
        suspend fun typeOnMain(index: Int, text: String): String = withContext(Dispatchers.Main) {
            instance?.setNodeText(index, text) ?: "Accessibility service is disabled. Enable Nimble in Android Settings > Accessibility."
        }
        suspend fun scrollOnMain(direction: String): String = withContext(Dispatchers.Main) {
            instance?.scroll(direction) ?: "Accessibility service is disabled. Enable Nimble in Android Settings > Accessibility."
        }
        suspend fun launchOnMain(packageName: String): String = withContext(Dispatchers.Main) {
            instance?.launch(packageName) ?: "Accessibility service is disabled. Enable Nimble in Android Settings > Accessibility."
        }
    }
}
