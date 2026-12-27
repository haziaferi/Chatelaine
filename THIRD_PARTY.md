# Code taken from elsewhere (SPEC R23, R24)

Chatelaine's code is written for Chatelaine. Other projects are read for their ideas and rewritten (R23); none of
their code is copied in.

The one exception is the owner's earlier app (unpublished, Kotlin Multiplatform): the owner's own code, with no
licence file of its own, relicensed GPL-3.0 by the owner as it is taken into Chatelaine (R24, R58). The files below
hold it.

## Copied (R58: "almost unchanged")

Taken in stage 1, pull request 16: only the package and comment references changed.

| File | Holds |
|---|---|
| `core/src/commonMain/kotlin/com/hazia/chatelaine/core/sync/Ids.kt` | random UUID ids |
| `core/src/commonMain/kotlin/com/hazia/chatelaine/core/sync/Stamp.kt` | hybrid logical clock stamps |
| `core/src/commonMain/kotlin/com/hazia/chatelaine/core/sync/Row.kt` | field groups and rows |
| `core/src/commonMain/kotlin/com/hazia/chatelaine/core/sync/Merge.kt` | the merge and the permanent purge registry |
| `core/src/commonTest/kotlin/com/hazia/chatelaine/core/sync/*` | the engine's own tests |

## Adapted (R58: the folder layer)

Taken in stage 1, pull request 18, and adapted: database and group sets passed in, sync tables moved into
Chatelaine's schema, encryption left out. Code added for Chatelaine in the same files (parent-cycle repair, the
sweep after a received deletion, photo row checks) is Chatelaine's own.

| File | Holds |
|---|---|
| `data/src/commonMain/kotlin/com/hazia/chatelaine/data/sync/FolderSync.kt` | per-device logs, snapshots, the outbox, waiting and held lines |
| `data/src/commonMain/kotlin/com/hazia/chatelaine/data/sync/SyncFolder.kt` | the folder interface and atomic writes |
| `data/src/commonMain/kotlin/com/hazia/chatelaine/data/sync/ConflictCopies.kt` | conflict copies found by file-name pattern |
| `data/src/commonMain/kotlin/com/hazia/chatelaine/data/sync/LineSeal.kt` | the seam where encryption would go (plain lines in v1) |
| `data/src/commonMain/kotlin/com/hazia/chatelaine/data/sync/LineGuard.kt` | far-future lines held |
| `data/src/jvmCommon/kotlin/com/hazia/chatelaine/data/DeviceId.kt` | this device's id |
| `data/src/desktopTest/kotlin/com/hazia/chatelaine/data/sync/FolderSyncTest.kt` | the folder layer's tests, with Chatelaine's cases added |

Checked by `tools/third_party_check.py`, in CI beside the publish check: every file listed here is in the repository.
Not checked: that no other file came from the earlier app (R23's acceptance). That app is private, so no script here can
tell; the list was written from the pull requests' descriptions on 2026-12-05.
