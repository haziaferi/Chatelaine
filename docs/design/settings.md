# Settings and the recovery note (R18, R51, R60, R61)

**Status:** v1, provisional. Every layout decision here is a quick fix to get the app working, refined afterwards
(owner, 2026-12-01). Phone and Windows drawn and reviewed in one round (batched reviews, owner 2026-12-03); both
approved 2026-12-03 ("Use the defaults for v1"). On the v1 look (`docs/design/look.md`); new: the two status colours
`colour-error` and `colour-info` (look.md, "Status colours"), added to `tokens.css` and `Tokens.kt` with Task 17.

**Pages** (`design/stage2/`, sample data only): phone `settings-phone`, `-empty`, `-sync-failed`, `-notice-sync`,
`-notice`, `-restore-failed`, `-start-backups`, `-notice-done`; Windows `settings-windows` (and `-wide`), `-empty`,
`-sync-failed`, `-notice-sync`, `-start-backups`.

**Stage 2 functions:** pick, change or stop the sync folder, with when it last synced or the failure (R51); pick,
change or stop the backup folder, with the last backup's date; one backup a day, the last 7 kept (R60); the app's
language (R18); the recovery note after the data file was damaged and a new one made (R50): the old file is kept,
backups wait until this device's earlier changes come back from the sync folder or a backup is restored (R61), with a
way to start them anyway. Reached from Search's Settings button and from the recovery pointer. Not drawn: every other
Settings row of the purpose map; roll back (the Backup and restore screen, later).

## Decisions

| # | Decision | Answer |
|---|---|---|
| 1 | Status colours | error red and information blue, fitted to 7:1 on the page in both themes, drawn only as an edge and an icon beside words in ink (look.md). The failure bars already built (Quick add, Item page, Search, Tags) take the `colour-error` edge and warning icon in Task 17 |
| 2 | The recovery note's wording | as in Strings: four states (being read back; a backup brings them back; a restore that failed; backups go on). No alarm, no blame (R03) |
| 3 | Restore with a sync folder set | offered, as the note's second choice; with no sync folder it is the note's primary, the screen's only one |
| 4 | The way out when the earlier changes never come back | "Start backups now…" asks first: "Start backups now?", the last backup's date, and that the 7 kept backups are replaced after 7 new ones; "Keep waiting" (focused) and "Start backups". It ends the wait for backups only: earlier changes that arrive later are still read back |
| 5 | Hiding the note | "Hide this note" shows only once backups go on (the log came back, a backup was restored, or Start backups); while backups wait, the note stays. Hidden for that kept file; a later kept file shows it again |
| 6 | The kept file | named in the note on both platforms (its file name); no "Show in folder" in v1 |
| 7 | Stop syncing, Stop backups | no question: the setting is cleared, the folder and its files stay as they are, and picking it again carries on. Stop backups cancels the daily backup |
| 8 | Language | "Same as the device (English)" first, then each language in its own name: "English", "Italiano" (the register's "Language names"). On the phone the choice is also Android's own language setting for the app (R18, 2026-12-28): a change on either side is taken up by the other, on the open screen; both changed while the app was closed, Android's stands. "Same as the device" is Android's "System default", and follows the phone's language while the app runs |
| 9 | Search's pointer | reworded: "Your data file was replaced after damage. Details are in Settings." (`docs/design/search.md`, `recoveryPointer`); it shows while backups wait for a recovery (`notice` due and `backupsHeld`) and goes once backups go on, while the note itself stays until hidden |
| 10 | Progress while items are read back | none in v1 |
| 11 | Anything to change | none |
| 12 | One folder for both (owner, round 3: "Use the solutions that better fit real world case scenarios") | refused: the sync folder cannot be picked as the backup folder, nor the backup folder as the sync folder, nor a folder inside the other or holding it (round 4); by tree document id within one provider on the phone, by canonical path on Windows, whole parts only. Said in the section, as `pick-failed`. Known limit: one storage reached through another provider (Downloads beside the device's storage) is not seen as the same, nor on Windows one folder under another spelling (a mapped drive and its network path, a `subst` drive, a junction) |
| 13 | Devices sharing one backup folder (round 3) | each backup is named with the device's tag, `chatelaine-backup-YYYY-MM-DD-<tag>.zip` (6 lowercase base-36 characters, made once per install, kept in the settings outside the database so a recovery keeps it); a device keeps its own last 7 and untagged older ones, never another device's; the restore picker takes any backup zip |
| 14 | A failed backup (round 3) | said at once (`backupFailed`), then tried again 3 times after 15, 30 and 60 minutes; after that Windows retries at each hourly check, the phone at its next daily run |
| 15 | A restore refused by the clock (round 3) | its own message, `restoreClockBehind` |
| 16 | Fields and the trash (stage 3, round B, approved 2026-12-14) | a section "Items" after Language, with two rows: "Fields" ("4 of your own · 3 from Inventory") and "Trash" ("4 items · deleted for good after 30 days"), each opening its screen (`docs/design/fields.md`, `docs/design/trash.md`). Pages `design/stage3/fields-phone-settings`, `fields-windows-settings` |
| 17 | Windows: text size (owner, 2026-12-27) | "Text size" after Language: 100, 125, 150 or 200 %, used at once in the whole app and kept on this PC. Ctrl and + or − go one step up or down, Ctrl+0 goes back to 100 %. The phone follows Android's own text size and has no such row. Drawn or briefed before it is built, as R93 says |
| 18 | Restore at any time | "Restore a backup…" shows under the backup folder's buttons at all times, also with no folder picked (outlined). While the recovery note offers it, only the note's button shows. When it ends, `restoreDone` shows under the button; a restore that fails says why in the same place, with the note's failure lines |

### Windows

| # | Decision | Answer | Settled by |
|---|---|---|---|
| W1 | Layout | one column at `size-content`, left-aligned under the title, the page scrolling; the language list at `size-panel` so its check sits near its label | conventions (a settings page); the critique |
| W2 | Folders | Pick a folder and Change folder open a folder picker (Swing's: Java has no way to the system's own; not drawn), in the app's language (R18); Restore a backup… its file picker for a `.zip`, opened in the backup folder when one is set (2026-12-25) | Windows conventions |
| W3 | Keys | Esc closes the question first, then goes back to Search; Tab order follows the page; Enter on a focused button | Search's and Tags' W5 |
| W4 | The question | the Item page's Windows dialog, Keep waiting focused | the Item page (approved) |
| W5 | Anything to change | none | owner |

## Elements

| Test tag | Purpose | Phone token | Windows token |
|---|---|---|---|
| `settings-screen` (build) | the Settings screen | the whole screen | the window's view |
| `settings-back` | nav/back to Search | `size-target` square, bar | same, tooltip Esc; read "Back to Search" |
| `settings-title` | "Settings" | type `title` | same |
| `recovery-notice` | the recovery note, first on the page while due | edge `size-rule-strong` `colour-info`, radius `radius-control`, padding `space-m` | same, text at most 70 characters a line |
| `notice-title`, `notice-body` | its title and text | "i" icon `size-icon` in `colour-info` on the title's first line; title type `name`, body `body` | same |
| `notice-restore` | backup/restore, "Restore a backup…" | primary with no sync folder, secondary with one | same |
| `notice-start-backups` | notice/start-backups, "Start backups now…" | ghost | same |
| `notice-dismiss` | notice/dismiss, "Hide this note" (decision 5) | ghost | same |
| `restore-failed` | a picked file that is not a backup | the failure message: warning icon and edge in `colour-error`, text in ink, `role="alert"`, under the note's text | same |
| `start-backups-title`, `-body`, `-keep`, `-confirm` | the question (decision 4) | the Item page's dialog | the Item page's Windows dialog |

| `sync-heading`, `backup-heading`, `language-heading` | section headings | type `meta-strong`, `colour-sub` | same |
| `sync-none`, `backup-none` | what the folder is for, before one is picked | type `meta`, `colour-sub` | same |
| `sync-folder`, `backup-folder` (`-name`, `-when`) | the folder: icon, its name, when it last synced or backed up | row `size-target` min, rule `colour-rule`; type `name` and `meta` | same |
| `sync-failed` | the failure line (`colour-error`, as `restore-failed`) | under the folder's row | same |
| `backup-failed` (build) | the last backup couldn't be written: the same failure line under the backup folder's row | as `sync-failed` | same |
| `pick-failed` (build) | a picked folder that can't be opened: the same failure line in the section that picked it | as `sync-failed` | same |
| `backup-why` | "One backup a day when something changed; the last 7 are kept." | type `meta`, `colour-sub` | same |
| `sync-pick`, `sync-change`, `backup-pick`, `backup-change` | folder/pick: "Pick a folder", "Change folder" | outlined button with the folder icon | same |
| `sync-clear`, `backup-clear` | folder/clear: "Stop syncing", "Stop backups" | ghost | same |
| `language-N` | language/pick, a check on the current one | pick rows | same, `size-panel` wide |
| `items-heading` | the section "Items" (decision 16) | as `language-heading` | same |
| `settings-fields`, `settings-trash` (`-name`, `-meta`) | nav/fields, nav/trash | a row, height `size-target` at least: name type `name`, meta type `meta` `colour-sub`, chevron | same |

Test tags the build adds: `notice-icon` (the note's "i"), `settings-column` (Windows' column) and
`start-backups-dialog` (the question's surface).

`folder/pick` and `folder/clear` are one purpose in each section, told apart by the section, as a row's controls are
(R96).

## Strings

| Key | English | Italian |
|---|---|---|
| `settingsTitle` | Settings | Impostazioni |
| `syncFolder` | Sync folder | Cartella di sincronizzazione |
| `syncNone` | No folder yet. Pick the folder a file-sync tool such as Syncthing keeps in step, and your devices share their items through it. | Ancora nessuna cartella. Per condividere i dati tra i tuoi dispositivi, scegli una cartella gestita da un programma di sincronizzazione. |
| `syncedAt` | Synced today, %s (yesterday: "Synced yesterday, %s"; earlier: "Synced on %s") | Sincronizzato oggi alle %s (ieri: "Sincronizzato ieri alle %s"; prima: "Sincronizzato il 7 dic alle %s") |
| `lastSyncedAt` (with a failure) | Last synced %s (as `syncedAt`: "today, 10:42", "yesterday, 18:05"); never: "Not synced yet" | Ultima sincronizzazione %s ("oggi alle 10:42", "ieri alle 18:05"); mai: "Non ancora sincronizzato" |
| `syncing` | Syncing… (the folder's line while a sync runs) | Sincronizzazione in corso… |
| `syncFailed` | The last sync couldn’t finish. Check that the folder is still there, or pick it again with Change folder. | L’ultima sincronizzazione non si è conclusa. Controlla che la cartella ci sia ancora, o sceglila di nuovo con Cambia cartella. |
| `syncClockBehind` (under the sync folder's row, while changes wait) | Some changes are dated ahead of this device’s clock, so they wait. Check the date and time on your devices. | Alcune modifiche hanno una data successiva a quella di questo dispositivo, quindi aspettano. Controlla data e ora sui tuoi dispositivi. |
| `backupFailed` | The last backup couldn’t be written to the folder. Check that it’s still there, or pick it again with Change folder. | Non è stato possibile salvare l’ultimo backup. Controlla che la cartella ci sia ancora, o sceglila di nuovo con Cambia cartella. |
| `pickFolderFailed` | That folder can’t be opened. Pick another one, or check that the app may use it. | La cartella che hai scelto non si può aprire. Controlla che l’app possa usarla o scegline un’altra. |
| `sameAsSyncFolder` | This is the sync folder. Pick another folder for backups. | Questa è la cartella di sincronizzazione. Scegli un’altra cartella per i backup. |
| `sameAsBackupFolder` | This is the backup folder. Pick another folder for syncing. | Questa è la cartella dei backup. Scegli un’altra cartella per la sincronizzazione. |
| `insideSyncFolder` | This folder is inside the sync folder. Pick one outside it for backups. | Questa cartella è dentro quella di sincronizzazione. Per i backup scegli un percorso diverso. |
| `holdsSyncFolder` | The sync folder and the backup folder need to be separate. The sync folder is on this path. Pick a different one for backups. (owner, 2026-12-05) | La cartella di sincronizzazione e quella dei backup devono essere separate. La cartella di sincronizzazione si trova in questo percorso. Scegline un’altra per i backup. |
| `insideBackupFolder` | This folder is inside the backup folder. Pick one outside it for syncing. | Questa cartella è dentro quella dei backup. Per la sincronizzazione scegli un percorso diverso. |
| `backToSearch` (Windows, read by a screen reader) | Back to Search | Torna alla ricerca |
| `holdsBackupFolder` | The sync folder and the backup folder need to be separate. The backup folder is on this path. Pick a different one for syncing. (mirror of the owner's wording) | La cartella di sincronizzazione e quella dei backup devono essere separate. La cartella dei backup si trova in questo percorso. Scegline un’altra per la sincronizzazione. |
| `pickFolder` | Pick a folder | Scegli una cartella |
| `changeFolder` | Change folder | Cambia cartella |
| `stopSyncing` | Stop syncing | Interrompi la sincronizzazione |
| `backupFolder` | Backup folder | Cartella dei backup |
| `backupNone` | No folder yet. Pick one, and a backup is made there each day something changed; the last 7 are kept. | Ancora nessuna cartella. Scegli dove salvare i backup: l’app ne fa uno al giorno e tiene gli ultimi 7. |
| `lastBackup` | Last backup today, %s (as `syncedAt`: "yesterday, %s", "on %s"); none yet: "No backup yet" | Ultimo backup oggi alle %s (come `syncedAt`: "ieri alle %s", "il %s"); nessuno: "Ancora nessun backup" |
| `lastBackupUnchanged` | %s · nothing changed since (`lastBackup`, then this, when a later check found nothing new) | %s · da allora nessuna modifica |
| `lastBackupHeld` | Last backup %s · new ones wait (none: "No backup yet · backups wait") | Backup sospesi · ultimo %s (come `lastBackup`; nessuno: "Backup sospesi · ancora nessuno") |
| `backupWhy` | One backup a day when something changed; the last 7 are kept. | Un backup al giorno, se qualcosa è cambiato; si tengono gli ultimi 7. |
| `stopBackups` | Stop backups | Interrompi i backup |
| `language` | Language | Lingua |
| `languageDevice` | Same as the device (%s): the language the app uses with this choice, in its own name; a device in neither language gives "English" (R18's fallback) | Come il dispositivo (%s): "Come il dispositivo (English)", "Come il dispositivo (Italiano)" |
| `languageOwnNames` | English · Italiano (each in its own language, in both interfaces) | English · Italiano |
| `noticeKept` | The app’s data file was damaged, so a new one was made; the old one is kept as “%s”. (several kept files: the newest named, then "…as “%s” (and %d older ones).") | Il file dei dati dell’app si è danneggiato, quindi ne è stato creato uno nuovo; quello vecchio è conservato come «%s». (più file: "…come «%s» (e altri %d più vecchi).") |
| `noticeSyncTitle` | Your items are being read back | Ripristino dei tuoi dati in corso |
| `noticeSyncBody` | (`noticeKept`) Your items come back as they’re read from the sync folder. Until then, backups wait, so they don’t replace good ones. | (`noticeKept`) Gli oggetti tornano man mano che vengono letti dalla cartella di sincronizzazione. Non verranno effettuati backup fino ad allora, per non sostituire quelli buoni. |
| `noticeNoSyncTitle` | A backup brings your items back | Recupera i tuoi dati da un backup |
| `noticeNoSyncBody` | (`noticeKept`) Restore a backup, or pick the sync folder your other devices use. Until then, backups wait, so they don’t replace good ones. | (`noticeKept`) Ripristina un backup, o scegli la cartella di sincronizzazione degli altri dispositivi. Non verranno effettuati backup fino ad allora, per non sostituire quelli buoni. |
| `noticeDoneTitle` | Backups go on | I backup riprendono |
| `noticeDoneBody` | A backup was restored, so your earlier items are back. The damaged file is still kept as “%s”. (the log came back: "Your earlier items are back from the sync folder. …"; Start backups: "Backups start from what this device has now; earlier changes that arrive later are still read back. …") | È stato ripristinato un backup, quindi gli oggetti di prima sono tornati. Il file danneggiato è ancora conservato come «%s». (dalla cartella: "Gli oggetti di prima sono tornati dalla cartella di sincronizzazione. …"; Avvia i backup: "Da questo momento i backup registrano ciò che è presente nel dispositivo. Se in seguito arriveranno modifiche precedenti, verranno comunque ripristinate. …") |
| `restoreBackup` | Restore a backup… | Ripristina un backup… |
| `startBackupsNow` | Start backups now… | Avvia subito i backup… |
| `hideNote` | Hide this note | Nascondi questo avviso |
| `restoring` | Restoring… (the Restore button's label while a restore runs; disabled) | Ripristino in corso… |
| `restoreDone` | Backup restored. Changes newer than the backup were kept. | Backup ripristinato. Le modifiche fatte dopo il backup sono state conservate. |
| `restoreFailed` | The backup couldn’t be read. Try the same file again, or another one. (a real backup that fails to merge) | Non è stato possibile leggere il backup. Riprova con lo stesso file o con un altro. |
| `restoreNotBackup` | “%s” isn’t a Chatelaine backup. Pick a file named like “chatelaine-backup-2026-11-30.zip”. | «%s» non è un backup di Chatelaine. Scegli un file con un nome come «chatelaine-backup-2026-11-30.zip». |
| `restoreClockBehind` | This backup is newer than the device’s clock. Check the date and time, then try again. | Questo backup ha una data successiva a quella del dispositivo. Controlla data e ora, poi riprova. |
| `startBackupsTitle` | Start backups now? | Avviare subito i backup? |
| `startBackupsBody` | Your last backup is from %s. Backups start again from what this device has now. With one a day at most and the last 7 kept, the backups from before the damage are replaced after 7 new ones. If your earlier changes arrive later, they’re still read back. (no backup yet: the first sentence goes) | Il tuo ultimo backup è del %s (dell’8, dell’11). I backup ripartono da ciò che questo dispositivo ha ora. Viene effettuato un backup al giorno e rimangono sempre in memoria gli ultimi 7, quindi entro una settimana i backup precedenti al danno vengono sostituiti. Se in seguito arriveranno modifiche precedenti, verranno comunque ripristinate. (nessun backup: la prima frase cade) |
| `keepWaiting` | Keep waiting | Aspetta |
| `startBackups` | Start backups | Avvia i backup |

`back` and the key Esc are the Item page's. The section "Items" (decision 16) takes its keys from
`docs/design/fields.md` (`itemsHeading`, `navFields`, `fieldsCount`) and `docs/design/trash.md` (`navTrash`,
`trashSummary`).

## States

The page with both folders set; a new install with neither; a failed sync; the recovery note with a sync folder, with
none, after a restore that failed, and once backups go on; the Start backups question.

- **The note is due** while a kept file is there and not hidden for it (`RecoveryState.due`, `dismissedNotices`). Its
  state follows the record: backups held and a sync folder set: "being read back"; held, none set: "a backup brings
  them back"; not held: "backups go on", with Hide this note.
- **Picking a sync folder from the no-sync note** turns it into "being read back".
- **A restore that merged** turns the note into "backups go on" (R61: it merges by stamps; nothing newer is lost).
- **Several kept files** (more than one damage): the note names the newest and counts the others (`noticeKept`);
  hiding it hides it for all of them; a newer kept file shows it again.
- **Which "backups go on" text:** the log came back (`waitingForOwnLog` false), a backup restored, or Start backups;
  the last two are told apart by a mark kept with the hold's end (see "For Task 17").
- **Syncing now** (build): the folder's line reads "Syncing…" while it runs.
- **A sync that fails while the note says "being read back":** the note stays as it is; the failure line under the
  sync folder carries the problem and its fix.
- **A backup that fails** (the folder gone, its permission withdrawn): `backupFailed` under the backup folder's row; the
  last backup's date stays. It shows at once, and the backup is tried again after 15, 30 and 60 minutes, then hourly
  on Windows and at the next daily run on the phone (decision 14).
- **A folder that can't be opened when picked:** `pickFolderFailed` in that section; the folder stays as it was.
- **The other section's folder picked** (decision 12): `sameAsSyncFolder` or `sameAsBackupFolder` in that section, as
  `pick-failed`; a folder inside it `insideSyncFolder` / `insideBackupFolder`, one holding it `holdsSyncFolder` /
  `holdsBackupFolder`; the folder stays as it was.
- **A restore refused by the clock:** `restoreClockBehind` under the note's text.
- **A restore running:** the Restore button reads "Restoring…" and is disabled until it ends, and Start backups now…
  with it. A file that is not a backup: `restoreNotBackup`; a backup that can't be read or merged, or a file named as
  a backup that turns out damaged or cut short: `restoreFailed`.
- **Another backup folder picked:** its row starts at "No backup yet", with no failure: the last backup is in the old
  folder.
- **Windows** shows the same note states as the phone in its column; only "being read back" and the question are
  drawn there.

## Interactions

- **Phone:** back returns to Search. Pick a folder, Change folder and Restore a backup… open the system's pickers;
  coming back with nothing picked changes nothing. The question closes with Keep waiting or back.
- **Windows:** as W1–W4.

## Checks

```
Approved Search, Quick add, Item and Tags pages plus these, light and dark:
look-alikes 0 new (14 elsewhere: the Item page's W5 and Tags' W6)
contrast fails 0, phone targets under 40 dp 0, size outliers 1 (Quick add's recorded exception)
```

Layout: phone at 320 and 412 dp, normal and twice the text size: nothing cut or covered except the question's dialog;
at 320 dp and twice the text the note runs below the screen and scrolls into view (its text part-cut at the edge).
Windows at 1280 and 1920, normal and twice: nothing cut; the dialog covers the page while open. Against SPEC: R18, R51,
R60 and R61 pass as drawn; R03 (no alarm, no blame, no nagging) as read; R96 as above. One design review
(design-critique-plus); its fixes are in.

## For Task 17 (the build)

- **Data:** an `AppData` call that ends the backup hold without a restore (`startBackups()`: clears `backups_held`,
  keeps the wait for the own log, so earlier changes are still read back), and a mark of it kept beside
  `dismissedNotices` in `Settings` (the kept files it was made for), so "backups go on" says which way.
- **Model:** `SettingsModel.startBackups()`; `SettingsState` gains the backup failure (`backupFailure`), the restore's
  progress (`restoring`) and its failure, and the note's state (held or not, sync folder or none, how backups resumed).
  `dismissNotice()` is refused while backups are held (decision 5). Search's pointer shows while
  `notice?.backupsHeld == true`.
- **Tests, besides the plan's:** Start backups clears the hold and keeps reading the own log; Hide is refused while
  held; a restore of a file that is not a backup leaves the note and shows `restoreNotBackup`; a failing backup shows
  `backupFailed`; several kept files name the newest.

**Built (Task 17).** As above, with these build choices: the file picker returns the file's name with its bytes
(`PickedFile`), so `restoreNotBackup` can name it; a failed backup is kept as `Settings.backupFailedMillis` (set by
`backupIfDue`, cleared by the next backup made or a folder picked), so the phone's background work and the screen see
the same failure; the "backups go on" mark is `Settings.backupsStartedFor`; the extra test tags `notice-icon` and
`settings-column` (Windows) let the tests measure the icon and the column. Fix round 1: the note, its "· new ones
wait" line and Search's pointer follow the backup hold itself, so a kept file deleted while backups wait leaves the
note up (by sync folder, "being read back" or "a backup brings your items back", without the kept-file sentence; a
default pending the owner); Start backups makes a backup at once when a backup folder is set; a backup file that
cannot be read shows `restoreFailed`; a restore's failure goes once the hold ends; a folder no longer used is let go
of (the phone's kept grant). Fix round 5: a recorded backup failure keeps the backup due, so a forced backup that
failed is tried again at the next check; Windows runs the 15/30/60-minute retries only after the first failure since
a backup was made; Start backups marks `backupsStartedFor` only when it ended the hold itself; the hidden-note and
started-backups marks of a kept file that is gone are dropped, so a later damage under the same name starts afresh;
the sync status ignores a round on the old folder that ends after another was picked.

## For the refinement pass

- At 1920 the column leaves most of the window empty (as Search's content width).
- "Stop syncing" and "Stop backups" as ghosts beside outlined buttons: one size, two weights.
- Progress while items are read back ("412 items back so far").
- "Show in folder" for the kept file on Windows.
- A kept file deleted while the app is closed, then a damaged start that reuses its name, finds the old marks (hidden,
  backups started) still there, as no read saw the file gone: not built.
- An old kept file with backups going on (left from an earlier damage) shows the "backups go on" note until hidden;
  accepted for v1 (owner, round 3).
