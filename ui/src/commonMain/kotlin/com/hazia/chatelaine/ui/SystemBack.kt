package com.hazia.chatelaine.ui

import androidx.compose.runtime.Composable

/**
 * The phone's back (gesture or button) calls [onBack] while [enabled]; one composed later takes it first. Windows has
 * no system back: its screens take Esc as key events instead.
 */
@Composable
expect fun SystemBack(enabled: Boolean, onBack: () -> Unit)

/**
 * What an Esc that no screen took does, and whether it did anything: [goBack] on Windows; on a phone with a keyboard
 * the same as its back, so an open sheet or question comes first.
 */
@Composable
expect fun unhandledEsc(goBack: () -> Boolean): () -> Boolean
