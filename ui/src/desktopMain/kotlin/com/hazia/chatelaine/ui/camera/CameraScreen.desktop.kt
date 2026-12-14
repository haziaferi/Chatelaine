package com.hazia.chatelaine.ui.camera

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** Never reached: nothing opens the camera on Windows (R21). Should a route arrive, it goes back at once. */
@Composable
actual fun CameraScreen(model: CameraModel, onClose: () -> Unit) {
    LaunchedEffect(model) { onClose() }
}
