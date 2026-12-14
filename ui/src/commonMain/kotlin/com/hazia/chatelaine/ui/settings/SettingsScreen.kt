package com.hazia.chatelaine.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.FolderClash
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.Day
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Moment
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Settings (docs/design/settings.md): the recovery note while it is due, then the sync folder, the backup folder and
 * the language. The phone's layout lives in `androidMain`, Windows' (one column at `size-content`, W1) in
 * `desktopMain`; both draw the record's test tags, and the "Start backups now?" question as the Item page's dialog.
 */
@Composable
fun SettingsScreen(model: SettingsModel, nav: Navigator) = SettingsLayout(model, nav)

/** The layout of [SettingsScreen] on this platform. */
@Composable
internal expect fun SettingsLayout(model: SettingsModel, nav: Navigator)

/** [millis] as Settings says when: today or yesterday at a time, or an earlier day, on this device's calendar. */
internal fun momentOf(millis: Long, now: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Moment {
    val t = Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone)
    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
    val day = when (t.date) {
        today -> Day.Today
        today.minus(1, DateTimeUnit.DAY) -> Day.Yesterday
        else -> Day.Earlier
    }
    return Moment(day, t.day, t.month.ordinal + 1, t.hour, t.minute)
}

/** The language rows (`language-N`): the device's, then each language by its tag. */
internal val LANGUAGE_CHOICES: List<String?> = listOf(null) + AppLanguage.entries.map { it.tag }

/** The sync folder's line: syncing, the last good round, or, after a failure, when it last synced. */
internal fun syncLine(s: Strings, state: SettingsState, now: Long): String {
    val sync = state.sync
    val last = sync.lastDoneMillis?.let { momentOf(it, now) }
    return when {
        sync.running -> s.syncing
        sync.failure != null || last == null -> s.lastSyncedAt(last)
        else -> s.syncedAt(last)
    }
}

/**
 * Why a folder picked for [kind] was not taken: it would not open ([clash] null), or it is the other section's folder,
 * inside it, or holding it (decision 12).
 */
internal fun pickFailedText(s: Strings, kind: FolderKind, clash: FolderClash?): String = when (clash) {
    null -> s.pickFolderFailed
    FolderClash.Same -> if (kind == FolderKind.Backup) s.sameAsSyncFolder else s.sameAsBackupFolder
    FolderClash.Inside -> if (kind == FolderKind.Backup) s.insideSyncFolder else s.insideBackupFolder
    FolderClash.Contains -> if (kind == FolderKind.Backup) s.holdsSyncFolder else s.holdsBackupFolder
}

/** The backup folder's line: the last backup, and while backups wait for a recovery, that new ones wait. */
internal fun backupLine(s: Strings, state: SettingsState, now: Long): String {
    val last = state.lastBackupMillis?.let { momentOf(it, now) }
    return if (state.backupsHeld) s.lastBackupHeld(last) else s.lastBackup(last)
}

/**
 * The page's content, the same on both layouts: the note, then the three sections. [side] is the sections' side
 * padding (the phone's gutter; Windows' column has its own); [languageWidth] the language list's width (Windows'
 * `size-panel`, W1); [noteTextMax] the note's widest line (Windows: about 70 characters).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsContent(
    model: SettingsModel,
    state: SettingsState,
    side: Dp,
    languageWidth: Dp? = null,
    noteTextMax: Dp = Dp.Unspecified,
    onTrash: () -> Unit = {},
    onFields: () -> Unit = {},
) {
    val s = LocalStrings.current
    val now = Clock.System.now().toEpochMilliseconds()
    val section = Modifier.fillMaxWidth().padding(start = side, end = side, top = spaceToken("l"))

    state.notice?.let { notice ->
        RecoveryNote(model, state, notice.keptFiles, section, noteTextMax)
    }

    Column(section) {
        Heading(s.syncFolder, "sync-heading")
        val name = state.syncFolderName
        if (name == null) {
            Meta(s.syncNone, "sync-none")
        } else {
            FolderRow("sync-folder", name, syncLine(s, state, now))
            if (state.sync.failure != null) FailureLine(s.syncFailed, "sync-failed")
        }
        if (state.pickFailed == FolderKind.Sync) FailureLine(pickFailedText(s, FolderKind.Sync, state.pickClash), "pick-failed")
        FolderButtons(
            picked = name != null, stem = "sync", clearLabel = s.stopSyncing,
            onPick = { model.launch { pickSyncFolder() } }, onClear = { model.launch { clearSyncFolder() } },
        )
    }

    Column(section) {
        Heading(s.backupFolder, "backup-heading")
        val name = state.backupFolderName
        if (name == null) {
            Meta(s.backupNone, "backup-none")
        } else {
            FolderRow("backup-folder", name, backupLine(s, state, now))
            if (state.backupFailure) FailureLine(s.backupFailed, "backup-failed")
            Meta(s.backupWhy, "backup-why", Modifier.padding(top = spaceToken("xs")))
        }
        if (state.pickFailed == FolderKind.Backup) FailureLine(pickFailedText(s, FolderKind.Backup, state.pickClash), "pick-failed")
        FolderButtons(
            picked = name != null, stem = "backup", clearLabel = s.stopBackups,
            onPick = { model.launch { pickBackupFolder() } }, onClear = { model.launch { clearBackupFolder() } },
        )
    }

    Column(section) {
        Heading(s.language, "language-heading")
        val known = AppLanguage.entries.any { it.tag == state.language }
        LANGUAGE_CHOICES.forEachIndexed { i, choice ->
            val label = if (choice == null) {
                s.languageDevice(state.deviceLanguage)
            } else {
                s.languageName(AppLanguage.entries.first { it.tag == choice })
            }
            val checked = if (choice == null) !known else state.language == choice
            LanguageRow(
                label, checked, { model.launch { setLanguage(choice) } }, "language-$i",
                if (languageWidth != null) Modifier.widthIn(max = languageWidth) else Modifier,
            )
        }
    }

    // Decision 16: "Items", with Fields above Trash.
    Column(section) {
        Heading(s.itemsHeading, "items-heading")
        val fields by model.fieldsCount.collectAsState()
        NavRow(s.navFields, fields?.let { s.fieldsCount(it.first, it.second) }.orEmpty(), "settings-fields", onFields)
        val trash by model.trashCount.collectAsState()
        NavRow(s.navTrash, trash?.let(s::trashSummary).orEmpty(), "settings-trash", onTrash)
    }
}

/** A row that opens a screen (`settings-trash` …): its name, a `meta` line in `colour-sub`, and the chevron. */
@Composable
private fun NavRow(name: String, meta: String, stem: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    val source = rememberSource()
    val shape = shapeToken("control")
    Row(
        Modifier.testTag(stem).fillMaxWidth().heightIn(min = sizeToken("target")).clip(shape).focusRing(source, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(name, Modifier.testTag("$stem-name"), style = type("name", p.ink))
            if (meta.isNotEmpty()) BasicText(meta, Modifier.testTag("$stem-meta"), style = type("meta", p.sub))
        }
        Icon(LineIcons.chevron, color = p.sub)
    }
}

/** A section's heading (`sync-heading` …): `meta-strong` in `colour-sub`. */
@Composable
private fun Heading(text: String, testTag: String) {
    BasicText(
        text,
        Modifier.testTag(testTag).semantics { heading() }.padding(bottom = spaceToken("xs")),
        style = type("meta-strong", LocalPalette.current.sub),
    )
}

/** A line of `meta` in `colour-sub` (`sync-none`, `backup-none`, `backup-why`). */
@Composable
private fun Meta(text: String, testTag: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier.testTag(testTag).fillMaxWidth(), style = type("meta", LocalPalette.current.sub))
}

/** The picked folder (`sync-folder`, `backup-folder`): the folder icon, its name and its line, over a rule. */
@Composable
private fun FolderRow(stem: String, name: String, line: String) {
    val p = LocalPalette.current
    Row(
        Modifier.testTag(stem).fillMaxWidth().heightIn(min = sizeToken("target"))
            .bottomRule(sizeToken("rule"), p.rule).padding(vertical = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(LineIcons.folder)
        Column(Modifier.weight(1f)) {
            BasicText(name, Modifier.testTag("$stem-name"), style = type("name", p.ink))
            BasicText(line, Modifier.testTag("$stem-when"), style = type("meta", p.sub))
        }
    }
}

/** A failure line (`sync-failed`, `backup-failed`, `pick-failed`): the warning icon and edge in `colour-error`, text in ink. */
@Composable
private fun FailureLine(text: String, testTag: String) {
    FailureBar(
        text, Modifier.testTag(testTag).padding(top = spaceToken("s")),
        textTag = "$testTag-text", iconTag = "$testTag-icon", inline = true,
    )
}

/** Pick a folder or Change folder (outlined, the folder icon), and with a folder picked, Stop syncing or Stop backups (ghost). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderButtons(picked: Boolean, stem: String, clearLabel: String, onPick: () -> Unit, onClear: () -> Unit) {
    val s = LocalStrings.current
    FlowRow(
        Modifier.fillMaxWidth().padding(top = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ActionButton(
            if (picked) s.changeFolder else s.pickFolder, onPick, testTag = if (picked) "$stem-change" else "$stem-pick",
            kind = ButtonKind.Secondary, icon = LineIcons.folder,
        )
        if (picked) ActionButton(clearLabel, onClear, testTag = "$stem-clear", kind = ButtonKind.Ghost)
    }
}

/** A language row (`language-N`, language/pick): its name, and a check on the current one. */
@Composable
private fun LanguageRow(label: String, checked: Boolean, onClick: () -> Unit, testTag: String, modifier: Modifier) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier
            .testTag(testTag)
            .fillMaxWidth()
            .heightIn(min = sizeToken("target"))
            .background(if (pressed) p.selected else Color.Transparent)
            .bottomRule(sizeToken("rule"), p.rule)
            .focusRing(source, RectangleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { selected = checked }
            .padding(horizontal = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(label, Modifier.weight(1f), style = type("body", p.ink))
        if (checked) Icon(LineIcons.check)
    }
}

/**
 * The recovery note (`recovery-notice`): a `size-rule-strong` `colour-info` edge, the "i" and its title, its text, a
 * restore's failure, then its buttons. While backups wait: Restore a backup… (the primary with no sync folder, else
 * outlined, decision 3) and Start backups now…; once they go on: Hide this note (decision 5).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecoveryNote(model: SettingsModel, state: SettingsState, kept: List<String>, modifier: Modifier, textMax: Dp) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val shape = shapeToken("control")
    // The newest kept file is the last by name (setAsideDatabaseFiles' suffixes). None while backups are held means it
    // was deleted meanwhile: the note goes on without its kept-file sentence.
    val newest = kept.lastOrNull()
    val keptLine = newest?.let { s.noticeKept(it, kept.size - 1) + " " }.orEmpty()
    val held = state.backupsHeld
    val title: String
    val body: String
    when (state.noticeKind) {
        NoticeKind.ReadBack -> {
            title = s.noticeSyncTitle
            body = keptLine + s.noticeSyncBody
        }
        NoticeKind.Restore -> {
            title = s.noticeNoSyncTitle
            body = keptLine + s.noticeNoSyncBody
        }
        else -> {
            title = s.noticeDoneTitle
            body = s.noticeDoneBody(state.resumedBy ?: ResumedBy.Restore, newest.orEmpty())
        }
    }
    Column(
        modifier
            .testTag("recovery-notice")
            .clip(shape)
            .border(sizeToken("rule-strong"), p.info, shape)
            .padding(start = spaceToken("m"), end = spaceToken("m"), top = spaceToken("m"), bottom = spaceToken("s")),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("s")), verticalAlignment = Alignment.Top) {
            Icon(LineIcons.info, Modifier.testTag("notice-icon").padding(top = 2.dp), color = p.info)
            BasicText(title, Modifier.testTag("notice-title").semantics { heading() }, style = type("name", p.ink))
        }
        BasicText(
            body, Modifier.testTag("notice-body").widthIn(max = textMax).padding(top = spaceToken("s")),
            style = type("body", p.ink),
        )
        state.restoreFailure?.let { failure ->
            FailureBar(
                when (failure) {
                    is RestoreFailure.NotBackup -> s.restoreNotBackup(failure.name)
                    RestoreFailure.Unreadable -> s.restoreFailed
                    RestoreFailure.ClockBehind -> s.restoreClockBehind
                },
                Modifier.testTag("restore-failed").padding(top = spaceToken("s")),
                textTag = "restore-failed-text", iconTag = "restore-failed-icon", inline = true,
            )
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (held) {
                ActionButton(
                    if (state.restoring) s.restoring else s.restoreBackup, { model.launch { restoreBackup() } },
                    testTag = "notice-restore",
                    kind = if (state.syncFolderName == null) ButtonKind.Primary else ButtonKind.Secondary,
                    enabled = !state.restoring,
                )
                ActionButton(
                    s.startBackupsNow, model::askStartBackups, testTag = "notice-start-backups", kind = ButtonKind.Ghost,
                    // Not while a restore runs: it may end the hold itself.
                    enabled = !state.restoring,
                )
            } else {
                ActionButton(s.hideNote, { model.launch { dismissNotice() } }, testTag = "notice-dismiss", kind = ButtonKind.Ghost)
            }
        }
    }
}

/**
 * The "Start backups now?" question's content (decision 4): its title, its body with the last backup's day, then Keep
 * waiting (outlined, focused, so Enter keeps waiting) and Start backups (filled); [buttons] lays out the two.
 */
@Composable
internal fun StartBackupsBody(
    model: SettingsModel,
    state: SettingsState,
    keepFocus: FocusRequester,
    buttonModifier: Modifier,
    buttons: @Composable (keep: @Composable () -> Unit, confirm: @Composable () -> Unit) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val last = state.lastBackupMillis?.let {
        val t = Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.currentSystemDefault())
        s.dayMonth(t.day, t.month.ordinal + 1)
    }
    BasicText(s.startBackupsTitle, Modifier.testTag("start-backups-title").semantics { heading() }, style = type("title", p.ink))
    BasicText(
        s.startBackupsBody(last), Modifier.testTag("start-backups-body").padding(top = spaceToken("s")),
        style = type("body", p.ink),
    )
    LaunchedEffect(Unit) { keepFocus.requestFocus() }
    buttons(
        {
            ActionButton(
                s.keepWaiting, model::cancelStartBackups, testTag = "start-backups-keep", kind = ButtonKind.Secondary,
                modifier = buttonModifier.focusRequester(keepFocus),
            )
        },
        {
            ActionButton(
                s.startBackups, { model.launch { startBackups() } }, testTag = "start-backups-confirm",
                kind = ButtonKind.Primary, modifier = buttonModifier,
            )
        },
    )
}
