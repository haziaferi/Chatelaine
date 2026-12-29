package com.hazia.chatelaine.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable

@Composable
actual fun SystemBack(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

@Composable
actual fun unhandledEsc(goBack: () -> Boolean): () -> Boolean {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher ?: return goBack
    // With nothing to close or go back from, Esc does not leave the app, as back does.
    return { back.hasEnabledCallbacks().also { if (it) back.onBackPressed() } }
}
