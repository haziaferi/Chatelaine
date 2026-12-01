package com.hazia.chatelaine.ui

import androidx.compose.runtime.Composable

/**
 * The phone's back (gesture or button) calls [onBack] while [enabled]; one composed later takes it first. Windows has
 * no system back: its screens take Esc as key events instead.
 */
@Composable
expect fun SystemBack(enabled: Boolean, onBack: () -> Unit)
