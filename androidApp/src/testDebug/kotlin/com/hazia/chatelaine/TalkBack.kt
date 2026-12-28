package com.hazia.chatelaine

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.Assert.assertTrue

/**
 * Whether a screen reader reaches the control [tag]: it is in Android's own accessibility tree, which leaves out what
 * a pane with a title covers. Compose's test tree still has it.
 */
fun AndroidComposeTestRule<*, MainActivity>.reachedByTalkBack(tag: String): Boolean {
    val id = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().id
    return runOnUiThread {
        val provider = checkNotNull(composeView(activity.window.decorView)) { "no Compose view" }.accessibilityNodeProvider
        // What is covered comes back empty, or not at all.
        provider.createAccessibilityNodeInfo(id)?.packageName != null
    }
}

/** The words a screen reader finds on the control [tag], its own and those of what it is made of, in the order it says them. */
fun AndroidComposeTestRule<*, MainActivity>.saidByTalkBack(tag: String): List<String> {
    val id = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().id
    return runOnUiThread {
        val provider = checkNotNull(composeView(activity.window.decorView)) { "no Compose view" }.accessibilityNodeProvider
        fun words(node: Int): List<String> {
            val info = provider.createAccessibilityNodeInfo(node) ?: return emptyList()
            // What is hidden from a screen reader is still in the tree, as not important.
            val own = (info.contentDescription ?: info.text).takeIf { info.isImportantForAccessibility }
            // Compose gives the ids of a node's children as it gives the node, in the order they are read.
            return listOfNotNull(own?.toString()?.ifBlank { null }) + children(info).flatMap(::words)
        }
        words(id)
    }
}

/** The ids of what [info] is made of: Android keeps them to itself, and tells them only to a service that is on. */
private fun children(info: AccessibilityNodeInfo): List<Int> = (0 until info.childCount).map { i ->
    val id = AccessibilityNodeInfo::class.java.getMethod("getChildId", Int::class.java).invoke(info, i) as Long
    (id shr 32).toInt()
}

/** Whether all of [tag] shows, not a part of it that has to be scrolled to. */
fun AndroidComposeTestRule<*, MainActivity>.wholeInView(tag: String) {
    val node = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
    assertTrue("$tag shows ${node.boundsInRoot.height} of ${node.size.height}", node.boundsInRoot.height >= node.size.height - 1)
}

private fun composeView(view: View): View? = when {
    view.accessibilityNodeProvider != null -> view
    view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { composeView(view.getChildAt(it)) }
    else -> null
}
