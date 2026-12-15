# Build and release

How a code change becomes an APK on the phone. Nobody needs Android Studio for the normal
workflow: GitHub Actions does the build.

## The pipeline

```
push to main ──► GitHub Actions: .github/workflows/build-foodlog.yml
                   1. check versionName (lighttool.toml) == CAL_VERSION (Version.kt)
                   2. unit tests        ./gradlew :tool:testDebugUnitTest -DlightSdk.toolOnly=true
                   3. release APK       ./gradlew :tool:assembleRelease  -DlightSdk.toolOnly=true
                   4. rename to         dist/FoodLog-<version>.apk
                   5. upload as a workflow artifact (kept 90 days)
                   6. delete and recreate the GitHub release tagged `latest` with that APK
              ──► download from Releases ──► Tool Manager ──► Developer → Upload Tools ──► phone
```

- The workflow also has a **Run workflow** button (Actions tab → Build Food Log), for rebuilding
  without a code change.
- A new push cancels a build still running for an older push.
- `latest` is a moving tag: it always points at the newest build from `main`. Older APKs are only
  kept as workflow artifacts (Actions tab → the run → Artifacts). Copies of each build are also
  saved to the project's `builds/` folder.
- `-DlightSdk.toolOnly=true` tells `settings.gradle.kts` to configure only the modules `:tool`
  needs, which is also how Light's own build server builds tools. It makes the CI build much
  faster.
- The release build is minified (R8, `isMinifyEnabled = true`) and signed with the SDK's public
  dev key (`sdk/keys/lightsdk-dev.jks`). That's why the phone needs
  `light_debug_signing_key.txt` installed as a Developer Key: it trusts APKs signed with that key.

## Releasing a new version

1. Make the code change.
2. Bump the version in **both** places, or the build fails at step 1:
   - `tool/lighttool.toml`: `versionName = "0.2.0"` and `versionCode` + 1 (`versionCode` must
     always go up; LightOS and Light's build server compare it, not the name).
   - `tool/src/main/kotlin/com/johnnyelectronicgear/foodlog/Version.kt`: `CAL_VERSION = "0.2.0"`.
     This is what shows in the header on the phone, so you can tell which build is installed.
3. Move the `[Unreleased]` notes in `CHANGELOG.md` under a new `## [0.2.0] - yyyy-mm-dd`
   heading and update the compare links at the bottom.
4. Push to `main` (or merge the PR). Watch the Actions tab until it's green.
5. Download the APK from the `latest` release and install it with the Tool Manager (steps in
   the [README](../../.github/README.md#install-on-the-phone)).

## When the build fails

Open the failed run in the Actions tab and look at which step is red:

| Step | Usual cause | Fix |
|---|---|---|
| Check version numbers match | Bumped one file, not the other | Make `versionName` and `CAL_VERSION` the same |
| Unit tests | A change broke CSV import/export, search parsing or number formatting | Read the failing test name in the log; tests are in `tool/src/test/.../FoodLogTest.kt` |
| Build APK | Kotlin compile error, or a library or Android API the Light SDK doesn't allow | The Light Gradle plugin and lint rules say which dependency or API was blocked |
| Publish "latest" release | GitHub permissions | Repo Settings → Actions → General → Workflow permissions must allow read and write |

## Building locally (optional)

Needs JDK 17 and the Android SDK (Android Studio installs both).

```sh
./gradlew :tool:testDebugUnitTest -DlightSdk.toolOnly=true   # unit tests
./gradlew :tool:assembleRelease  -DlightSdk.toolOnly=true    # APK in tool/build/outputs/apk/release/
```

With the phone on the same network, `./gradlew :tool:uploadTool -Pdevice.ip=<phone ip>
-Pdevice.token=<key from the Tool Manager URL>` builds a debug APK and uploads it directly. See
the comment above `UploadToolTask` in `tool/build.gradle.kts`.

## Publishing through Light (later)

Sideloaded builds use the dev key and show a warning on install. To get a build signed by Light
and listed in their tool library, the repo must be public and the tool submitted from the
[dashboard](https://dashboard.thelightphone.com) (Developer Account → Manage Custom Tools). Light
builds from a git commit on their own servers. The steps and the files their build server needs
are in the SDK's [README](../../README.md#submitting-your-tool) and
[docs/repo](../repo/README.md#required-files). Read [TOOL_GUIDELINES.md](../../TOOL_GUIDELINES.md)
before submitting.
