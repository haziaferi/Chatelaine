package com.hazia.chatelaine

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import org.junit.Assert.assertFalse

/** From here on the phone is used with a keyboard, not by touch: only then does Android give a button the focus. */
fun AndroidComposeTestRule<*, MainActivity>.useKeyboard() {
    runOnUiThread { activity.window.decorView.requestFocusFromTouch() }
    waitForIdle()
    assertFalse("still in touch mode", activity.window.decorView.isInTouchMode)
}
