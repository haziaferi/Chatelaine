package com.hazia.chatelaine.ui

import androidx.compose.runtime.Composable

@Composable
actual fun SystemBack(enabled: Boolean, onBack: () -> Unit) {
    // No system back on Windows: Esc reaches the screens as a key event.
}

@Composable
actual fun unhandledEsc(goBack: () -> Boolean): () -> Boolean = goBack
