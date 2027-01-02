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
- What CI checks besides: `./gradlew :androidApp:lintDebug :androidApp:noGoogleServices :androidApp:noInternetPermission`, `python tools/publish_check.py . --history`, `python tools/third_party_check.py .` and `python tools/material_check.py .` (no Material component, R03); and that `data/schemas` is committed as the build writes it, no file already on `main` changed; `:data:desktopTest` and `:desktopApp:test` also run on Windows there

Before the first commit on a PC, once: put the private word list at `~/.claude/tools/publish_denylist.txt` (one term per
line; it is never in a repository), then `python tools/publish_check.py --install-hook .`, which checks every commit and
push from then on. Without the list the check fails, except in GitHub Actions, which cannot have it. The hooks run the
script of the checkout they were installed from, so keep that one up to date.

Screen readers on Windows: NVDA and JAWS read the app through Java Access Bridge, which Windows has off until
`jabswitch /enable` (in the JDK's `bin` folder) is run once and the reader restarted.

### Checks on your own PC

The `local-runner` workflow runs the same checks on a Windows PC of yours instead of GitHub's machines, except the one
that needs a machine without the private word list, on a branch as it is (GitHub checks a pull request as merged). It
starts only by hand: "Run workflow" on the repository's Actions page, or `gh workflow run local-runner.yml --ref BRANCH`.
GitHub offers both once the file is on `main`.

The repository is public, and two things keep other people's code off that PC:

- the workflow has no other trigger, and no other workflow names the runner;
- a pull request from a fork can change a workflow so that it asks for the runner, so its checks wait for approval
  (Settings, Actions, General: "Require approval for all external contributors"). Before approving, read the whole
  change, `.github/workflows` first.

What runs there can change any file that the runner's account can write to. On a drive other than C:, Windows allows
that by default, so take the right away from your own folders. Anyone signed in to GitHub can read a run's log, which
shows the PC's name and any CodeQL result.

The PC needs a self-hosted runner registered for this repository, with Git Bash and Python on its path, and a copy of
the Android SDK that the runner's account can read. In PowerShell, with the runner's own folder in place of `RUNNER`:

```powershell
foreach ($p in 'platforms', 'build-tools', 'platform-tools', 'licenses') { robocopy "$env:LOCALAPPDATA\Android\Sdk\$p" "RUNNER\_work\_tool\android-sdk\$p" /E }
```

It takes one job at a time, and two of Gradle's tasks at once. A CodeQL result fails its job and is listed in the log; it
is not added to the repository's alerts.

How changes land: through a pull request whose checks (`publish-check`, `build` and CodeQL) pass, merged on the owner's go-ahead; nothing is pushed straight to `main`; no version tags. The merge method is picked per pull request and named in its description:

- squash, by default, for feature and fix pull requests;
- rebase-merge when each commit was deliberately kept clean and self-contained;
- a merge commit only to sync branches, never for feature work.

## Licence

GPL-3.0. See [LICENSE](LICENSE).
