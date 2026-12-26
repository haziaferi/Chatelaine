package com.hazia.chatelaine

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import android.view.View
import android.view.ViewGroup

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

private fun composeView(view: View): View? = when {
    view.accessibilityNodeProvider != null -> view
    view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { composeView(view.getChildAt(it)) }
    else -> null
}
