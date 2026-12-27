package com.hazia.chatelaine.ui.fields

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.data.FieldDef
import com.hazia.chatelaine.data.PresetDef
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * What Add field offers an item or a place (item.md P10): the fields not on it yet, [dates] the Inventory presets and
 * [own] the person's, and [ready] the ready-made ones not made so far (R45), left out where a field has that name.
 */
data class AddableFields(
    val dates: List<FieldDef> = emptyList(),
    val own: List<FieldDef> = emptyList(),
    val ready: List<PresetDef> = emptyList(),
) {
    val any: Boolean get() = dates.isNotEmpty() || own.isNotEmpty() || ready.isNotEmpty()
}

/** What Add field offers an item or a place that has the fields [on]. */
internal suspend fun addableFields(app: AppData, on: Set<String>): AddableFields {
    val all = app.fields.allDefs()
    val (dates, own) = all.filter { !it.hidden && it.id !in on }.partition { it.presetModule == Presets.INVENTORY }
    val ready = Presets.READY_MADE.filter { preset ->
        all.none { it.presetModule == preset.module && it.presetKey == preset.key } &&
            presetNames(preset.key, preset.name).none { fieldCalled(all, it) != null }
    }
    return AddableFields(dates, own, ready)
}

/**
 * Add field's rows (`field-pick-N`, counting on from group to group): Dates and Your fields, each by name, Ready-made in
 * its own order (item.md P10), then "New field…" where one can be made ([onNew]). [first] goes on the row that takes the focus.
 */
@Composable
internal fun AddFieldRows(
    addable: AddableFields,
    onPick: (FieldDef) -> Unit,
    onReady: (PresetDef) -> Unit,
    onNew: (() -> Unit)?,
    first: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val dates = byFieldName(addable.dates, s) { it }
    val own = byFieldName(addable.own, s) { it }
    if (dates.isNotEmpty()) AddHeading(s.fieldGroupDates, "field-add-dates")
    dates.forEachIndexed { i, def -> AddRow(fieldName(def, s), i, first) { onPick(def) } }
    if (own.isNotEmpty()) AddHeading(s.fieldsYours, "field-add-own")
    own.forEachIndexed { i, def -> AddRow(fieldName(def, s), dates.size + i, first) { onPick(def) } }
    if (addable.ready.isNotEmpty()) AddHeading(s.fieldGroupReady, "field-add-ready")
    addable.ready.forEachIndexed { i, preset ->
        AddRow(fieldName(s.presetName(preset.key) ?: preset.name), dates.size + own.size + i, first) { onReady(preset) }
    }
    if (onNew != null) {
        PickRow(LineIcons.plus, s.newFieldMore, onNew, testTag = "field-new-more", modifier = if (addable.any) Modifier else first)
    }
}

@Composable
private fun AddRow(name: String, i: Int, first: Modifier, onClick: () -> Unit) =
    PickRow(LineIcons.kind, name, onClick, testTag = "field-pick-$i", modifier = if (i == 0) first else Modifier)

@Composable
private fun AddHeading(title: String, testTag: String) = BasicText(
    title, Modifier.testTag(testTag).padding(top = spaceToken("s"), bottom = spaceToken("xs")).semantics { heading() },
    style = type("meta-strong", LocalPalette.current.sub),
)
