# Updating the Light SDK

This repo started as a full copy of [lightphone/light-sdk](https://github.com/lightphone/light-sdk)
(with its git history) at SDK **0.4.5**. It's not a GitHub fork, because the account's one
light-sdk fork is already used by the LIFT tool, so GitHub's **Sync fork** button isn't
available. Updates are pulled in with a normal git merge.

Light ships SDK updates often and asks developers to stay current; their build server builds
submitted tools against the latest SDK.

## Steps

```sh
git remote add upstream https://github.com/lightphone/light-sdk.git   # once
git fetch upstream
git checkout -b sdk-update-<new version> main
git merge upstream/main
```

Resolve conflicts (below), then:

```sh
./gradlew :tool:testDebugUnitTest :tool:assembleRelease -DlightSdk.toolOnly=true
```

or just push the branch, open a PR, and let the build run. Merge to `main` when it's green, test
the APK on the phone, and add a line to `CHANGELOG.md` (e.g. "Updated Light SDK to 0.5.0").
The SDK version is `sdkVersion` in `gradle.properties`.

## Expected conflicts

Food Log changed a few of the SDK's own files. These will conflict whenever Light changes them
too:

| Path | What we did | How to resolve |
|---|---|---|
| `.github/workflows/pr-check.yml`, `release-preview.yml`, `release.yml` | Deleted (they release the SDK itself and would fail here) | Keep them deleted: `git rm <file>` |
| `tool/src/main/kotlin/com/thelightphone/sample/*` | Deleted (SDK sample tool) | Keep deleted, but read what changed in them: it's often a hint that the SDK API changed and Food Log needs the same change |
| `tool/lighttool.toml` | Our id, label, version, capabilities | Keep ours; add any new keys Light introduced |
| `tool/build.gradle.kts` | Added `abiFilters` for arm64 | Take Light's version and re-add the `ndk { abiFilters ... }` line |

Food Log's own files (`tool/src/.../foodlog/`, `docs/food-log/`, `CHANGELOG.md`,
`.github/README.md`, `.github/workflows/build-foodlog.yml`) don't exist upstream and never
conflict. That's also why the Food Log README is in `.github/` and the root `README.md` is left
as Light's.

`.github/scripts/` is still here from the SDK. It's only used by the deleted release workflows
and is harmless; leave it so merges stay clean.

## After merging

- Read the SDK's release notes / commit log between the old and new version for renamed APIs.
- If `build-foodlog.yml` starts failing on setup, compare with any workflow Light added for
  building tools; the Gradle commands may have changed.
- Install the new APK on the phone and check the main screens and an export.
