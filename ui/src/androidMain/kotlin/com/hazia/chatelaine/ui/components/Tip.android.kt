package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable

@Composable
actual fun Tip(text: String?, content: @Composable () -> Unit) = content()
