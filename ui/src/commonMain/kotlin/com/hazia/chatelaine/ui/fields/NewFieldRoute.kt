package com.hazia.chatelaine.ui.fields

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Opens the Fields screen's new field for an item or a place (fields.md decision 4, "New field…" at the end of a
 * page's Add field). ChatelaineApp provides it; with none (a screen tested alone) the row is not shown.
 */
val LocalNewField = staticCompositionLocalOf<((FieldOn) -> Unit)?> { null }
