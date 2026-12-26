# Chatelaine

A home inventory for an Android phone and a Windows PC that keeps stored things in view, so what is in a closed box
stays present in mind.

Status: stage 2 (logging and tags) is closed: built, walked on the phone and the PC, and its screens approved
for v1. Stage 3 (places and photos) is built and tested; its walks and the approval of its screens are still to come
(`docs/evidence/stage3-walk.md`). See [SPEC.md](SPEC.md) (R100) for the stages.

## Build and run

From the repository's folder, in Git Bash or another POSIX shell (`./gradlew`):

- Phone, debug build installed on a connected device: `./gradlew :androidApp:installDebug`
- Windows: `./gradlew :desktopApp:run`; set `CHATELAINE_DATA_DIR` to use a scratch data folder
- Windows debug harness (add, edit, list, sync, backup from the command line): `./gradlew :desktopApp:harness --args="list"`
- All tests and both builds: `./gradlew :core:desktopTest :data:desktopTest :data:testAndroidHostTest :ui:desktopTest :androidApp:testDebugUnitTest :desktopApp:test :androidApp:assembleDebug :desktopApp:jar`
- What CI checks besides: `./gradlew :androidApp:lintDebug :androidApp:noGoogleServices :androidApp:noInternetPermission`, `python tools/publish_check.py . --history` and `python tools/third_party_check.py .`; and that `data/schemas` is committed as the build writes it, no file already on `main` changed; `:data:desktopTest` and `:desktopApp:test` also run on Windows there

Screen readers on Windows: NVDA and JAWS read the app through Java Access Bridge, which Windows has off until
`jabswitch /enable` (in the JDK's `bin` folder) is run once and the reader restarted.

How changes land: through a pull request whose checks (`publish-check`, `build` and CodeQL) pass, merged on the owner's go-ahead; nothing is pushed straight to `main`; no version tags. The merge method is picked per pull request and named in its description:

- squash, by default, for feature and fix pull requests;
- rebase-merge when each commit was deliberately kept clean and self-contained;
- a merge commit only to sync branches, never for feature work.

## Licence

GPL-3.0. See [LICENSE](LICENSE).
