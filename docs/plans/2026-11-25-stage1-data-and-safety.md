# Stage 1, data and safety: implementation plan

**Goal:** the data model, the local database, change-file sync between two devices and backup, closing stage 1 when its round-trip tests pass: export → import, two-device sync with conflicts, and a corrupted database kept, not deleted (SPEC R100).
**Approach:** a new Kotlin Multiplatform project at the repository root. The earlier app's sync engine is copied into `:core` almost unchanged and its folder layer is adapted into `:data` (R58), without its encryption. Room KMP holds the data (R49), one sync group per user-visible field (R55). Backups reuse the sync record format, so a restore merges like another device (R61).
**Stack:** Kotlin 2.4.10, Compose Multiplatform 1.12.0 (app shells only), AGP 9.3.2, Gradle 9.7.1, JDK 21, Room 2.8.4 with KSP 2.3.11, androidx.sqlite 2.7.0, kotlinx-coroutines 1.11.0, kotlinx-serialization-json 1.11.0, kotlinx-datetime 0.7.1; tests with kotlin.test, kotlinx-coroutines-test, JUnit 4 `TemporaryFolder`, Robolectric for Android host tests.
**Spec:** `SPEC.md`, rules R12–R14, R25–R61, R111, R151, R152; stage plan R100.
**Carry out with:** `dev-engineering-suite:plan-runner`; tick each step as it is done.

## Applies to every task

- Package `com.hazia.chatelaine` (R12); minSdk 33, compileSdk 37 (R13); code shared by default, platform code only for file access here (R14).
- "The earlier app" is the owner's own app whose sync code R58 takes over. Its location is `$EARLIER`, and the names to replace in copied files are listed in a private note outside this repository. Its name, its path and its package never appear in this repository: after every copy, `grep -rni` for its name over the copied folders prints nothing, and `python tools/publish_check.py .` passes.
- Not taken over from the earlier app: line and database encryption, the key folder, the app lock, its settings backup, its profile and bin tables. A `LineSeal` seam stays so encryption can be added later.
- Record ids are random UUIDs from `Ids.new()` (R52; R58's ULID wording is corrected in Task 1).
- No screens: screens start at stage 2 (R93). The app shells and the debug harness of Task 14 are not product screens.
- Every user-visible field is its own sync group (R55); every group keeps its losing value (R54).
- Changes land by pull request with `publish-check` and CodeQL green, squash-merged on the owner's go-ahead (README). One PR per task group: Task 1; Tasks 2–3; Task 4; Tasks 5–9; Tasks 10–12; Task 13; Task 14.
- Commands run from the repository root in Git Bash (`./gradlew`); `local.properties` (git-ignored) names the Android SDK with `sdk.dir` in forward slashes.
- Android runs on the owner's phone (its adb serial is in the private note), not an emulator.

## Already failing before this plan

There is no app code yet, so no tests exist to fail. `python tools/purpose_map.py --selftest` and `python tools/publish_check.py .` pass on `main`.

## Cases to watch

- Two devices edit the same field at the same hybrid clock time: the higher device id wins, deterministically, and the other value is kept (Task 4, `SyncCasesTest`).
- A tag set as its own ancestor, or a place moved inside its own descendant, is refused with `IllegalArgumentException`, not saved (Tasks 6, 7).
- A record whose parent has not arrived yet waits and is applied on the next import, not dropped (Task 10).
- A record stamped more than a day in the future is held back (`FUTURE_LIMIT_MILLIS = 86_400_000`, Task 10).
- A half-written log file (a `.tmp-` name) is never read (Task 10).
- A sync-tool conflict copy (`.sync-conflict-` in the name) is merged and then deleted, never read twice (Task 10).
- A photo whose bytes are already in `blobs/` under the same hash is not written again (Task 11).
- A database file that fails to open is renamed aside with the suffix `.unopenable`, and a new empty database opens; the old file is still on disk (Task 5).
- A backup restored onto a device that edited the same field afterwards keeps the newer edit (Task 13).
- The eighth daily backup removes the oldest, so seven remain (Task 13).
- Deleting a place with 1,000 items moves every item in one transaction (Task 7).

## Questions for you

- **The debug harness (Task 14).** The manual sync run needs a way to add, edit and list items on each device. Planned as a debug-only tool: a desktop command line and an Android debug-build activity with plain controls, neither shipped in release builds (provisional). If it should be something else, Task 14 changes.
- **API 33.** The stage 0 spike ran on API 34 and 36, and no API 33 device or emulator exists here. Planned: skip, and keep R102's "Not checked: an API 33 device" (provisional). Creating an API 33 emulator costs 4–14 GB of disk and needs your go-ahead first.
- **Turning off CodeQL's default setup (Task 3).** The advanced workflow replaces the default setup, which is a repository setting. Planned: you switch it off in the repository's Code security settings when Task 3's PR is ready.

---

### Task 1: Record the stage 1 decisions in the SPEC

**Files:** change `SPEC.md`, `SPEC-history.md`
**Depends on:** none
**Provides:** R58 and R60 as the owner decided on 2026-11-25

- [ ] In R58's Values: the `:core` row holds "random UUID ids" instead of "ULID ids"; add a row "Line and database encryption | not taken over in v1; a seam is kept".
- [ ] In R60, add Values: one zip per backup holding every record as JSON lines with its sync stamps and the photos by hash; automatic, once a day, the last 7 kept; the manual export writes the same format.
- [ ] Add history rows for R58 and R60; refresh both lines in the acceptance list by hand (`--write-index` leaves their text stale).
- [ ] Run the spec checker (`speccheck.py SPEC.md`). Expected: `0 BLOCK, 0 ASK, 0 REPORT`.
- [ ] Commit: "SPEC R58, R60: UUID ids, no encryption in v1, backup format".

### Task 2: Project skeleton

**Files:** create `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `core/build.gradle.kts`, `data/build.gradle.kts`, `androidApp/build.gradle.kts`, `desktopApp/build.gradle.kts`, `core/src/commonTest/kotlin/com/hazia/chatelaine/core/SmokeTest.kt`, `data/src/desktopTest/kotlin/com/hazia/chatelaine/data/SmokeTest.kt`, `androidApp/src/main/AndroidManifest.xml`, `androidApp/src/main/kotlin/com/hazia/chatelaine/MainActivity.kt`, `desktopApp/src/main/kotlin/com/hazia/chatelaine/Main.kt`; change `.gitignore`
**Depends on:** none
**Provides:** modules `:core` (KMP: `android` library with `withHostTest{}`, `jvm("desktop")`, a `jvmShared` source set), `:data` (same targets plus KSP and Room, `room.schemaLocation = "$projectDir/schemas"`), `:androidApp` (`applicationId "com.hazia.chatelaine"`), `:desktopApp`; the version catalogue with the Stack's versions

- [ ] `rootProject.name = "chatelaine"`. Copy the Gradle wrapper from `spike/kmp/` with its pinned distribution checksum. `jvmToolchain(21)` in every module. The build files follow `$EARLIER`'s `core/build.gradle.kts` and `data/build.gradle.kts` (targets, `jvmShared`/`jvmCommon` source sets, `kspAndroid`/`kspDesktop` room-compiler, `kspKotlinDesktop mustRunAfter kspAndroidMain`), minus SQLCipher and commons-compress.
- [ ] Each smoke test asserts one true thing about its module (`assertEquals("chatelaine", CoreInfo.NAME)`; `:data` opens nothing yet and asserts `ChatelaineDatabase` is not referenced, so it only proves the module compiles and tests run).
- [ ] The shells show one line of text and nothing else (no screens before stage 2, R93).
- [ ] `.gitignore`: `build/`, `.gradle/`, `local.properties`, `*.apk`, `.kotlin/`.
- [ ] Run `./gradlew :core:desktopTest :data:desktopTest`. Expected: `BUILD SUCCESSFUL`, 2 tests passed.
- [ ] Run `./gradlew :androidApp:assembleDebug :desktopApp:jar`. Expected: `BUILD SUCCESSFUL`.
- [ ] Run `python tools/publish_check.py .`. Expected: `0 finding(s)`.
- [ ] Commit: "Stage 1 skeleton: :core, :data and the app shells".

### Task 3: CI build and Kotlin CodeQL

**Files:** create `.github/workflows/build.yml`, `.github/workflows/codeql.yml`
**Depends on:** Task 2
**Provides:** the `build` check; CodeQL with `actions`, `python` and `java-kotlin`

- [ ] `build.yml`: on pull request and push to `main`; `permissions: contents: read`; JDK 21 (Temurin) and Gradle set up with actions pinned by commit hash, as `publish-check.yml` pins its action; runs `./gradlew --no-daemon :core:desktopTest :data:desktopTest :data:testAndroidHostTest :androidApp:assembleDebug`.
- [ ] `codeql.yml`: advanced setup with languages `actions` and `python` in build mode `none`, and `java-kotlin` in build mode `manual`, whose build step runs `./gradlew --no-daemon :core:compileKotlinDesktop :data:compileKotlinDesktop :androidApp:compileDebugKotlin`, so Android and desktop code are both analysed.
- [ ] Open the PR (with Task 2). Ask the owner to switch off CodeQL's default setup (see Questions). Expected: the checks `build`, `scan`, `Analyze (java-kotlin)`, `Analyze (python)` and `Analyze (actions)` all pass.
- [ ] Commit: "CI: Gradle build and CodeQL for Kotlin".

### Task 4: Sync engine in `:core`

**Files:** create in `core/src/commonMain/kotlin/com/hazia/chatelaine/core/`: `CoreInfo.kt`, `sync/Ids.kt`, `sync/Stamp.kt`, `sync/Row.kt`, `sync/Merge.kt`; in `core/src/commonTest/kotlin/com/hazia/chatelaine/core/sync/`: `ClockAndIdTest.kt`, `Device.kt`, `KeepLoserMergeTest.kt`, `ResolutionTest.kt`, `SyncCasesTest.kt`, `LessonsTest.kt`
**Depends on:** Task 2
**Provides:** `object Ids { fun new(): String }`; `data class Stamp(val hlc: Long, val device: String) : Comparable<Stamp>`; `class HybridClock(device: String, wallMillis: () -> Long, last: Long = 0)` with `tick(): Stamp`, `observe(s: Stamp)`; `data class Group(val stamp: Stamp, val values: Map<String, Any?>, val settles: Stamp? = null)`; `data class Row(val table: String, val id: String, val groups: Map<String, Group>)` with `edit`, `set`, `newest`; `interface SyncStore`; `class Merger(clock: HybridClock, askGroups: Set<String>, keepLoserGroups: Set<String> = emptySet())` with `created`, `added`, `purge`, `import(store, rows, purges)`, `keepMine`, `takeTheirs`, `settle`, `keepBoth`

- [ ] Copy the five main files and five test files from `$EARLIER`'s `core` (`sync/` and `CoreInfo.kt`), replacing the names the private note lists; `CoreInfo.NAME = "chatelaine"`. Do not copy `crypto/` or `lock/`.
- [ ] Write `LessonsTest` for R59's two engine lessons:

```kotlin
@Test fun replayedVersionNoNewerThanBaseIsIgnored()  // import the same Row twice, then an older copy: store unchanged after the second and third
@Test fun purgedRowNeverComesBack()                 // purge id on A, import B's older Row with that id: store.row(id) == null, purge registry still holds it
```

- [ ] Run `./gradlew :core:desktopTest --tests '*LessonsTest*'`. Expected: both pass; if one fails, the copied `Merger` lacks the lesson and is fixed in `Merge.kt`.
- [ ] Run `./gradlew :core:desktopTest`. Expected: every test passes, the ten cases of `SyncCasesTest` included.
- [ ] Run the name check and `python tools/publish_check.py .`. Expected: no output, `0 finding(s)`.
- [ ] Commit: "Sync engine from the earlier app (R58): ids, clock, groups, merge".

### Task 5: Database, its opening and recovery

**Files:** create in `data/src/commonMain/kotlin/com/hazia/chatelaine/data/`: `ChatelaineDatabase.kt`, `DatabaseRecovery.kt`, `SchemaTriggers.kt`, `sync/SyncDao.kt`; in `data/src/jvmCommon/kotlin/.../data/`: `OpenDatabase.kt`, `SetAside.kt`; `data/src/androidMain/.../data/KeepFileOnCorruptionDriver.kt`, `OpenDatabase.android.kt`; `data/src/desktopMain/.../data/OpenDatabase.desktop.kt`; tests `data/src/desktopTest/.../data/DatabaseRecoveryTest.kt`, `data/src/androidHostTest/.../data/KeepFileOnCorruptionDriverTest.kt`
**Depends on:** Task 4
**Provides:** `@Database(version = 1, exportSchema = true) abstract class ChatelaineDatabase : RoomDatabase` with `syncDao(): SyncDao`; `const val DATABASE_NAME = "chatelaine.db"`; `fun <T> openOrRecover(build: () -> T, probe: (T) -> Unit, close: (T) -> Unit, setAside: () -> File, isUnopenable: (Throwable) -> Boolean): DatabaseOpen<T>`; `const val UNOPENABLE_SUFFIX = ".unopenable"`; the sync tables `purge_registry`, `clock`, `sync_base`, `sync_ask`, `sync_read`, `sync_outbox`, `sync_tables`, `sync_waiting`, `sync_lost`

- [ ] Copy these files from `$EARLIER`'s `data`, renamed; drop `Profile`, `BlobRef` and SQLCipher; `KeepFileOnCorruptionDriver` is the Android driver for every open (R50), `BundledSQLiteDriver()` the desktop one.
- [ ] Write the tests first:

```kotlin
@Test fun corruptFileIsSetAsideAndKept()        // write 4 KiB of garbage as chatelaine.db; open: DatabaseOpen.recovered, a new empty db opens,
                                                // and chatelaine.db.unopenable exists with the same 4 KiB (R50)
@Test fun androidDriverNeverDeletesACorruptFile() // host test: open garbage through KeepFileOnCorruptionDriver; the file is still there, unchanged
@Test fun outboxTriggersExistAfterOpen()        // open, list sqlite_master triggers: one insert/update/delete trigger per synced table
```

- [ ] Run `./gradlew :data:desktopTest --tests '*DatabaseRecoveryTest*'`. Expected first: fails to compile (`Unresolved reference: openOrRecover`); after the copy: passes.
- [ ] Run `./gradlew :data:testAndroidHostTest --tests '*KeepFileOnCorruptionDriverTest*'`. Expected: passes.
- [ ] Commit: "Database opening and recovery (R48, R49, R50)".

### Task 6: Items, tags and their rules

**Files:** create `data/src/commonMain/.../data/model/Item.kt`, `model/Tag.kt`, `model/TagKind.kt`, `model/ItemTag.kt`, `LocalWrites.kt`, `Inventory.kt`; test `data/src/desktopTest/.../data/ItemTagTest.kt`; change `ChatelaineDatabase.kt`
**Depends on:** Task 5
**Provides:** tables and groups:
- `item`: groups `name`, `notes`, `quantity` (values `count: Long?`, `approx: Boolean`), `place` (`placeId: String?`), `away` (`away: Boolean`), `photoOutdated` (`outdated: Boolean`);
- `tag`: groups `name`, `parent` (`parentId: String?`), `kind` (`kind: String?`), `keptTogether` (`kept: Boolean`, `homePlaceId: String?`), `module` (`moduleKey: String?`, R151), `suggested` (`suggested: Boolean`, R39);
- `item_tag`: one row per pair, groups `link` (`itemId`, `tagId`);
- `tag_kind`: groups `name`, `order` (R37, R47); a new database holds the five of R38: function, project, season, place-like, other.

`class LocalWrites(db: ChatelaineDatabase, clock: HybridClock)` (copied, `edit(table, id, group, changes)`); `class Inventory(db: ChatelaineDatabase, writes: LocalWrites)` with:
- `addItem(name: String): String`, `rename(itemId, name)`, `setNotes(itemId, notes)`, `setQuantity(itemId, count: Long?, approx: Boolean)`, `splitItem(itemId, parts: Int): List<String>` (R28), `state(itemId): ItemState`, `setAway(itemId, away: Boolean)`;
- `addTag(name: String, parentId: String? = null): String`, `setParent(tagId, parentId: String?)`, `setKind(tagId, kindId: String?)`, `tag(itemIds: List<String>, tagId)`, `untag(itemIds: List<String>, tagId)`, `suggestTag(itemId, name): String`, `acceptSuggestion(itemId, tagId)`, `deleteItem(itemId)`, `deleteTag(tagId)`;
- `addKind(name): String`, `renameKind(kindId, name)`, `deleteKind(kindId)` (its tags keep no kind);
- `enum class ItemState { UNPLACED, PLACED, AWAY }` (R30; "lent" comes with lending).

- [ ] Write the tests first, in `ItemTagTest`:

```kotlin
@Test fun itemExistsWithNameOnlyAndIsUnplaced()   // addItem("scale remover"): state UNPLACED (R25, R29, R30)
@Test fun splitThreeHeadphonesIntoThree()         // quantity 3 → splitItem(id, 3): three items, quantity 1 each (R28)
@Test fun tagHasOneParentAndNoCycles()            // setParent(a, b); setParent(b, a) throws IllegalArgumentException (R35)
@Test fun bulkTagAndUntagInOneCall()              // tag(3 ids, redSkirt): each carries it; untag(3 ids): none does (R05)
@Test fun deletingTagMovesSubTagsUp()             // sewing > red skirt, sewing under crafts: deleteTag(sewing) → red skirt under crafts; items keep their other tags (R152)
@Test fun deletingModuleTagHidesNotDeletesValues() // tag with moduleKey "pantry": deleteTag keeps its field values in field_value, hidden (R152, R151)
@Test fun deletedItemIsPurged()                   // deleteItem(id): row gone, id in purge_registry
@Test fun newDatabaseHasTheFiveDefaultKinds()     // function, project, season, place-like, other, in that order; each can be renamed and removed (R38, R47)
@Test fun acceptedSuggestionLooksLikeAUserTag()  // suggestTag(item, "PC") is suggested; acceptSuggestion: same as a tag the user added (R39)
```

- [ ] Run `./gradlew :data:desktopTest --tests '*ItemTagTest*'`. Expected: fails to compile (`Unresolved reference: Inventory`).
- [ ] Write the tables, the Room DAOs and `Inventory`; each table is registered in `syncedTables()` with its group names.
- [ ] Run the same command. Expected: 9 passed.
- [ ] Commit: "Items and tags (R25, R28, R30, R34, R35, R37–R39, R152)".

### Task 7: Places and sites

**Files:** create `data/src/commonMain/.../data/model/Place.kt`, `model/PlaceTag.kt`; test `PlaceTest.kt`; change `Inventory.kt`, `ChatelaineDatabase.kt`
**Depends on:** Task 6
**Provides:** table `place`: groups `name`, `parent` (`parentId: String?`), `site` (`isSite: Boolean`), `notes`, `size` (`size: String?`), `mapPosition` (`x: Double?`, `y: Double?`); table `place_tag` (groups `link`). `Inventory.addPlace(name: String, parentId: String? = null, isSite: Boolean = false): String`, `movePlace(placeId, parentId: String?)`, `placeItem(itemId, placeId: String?)`, `moveItems(itemIds: List<String>, placeId)`, `contents(placeId): PlaceContents` (`items`, `places`), `path(placeId): List<String>` (root first), `deletePlace(placeId)`, `tagPlace(placeId, tagId)`, `setKeptTogether(tagId, kept: Boolean, homePlaceId: String?)`, `awayFromHome(tagId): List<String>` (items carrying the tag, or a sub-tag, placed outside the home or its sub-places, R36)

- [ ] Write the tests first:

```kotlin
@Test fun placesNestToAnyDepth()              // house › floor › bedroom › chest › drawer › partition: path(partition) has 6 names (R32)
@Test fun placeCannotMoveIntoItsDescendant()  // movePlace(house, drawer) throws IllegalArgumentException
@Test fun itemInBoxIsListedUnderTheBox()       // placeItem(clip, box): contents(box).items == [clip]; an item id passed as parentId throws (R111)
@Test fun movingIntoOrOutOfPlaceRaisesOutdated() // place has a photo; placeItem into it → place's contents photo outdated; item's too (R31)
@Test fun deletingPlaceMovesContentsUp()      // delete drawer: its items and partitions now in the chest (R152)
@Test fun deletingSiteLeavesItemsUnplacedKeepsPlaces() // site with an item and a room: item UNPLACED, room kept with no parent (R152)
@Test fun deletingPlaceWithThousandItemsIsOneTransaction() // 1,000 items: all moved, one outbox batch
@Test fun keptTogetherTagListsItemsAwayFromHome() // "winter" kept together, home = storage box: an item in the closet is away, one in the box's partition is not (R36)
```

- [ ] Run `./gradlew :data:desktopTest --tests '*PlaceTest*'`. Expected: fails to compile.
- [ ] Write the code; then the same command. Expected: 8 passed.
- [ ] Commit: "Places, sites and kept-together homes (R32, R33, R36, R111, R152)".

### Task 8: Photos and regions

**Files:** create `data/src/commonMain/.../data/model/Photo.kt`, `model/PhotoRegion.kt`; test `PhotoTest.kt`; change `Inventory.kt`, `ChatelaineDatabase.kt`
**Depends on:** Task 7
**Provides:** table `photo`: groups `owner` (`itemId: String?`, `placeId: String?`, exactly one set), `blob` (`hash: String`, 64 hex chars, R56), `taken` (`takenAt: Long`); table `photo_region`: groups `area` (`x`, `y`, `w`, `h` as fractions 0..1), `target` (`itemId`). `Inventory.addPhoto(ownerItemId: String?, ownerPlaceId: String?, hash: String): String` (clears the owner's outdated flag, R31), `addRegion(photoId, x, y, w, h, itemId): String`, `itemAt(photoId, x, y): String?`

- [ ] Write the tests first:

```kotlin
@Test fun photoBelongsToItemOrPlaceNotBoth()  // both owners or neither throws (R41)
@Test fun regionOpensItsItem()                // region 0.1,0.1,0.2,0.2 → itemAt(photo, 0.15, 0.15) == item; 0.9,0.9 → null (R41)
@Test fun newPhotoClearsOutdatedFlag()        // edit item → outdated; addPhoto → not outdated (R31)
@Test fun deletingItemDeletesItsPhotos()      // deleteItem: its photo rows purged (R152)
```

- [ ] Run `./gradlew :data:desktopTest --tests '*PhotoTest*'`. Expected: fails to compile; after the code, 4 passed.
- [ ] Commit: "Photos and settled-area regions (R31, R41)".

### Task 9: Custom fields, presets and history

**Files:** create `data/src/commonMain/.../data/model/FieldDef.kt`, `model/FieldAttach.kt`, `model/FieldValue.kt`, `Fields.kt`, `Presets.kt`, `History.kt`; tests `FieldsTest.kt`, `HistoryTest.kt`; change `ChatelaineDatabase.kt`
**Depends on:** Task 8
**Provides:**
- `enum class FieldType { TEXT, NUMBER, DATE, CHOICE, CHECKBOX, LINK, WEB_LINK }` (R44);
- table `field_def`: groups `name`, `type`, `unit` (`unit: String?`), `multi` (`multi: Boolean`), `options` (JSON list of `{id, name}`), `preset` (`module: String?`, `key: String?`), `hidden`;
- table `field_attach`: groups `target` (`tagId: String?` or `itemId: String?` or `wishId: String?`, or `everyItem: Boolean`);
- table `field_value`: groups `value` (`ownerId`, `defId`, `json`);
- `class Fields(db, writes)` with `define(name, type, unit: String? = null, multi: Boolean = false, options: List<String> = emptyList()): String`, `attachToTag(defId, tagId)`, `attachToItem(defId, itemId)`, `fieldsFor(itemId): List<FieldDef>` (tags and their ancestors, R46), `set(ownerId, defId, value: FieldInput)`, `renameOption(defId, optionId, name)`;
- `sealed interface FieldInput` with `Text(s)`, `Number(n: Double, unit: String?)`, `Date(year: Int, month: Int, day: Int?)`, `Choice(optionIds: List<String>)`, `Check(on: Boolean)`, `Link(ids: List<String>)`, `Web(url: String)`;
- `object Presets { val ALL: List<PresetDef> }` holding R45's fourteen rows, with `fixedChoices` true for the counting unit and laundry;
- `class History(db, writes)` with `overwritten(table, id, group): List<LostValue>`, `restore(lost: LostValue)` (R54).

- [ ] Write the tests first:

```kotlin
@Test fun eachTypeSurvivesItsRoundTrip()        // one field of each FieldType on an item and on a place: set, read back equal (R44)
@Test fun monthOnlyDateStaysMonthOnly()        // Date(2027, 4, null) reads back with day == null (R44)
@Test fun renamedChoiceKeepsItsId()            // renameOption: the stored value still names the same option id (R44, R122)
@Test fun tagFieldReachesSubTagItems()          // size on "wearable"; item tagged only "shoes" inside "wearable": fieldsFor(item) has size (R46)
@Test fun fieldOnOneItemOnlyThere()             // attachToItem(a): fieldsFor(b) lacks it (R46)
@Test fun presetsMatchR45()                     // Presets.ALL has 14 rows; counting unit choices grams, millilitres, pieces, packs, fixed (R45)
@Test fun fixedChoicesCanBeRenamedNotRemoved()  // removing a counting unit choice throws; renaming works (R45)
```

and in `HistoryTest`:

```kotlin
@Test fun overwrittenValueCanBeRestored()       // A sets name "clip", B later "hair clip": after merge, overwritten(name) holds "clip"; restore → "clip" (R54)
@Test fun everyUserVisibleGroupKeepsItsLoser()  // for each synced table, each group in keepLoserGroups (R55)
```

- [ ] Run `./gradlew :data:desktopTest --tests '*FieldsTest*' --tests '*HistoryTest*'`. Expected: fails to compile; after the code, 9 passed.
- [ ] Commit: "Custom fields, presets and history (R43–R47, R54, R55)".

### Task 10: Folder sync

**Files:** create in `data/src/commonMain/.../data/sync/`: `FolderSync.kt`, `SyncFolder.kt`, `RowTable.kt`, `Records.kt`, `StagedStore.kt`, `LineGuard.kt`, `LineSeal.kt`, `ConflictCopies.kt`; `data/src/jvmCommon/.../data/sync/DirectorySyncFolder.kt`, `.../data/DeviceId.kt`; tests in `data/src/desktopTest/.../data/sync/`: `World.kt`, `SyncthingDouble.kt`, `FolderSyncTest.kt`
**Depends on:** Task 9
**Provides:** `FolderSync(db, folder: SyncFolder, device: String, clock, tables: Map<String, RowTable>, seal: LineSeal = PlainLines, wallMillis, segmentBytes = 16 * 1024, snapshotEvery = 64)` with `import(): ImportReport` and `export()`; `data class ImportReport(val changed: Int, val skipped: Int, val waiting: Int = 0)`; `interface SyncFolder` (`list`, `size`, `read`, `replace` atomic, `delete`); `interface LineSeal { fun seal(b: ByteArray): String; fun open(line: String): ByteArray? }` and `object PlainLines : LineSeal`; `object ConflictCopies { val PATTERNS = listOf(".sync-conflict-"); fun isCopy(name: String): Boolean }` (R57); `fun deviceId(file: File, now: () -> Long): String`; `EntityTable<E>` adapters for every table of Tasks 6–9

- [ ] Copy the files from `$EARLIER`'s `data/.../sync/` and `jvmCommon`, renamed; the cipher parameter becomes `LineSeal`, with `PlainLines` writing UTF-8 text; the conflict-copy pattern moves into `ConflictCopies`, the only tool-specific code (R57).
- [ ] Write `FolderSyncTest` first, with two devices from `World`:

```kotlin
@Test fun itemAddedOnAAppearsOnB()                      // A adds "scale remover", export; B import: B lists it (R51)
@Test fun sameFieldEditedOnBothLaterWinsLoserKept()       // A renames at t=1, B at t=2: both show B's; A's name in History (R54)
@Test fun differentFieldsOnBothBothSurvive()              // A edits notes, B edits quantity: both edits on both (R55)
@Test fun childBeforeParentWaitsThenApplies()              // B receives item placed in a place not yet arrived: waiting = 1; next import: placed
@Test fun conflictCopyIsMergedAndDeleted()                 // a "log-000001.sync-conflict-x.jsonl" beside the log: its lines merge, file gone
@Test fun tempFilesAreNeverRead()                          // a ".tmp-" file in the device folder: import ignores it
@Test fun lineFromTheFarFutureIsHeldBack()                 // stamp now + 2 days: skipped = 1
@Test fun segmentsRollAt16KiBAndSnapshotEvery64()          // write until 65 segments: a snapshot file exists, logs before it are compacted
@Test fun noDatabaseFileIsEverInTheFolder()                // after sync, no file ending in .db under the folder (R53)
@Test fun recoveredDatabaseRereadsItsOwnFolderFiles()      // corrupt A's db, reopen recovered: A's own items come back from its folder (R59)
@Test fun exportReadsTheOutbox()                           // three local writes: outbox has 3 rows; export empties it (R59)
```

- [ ] Run `./gradlew :data:desktopTest --tests '*FolderSyncTest*'`. Expected: fails to compile; after the code, 11 passed.
- [ ] Run the name check and `python tools/publish_check.py .`. Expected: no output, `0 finding(s)`.
- [ ] Commit: "Folder sync from the earlier app, adapted (R51, R53, R57, R58, R59)".

### Task 11: Photos in the sync folder

**Files:** create `data/src/commonMain/.../data/blob/BlobStore.kt`, `blob/BlobSync.kt`, `blob/Blobs.kt`; `data/src/jvmCommon/.../data/blob/DirectoryBlobStore.kt`; test `BlobSyncTest.kt`
**Depends on:** Task 10
**Provides:** `interface BlobStore`, `value class BlobName` (`^[0-9a-f]{64}$`, SHA-256 of the bytes); `class Blobs(db, store)` with `add(bytes: ByteArray): String` (returns the hash) and `read(hash): ByteArray?`; `BlobSync(db, folder, store, wallMillis).exchange()` reading `photo` rows instead of the earlier app's blob table, folder `blobs/`

- [ ] Write the tests first:

```kotlin
@Test fun photoTravelsAsFileNamedByItsHash()  // A adds a photo; sync; folder has blobs/<sha256>; B reads the same bytes (R56)
@Test fun sameBytesAreNotWrittenTwice()       // two photos with equal bytes: one file in blobs/
@Test fun unreferencedBlobGoesAfterGracePeriod() // photo deleted; after 30 days of wall time, its blob is removed
```

- [ ] Run `./gradlew :data:desktopTest --tests '*BlobSyncTest*'`. Expected: fails to compile; after the code, 3 passed.
- [ ] Commit: "Photos stored by hash in the sync folder (R56)".

### Task 12: Android folder access and the device id

**Files:** create `data/src/androidMain/.../data/sync/SafSyncFolder.kt`; `androidApp/src/main/res/xml/backup_rules.xml`, `androidApp/src/main/res/xml/data_extraction_rules.xml`; change `androidApp/src/main/AndroidManifest.xml`; tests `data/src/androidHostTest/.../data/sync/SafSyncFolderTest.kt`, `androidApp/src/test/kotlin/com/hazia/chatelaine/BackupRulesTest.kt`
**Depends on:** Task 10
**Provides:** `SafSyncFolder(context, treeUri)` implementing `SyncFolder` through the Storage Access Framework, writing a `.tmp-` file and renaming it; the device-id file `device-id` excluded from Android Auto Backup (R59)

- [ ] Copy `SafSyncFolder` from `$EARLIER`, renamed, without its sealing and its `.stignore` text.
- [ ] Write the tests first:

```kotlin
@Test fun replaceIsAtomicThroughATempName()   // Robolectric document provider: during replace, no file under the final name until complete
@Test fun deviceIdFileIsExcludedFromBackup()  // parse both XML files: each excludes "device-id" (R59)
```

- [ ] Run `./gradlew :data:testAndroidHostTest --tests '*SafSyncFolderTest*' :androidApp:testDebugUnitTest --tests '*BackupRulesTest*'`. Expected: fails first; after the code, 2 passed.
- [ ] Commit: "Android sync folder and device id outside Auto Backup (R59)".

### Task 13: Backup, export, restore and roll back

**Files:** create `data/src/commonMain/.../data/backup/Backup.kt`, `backup/BackupSchedule.kt`; `data/src/jvmCommon/.../data/backup/ZipBackup.kt`; `androidApp/src/main/kotlin/com/hazia/chatelaine/BackupWorker.kt`; test `data/src/desktopTest/.../data/backup/BackupTest.kt`
**Depends on:** Task 11
**Provides:** `class Backup(db, blobs, clock, merger)` with `write(target: SyncFolder, now: Long): String` (file `chatelaine-backup-YYYY-MM-DD.zip`: `records.jsonl` in `RecordCodec` lines with stamps, `purges.jsonl`, `blobs/<hash>`), `prune(target, keep: Int = 7)`, `restore(zip: ByteArray): ImportReport` (merges through `Merger.import`, R61), `rollBack(zip: ByteArray)` (writes each differing value as a new local edit, so the replaced state stays in History); `object BackupSchedule { fun due(lastMillis: Long?, now: Long): Boolean }` (24 hours); `BackupWorker` (WorkManager, periodic 24 h); the manual export calls `write` to a folder the user picks (R60)

- [ ] Write the tests first:

```kotlin
@Test fun exportThenImportGivesTheSameInventory()      // 20 items, 5 places, 6 tags, 3 photos, fields: export; import into an empty db: every record and blob equal (R60, stage 1 gate)
@Test fun restoreKeepsEditsNewerThanTheBackup()         // backup; then rename item on A and on B; restore on A, sync: both show the newer names (R61)
@Test fun rollBackIsAChangeAndCanBeUndone()             // backup; edit; rollBack: old value back, the edit in History; restore that edit: back again (R61)
@Test fun sevenBackupsAreKept()                         // write on 8 days: 7 files remain, the oldest gone (R60)
@Test fun backupIsDueAfter24Hours()                     // due(null, t) true; due(t, t + 23h) false; due(t, t + 24h) true
```

- [ ] Run `./gradlew :data:desktopTest --tests '*BackupTest*'`. Expected: fails to compile; after the code, 5 passed.
- [ ] Commit: "Backup, export, restore and roll back (R60, R61)".

### Task 14: Round trips on real devices, and the stage gate

**Files:** create `desktopApp/src/main/kotlin/com/hazia/chatelaine/Harness.kt`, `androidApp/src/debug/kotlin/com/hazia/chatelaine/HarnessActivity.kt`, `androidApp/src/debug/AndroidManifest.xml`, `docs/evidence/stage1-sync.md`, `data/src/desktopTest/.../data/StageGateTest.kt`; change `SPEC.md` (Evidence on R55, R57, R102), `SPEC-history.md`; delete `spike/kmp/`
**Depends on:** Task 13
**Provides:** the debug harness (provisional, see Questions): desktop `chatelaine-harness add <name> | edit <id> <name> | list | sync <folder> | backup <folder>`; the Android debug activity with the same five actions; the stage 1 evidence. (Since stage 2's gap fixes the desktop harness lives in its own source set, `desktopApp/src/harness/kotlin/…/Harness.kt`, and runs with `./gradlew :desktopApp:harness --args="…"`.)

- [ ] Write `StageGateTest`, the three round trips of R100 in one class, each calling the tests' helpers from Tasks 5, 10 and 13 end to end: `exportImport()`, `twoDeviceSyncWithConflicts()` (two devices, ten conflicting edits, both converge and every loser is in History), `corruptedDatabaseIsKept()`.
- [ ] Run `./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest :androidApp:testDebugUnitTest`. Expected: `BUILD SUCCESSFUL`, no failures.
- [ ] Manual run on real devices: the PC and the owner's phone share a folder through Syncthing on the PC and Syncthing-Fork on the phone. Add 50 items on each side, edit the same 10 names on both while offline, reconnect. Expected: both list the same 100 items, and each of the 10 names shows the later edit with the other in History. Record the times and the folder's size before and after in `docs/evidence/stage1-sync.md`, including the change logs' growth per edit (R55's open measure).
- [ ] Add Evidence lines: R55 (log growth), R57 (Syncthing-Fork run), R102 (API 33 still not checked, unless the owner approved an emulator). Run the spec checker. Expected: `0 BLOCK, 0 ASK, 0 REPORT` (an ASK on an owner rule is confirmed with the owner).
- [ ] Delete `spike/kmp/`; `docs/evidence/stage0-kmp.md` stays.
- [ ] Run `python tools/publish_check.py .`. Expected: `0 finding(s)`.
- [ ] Commit: "Stage 1 gate: round trips, real-device sync evidence".

## Proof for the whole plan

- `./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest :androidApp:testDebugUnitTest :androidApp:assembleDebug :desktopApp:jar` ends in `BUILD SUCCESSFUL` with no failing test.
- `StageGateTest` passes: export → import, two-device sync with conflicts, a corrupted database kept (R100's stage 1 gate).
- `docs/evidence/stage1-sync.md` records the real-device Syncthing run with both devices converged.
- The pull request checks `build`, `scan` and CodeQL (`actions`, `python`, `java-kotlin`) pass; the earlier app's name appears nowhere in the repository.

## Progress

- Run started 2026-11-25 from `24453b5` (main), subagent mode.
- User decided before Task 1: one branch per PR group, each from the previous group's branch, PRs opened as soon as their checks pass; Task 2's `:data` smoke test reads `CoreInfo.NAME` through `:core`; Task 10 also copies the earlier app's folder-sync and folder tests (not the encrypted one) and checks old-log handling against its code; the run stops for the owner at Task 3 (CodeQL default setup), Task 14 (Syncthing-Fork run) and each merge.
- Task 1: done — commit 6a7fcc6 on stage1/1-spec, PR #14 — speccheck → 0 BLOCK, 2 ASK (approved), 0 REPORT
- Task 2: done — commits 08866c7..df85fe1 on stage1/2-skeleton — `./gradlew :core:desktopTest :data:desktopTest :androidApp:assembleDebug :desktopApp:jar` → BUILD SUCCESSFUL in 1m 56s; publish_check 0 findings. Fix round 1: gradlew made executable.
- Task 2: minor, left open: `targetSdk = 36` (not in the plan; compileSdk 37); serialization plugin not applied yet (add with the first `@Serializable`); no Android host test runs yet; `kspKotlinDesktop mustRunAfter` lookup unverified until Room arrives in Task 5.
- Task 3: done — commit 3a3f1e2 on stage1/2-skeleton — local: CodeQL build command and CI command BUILD SUCCESSFUL; reviewed here (pins, permissions, matrix); real-runner proof pending on the PR
- Task 3: CodeQL checks on #15 fail only with 'advanced configurations cannot be processed when the default setup is enabled' (owner step); build and scan pass on the runner
- Task 4: fix round 1 started — replay-lesson test passed without its guard; rewrite on an ask group with a mutation check
- Task 4: done — commits a392fc6..82de2e1 on stage1/3-engine — ./gradlew :core:desktopTest → exit 0 (30 tests: Smoke 1, ClockAndId 6, KeepLoser 2, Lessons 2, Resolution 9, SyncCases 10); replay test shown failing with the guard removed
- Owner switched off CodeQL's default setup (2026-11-25); failed CodeQL runs on #15 and #16 re-run
- Task 5: fix round 1 started — H1 side-file suffix collision, M1 partial set-aside rollback, M2 port the real-driver locked/side-file tests, L1 trigger set from SYNCED_TABLES, L2 close the second db on failure
- Task 5: minor, left open: L3 the "recovered" notice should key on the kept file's existence, not the one-time flag (for the screen that shows it); L4 guarantee a single database opener per process (the layer owning the db); L5 `java.io.File` in commonMain (fine while targets are JVM-only)
- Task 5: done — commits 1f4c909..e48f5ae on stage1/4-data — ./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest → BUILD SUCCESSFUL (DatabaseRecoveryTest 14); H1 and M1 tests shown failing with each fix removed (runner's mutation check)
- Task 6: runner's adjustment — LocalWrites needs StagedStore, RecordCodec (Records.kt) and RowTable, so those three are copied in Task 6; Task 10 adapts them instead of creating them
- Task 6: fix round 1 started — runner's plan corrections (SPEC requires them): `suggested` moves from `tag` to `item_tag` (R39, R06); `tag.keptTogether` splits into `keptTogether` and `home` groups (R55). Also M2 one link per pair across devices, M3 base rows for seeded kinds, M4 tests, L1 LF + .gitattributes, L2, L5–L9.
- Task 6: carried to Task 10 — repair tag-parent cycles that two devices create together (reset the newest PARENT edit in a cycle), and every ancestry walk (R36, R46, R151) carries a seen-set. Default kinds have fixed ids (`kind-function` …) on purpose, so two fresh devices agree (a deliberate exception to random ids).
- Task 6: done — commits 8e1b0f8..0aab222 (+ 8c52b47 line endings) on stage1/4-data — ./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest → BUILD SUCCESSFUL (ItemTagTest 18); scoped re-review: all findings fixed
- Task 6: minor, left open: `tag()` accepting a pending suggestion has no test; the hand-rolled SHA-1 in LinkIds.kt has no two-block test (consider `MessageDigest` via expect/actual); working-tree copies of some files are CRLF while the index is LF (cosmetic)
- Task 7: fix round 1 started — deleteTag purges place links (High); dangling home/place/parent ids read as none and deletePlace clears homes; index item.place_id; sites stay top-level (glossary); test fixes; movePlace same-parent no-op
- Task 7: done — commits 19e0047..da3e4c8 on stage1/4-data — ./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest → BUILD SUCCESSFUL (PlaceTest 15); fix checked by the runner against each finding (red log shows the new tests failing first)
- Task 8: done — commit 76494a4 on stage1/4-data — ./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest → BUILD SUCCESSFUL (PhotoTest 9); review approved
- Task 8: carried to Task 10 — the importer drops a photo, region or link whose parent (owner, photo, target item, tag) is purged, with a test for each; `Row`→entity mapping for photos and regions validates owner, hash and fractions from a peer
- Task 8: minor, left open: `itemAt` should skip dangling targets before choosing the smallest region; no `deletePlace` test for the photo-only flag; long lines in `Inventory.kt`. Design question (design pass): may an item photo carry regions, or only a place photo (R41 "can have")?
- Task 9: fix round 1 started — derived-id rows (values, attachments, item and place links) created without a base so a two-device first set keeps its loser (R54); values and attachments go with their item or place (R152); choices become `field_option` rows (R55); History restore atomic, clear errors, indexed query; preset ids derived; test and style fixes
- Task 9: carried to stage 2 — `Fields.set` does not check the field reaches the owner or that link ids exist; places have no `fieldsFor(place)`
- Task 9: fix round 2 started — re-review found a regression: a device's own earlier version of a derived row, echoed back after a local edit, was recorded as overwritten; fix in Merge's keep-loser branch (own older version is never a loser), plus Low leftovers
- Task 9: done — commits 5084fab..bb7d6df on stage1/4-data — ./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest → BUILD SUCCESSFUL (core 32; FieldsTest 15, HistoryTest 7); fix rounds 1–2; engine change: a device's own older version is never a loser (Merge.kt)
- Task 10: fix round 1 started — H1 a received purge sweeps the item's or place's values and attachments (and same-batch purges count); H2 a phone model in a comment removed; M3 held-line tests ported; M4 deleteTag purges attachments, dropped on import; L5 shared photo rules; L6 fsync before the atomic move
- Task 10: design register (owner, design pass): the cycle reset is stamped "now", so it can beat a later deliberate move not yet received (recoverable from history); a concurrent delete and move leaves the item unplaced or the sub-tag top-level on both devices rather than moved to the deleted place's parent; a repair's losing "parent: none" adds a history entry; a local restore that closes a cycle stays until the next import
- Task 10: fix round 2 started — the in-batch purge rule dropped a value whose owner's purge was taken back in the same segment; rule removed, the sweep handles purged owners
- Task 10: minor, left open (inherited): once a purge is taken back, values the sweep removed come back only through the full re-read; a device that compacted in between loses the ones only its own files held (same gap as the FK cascade)
- Task 10: done — commits b87e150..a7f63a3 on stage1/5-sync — ./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest → BUILD SUCCESSFUL; fix rounds 1–2 (re-reviewed)
- Task 11: done — commit e8a5474 on stage1/5-sync — BlobSyncTest 5 passed (implementer, run in parallel with Task 12); review approved, then sizes compared before reading (no full read per sync)
- Task 12: fix round 1 started — SAF replace renames the old file aside instead of deleting it, with recovery and a crash test (High); the device id in its own identity/ directory excluded by dataExtractionRules; fullBackupContent dropped (minSdk 33); manifest parsed in the test
- Task 12: done — commit 04501cc on stage1/5-sync — full suite incl. :androidApp:testDebugUnitTest and assembleDebug → BUILD SUCCESSFUL; fix round 1 (rename-aside recovery with a crash test; identity/ dir excluded)
- Task 13: fix round 1 started — backup read in one transaction; restore refused when lines are held as far-future; purge round-trip test; blobs stored uncompressed; one shared import lock and clearReads after a taken-back purge; no backup while re-reading own files; prune never deletes the file just written; truncated zips refused; rollBack reports skips and stamps fresh; blobs before merge; local date
- Task 13: stage-3 blocker — backup and restore hold every photo in memory (entries map, zip, SAF read-back); stream to a temp file before the camera arrives. Stage 2 — BackupWorker must be scheduled and build its folder from a stored URI; a roll back leaves N history entries with no single undo (design register)
- Task 13: done — commits 77c6696..b729c65 on stage1/6-backup — full suite BUILD SUCCESSFUL (BackupTest 15; 7 failed before the fix)
- PR #19: CodeQL zip-slip alert fixed — commit eb0bcfb on stage1/6-backup (unpack accepts only records.jsonl, purges.jsonl, blobs/<64-hex>; ZipBackupTest); stage1/7-gate must be rebased onto it after Task 14 commits; worktree _wt-backup left until the Gradle daemon releases its files
- PR #19: second CodeQL zip-slip alert — commit a5a40d3 on stage1/6-backup: archive names never become keys (constants for records/purges, a blob keyed by its own SHA-256); rebase stage1/7-gate onto it
- Task 14: automated part done — commit e429d0b on stage1/7-gate (rebased onto a5a40d3) — full suite + assembleDebug BUILD SUCCESSFUL; StageGateTest passes; release APK has no harness; spike removed; provisional public facade `ChatelaineData` for the harnesses (stage 2 replaces it)
- Task 14: manual run — runner's adjustment: 10 items per side and 5 conflicting names instead of 50 and 10 (each desktop harness call is a separate Gradle run on a slow machine); debug APK installed on the owner's phone; PC sync folder `_stage1-sync/` (git-excluded)
- Run paused by the owner 2026-11-25 before Task 14's manual run. To resume: owner shares _stage1-sync/ through Syncthing (PC) and Syncthing-Fork (phone), picks it in the phone's "Chatelaine harness"; then the 10+10 items / 5 conflicts run, docs/evidence/stage1-sync.md, Evidence lines on R55, R57, R102, push stage1/7-gate and open PR group 7, then the whole-branch review (plan-runner Step 6).
- Task 14 manual run: PC added 10, synced (1 log, 6502 B); phone added 10, synced; PC sync in 2 rounds lists all 20; folder now 2 logs (12730 B phone, 6380 B PC)
- Task 14: done — manual run converged (20 items, 5 conflicts, history on both); docs/evidence/stage1-sync.md; R55, R57 Evidence; PR group 7 opened
- Whole-branch review (Step 6): C1 three private project names in SyncCasesTest.kt test names (from Task 4, a392fc6), on origin stage1/3-engine..7-gate, not on main; H1 the hybrid clock is never loaded from the database (loadClock has no caller); H2 the "recovered database" state is only in memory, so R59's re-read and the backup guard are lost on restart; M1 roll back reattaches to purged non-FK parents; M2 SAF hides .tmp- files from their cleanup; M3 only moves raise "photo outdated" (R31 says edits too); M4 re-tagging on a peer triggers a full re-read; L1–L9 noted. Run stopped for the owner's decision on C1's history.
- C1 handled by a new commit (owner's choice, no force-push): neutral test names on stage1/3-engine, merged up through 4-data..7-gate with merge commits and pushed; branch tips clean. Fix pass for H1, H2, M1–M4, L1, L2, L4, L6–L8 started on stage1/7-gate. L5 (History not in backups) and L9 (Backup and LocalWrites.edit signatures differ from the plan) recorded, not changed.
- Fix pass done: 13 commits dbcf38b..a954002 on stage1/7-gate (test first each), suite --rerun-tasks 229 tests 0 failures, pushed, PR #20 body updated. Independent re-review: all fixed; left open for the owner: M-a a recovered device with no sync folder never backs up again (mark cleared only by an import that finds its own files; restore does not clear it); L-b a recovered device whose old log has not arrived counts its own fresh export as read back; L-a crash window before markRecovered; M2 an orphan blobs/.tmp-<hash> with no whole file beside it is never cleared; M3 tagging a photographed item does not raise outdated (R31 reading); L-d harness backup folder inside the sync tree not detected; installed debug harness needs its data cleared (schema hash changed, version 1).
- Owner: "Fix them now" (M-a, L-b). 1a1de78 a restore lifts the recovered mark, so a device with no sync folder backs up again; aee90a4 a recovered database exports nothing until its own log is read back (no new log under its id, no clash when the old one arrives). Suite 231 tests 0 failures; pushed; PR #20 body updated. Still open, logged: L-a crash window, orphan blobs/.tmp-<hash>, M3 tagging (R31 reading), L-d harness backup folder inside the sync tree, a recovered device whose own log never comes back waits until a backup is restored (stage 2's recovery notice should say so).
- Gap check 2026-11-26: re-review of 1a1de78/aee90a4 found aee90a4 could stall a recovered device whose own log never returns (no exports, no backups) and 1a1de78 dropped the own-log wait on restore. aee90a4 reverted (8ab1d9a); d318ac5 a restore clears only a new `backups_held` column. R31 tagging question logged for stage 4; open design items moved to the tracked docs/design-register.md (bb1316a). Suite 230 tests 0 failures + :desktopApp:jar; speccheck 0/0/0; pushed. Merge rehearsal: squashing #14..#20 in order conflicts from #17 (add/add, since each branch carries the earlier PRs' commits); a keep-branch merge of main into each branch before its squash (`git merge -s ours origin/main`, only after checking main's tree equals the branch below) gives seven clean squashes whose end tree equals stage1/7-gate.
- 2026-11-26: all seven PRs squash-merged in order (#14 5eb6175 … #20 d7d0035); owner allowed, this once, a keep-branch merge of main into each branch before its squash; main's tree equals stage1/7-gate. Open for the owner: required status checks on main's ruleset, an R100 Evidence line for stage 1, Robolectric jar cache in CI, deleting the stage1/* branches.
- 2026-11-26: #21 merged (db7550f): R100 Evidence for stage 1, Robolectric jar cache, app unit tests in CI, CodeQL compile without build cache; main's ruleset now requires build and scan.
