package com.hazia.chatelaine.ui.camera

import androidx.compose.runtime.Composable

/**
 * The camera (docs/design/camera.md): the phone's, in `androidMain`, with CameraX. Windows has none (R21: it adds photos
 * from files and never takes them), so its actual draws nothing and [onClose]s at once. [onClose] goes back.
 */
@Composable
expect fun CameraScreen(model: CameraModel, onClose: () -> Unit)
