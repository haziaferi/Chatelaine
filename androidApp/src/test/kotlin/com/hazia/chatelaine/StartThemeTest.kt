package com.hazia.chatelaine

import android.graphics.drawable.ColorDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Before the first frame, the window shows the look's page colour (`colour-bg`) for the phone's theme: no flash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartThemeTest {

    private fun windowBackground(): Int {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val theme = context.resources.newTheme().apply { applyStyle(R.style.Theme_Chatelaine, true) }
        val a = theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        try {
            return (a.getDrawable(0) as ColorDrawable).color
        } finally {
            a.recycle()
        }
    }

    @Test
    fun lightStartIsThePageColour() {
        assertEquals(0xFFFAFAFA.toInt(), windowBackground())
    }

    @Test
    @Config(qualifiers = "night")
    fun darkStartIsTheDarkPageColour() {
        assertEquals(0xFF121212.toInt(), windowBackground())
    }
}
