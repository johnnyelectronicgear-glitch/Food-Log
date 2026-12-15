# Changelog

All notable changes to **Food Log** are recorded here. The Light SDK has its own release
history upstream; SDK merges are noted here only when they change something in Food Log.

Format: newest first. Versions follow `MAJOR.MINOR.PATCH`. While the tool is below 1.0, a minor
bump (0.1 → 0.2) means new features and a patch bump (0.1.0 → 0.1.1) means fixes only.
The version must match in `tool/lighttool.toml` (`versionName`) and
`tool/src/main/kotlin/com/johnnyelectronicgear/foodlog/Version.kt` (`CAL_VERSION`), and
`versionCode` goes up by one on every release. See
[Build and release](docs/food-log/build-and-release.md#releasing-a-new-version).

## [Unreleased]

### Added
- Food Log docs: `.github/README.md` (repo front page), this changelog, and `docs/food-log/`
  (build and release, architecture, data and privacy, file formats, SDK updates, design
  decisions).

### Planned for 0.2
- Barcode scanning (Open Food Facts lookup by barcode).

## [0.1.0] - 2026-12-15

First build. Based on Light SDK 0.4.5. `versionCode` 1. Not yet tested on a real phone at the
time of release.

### Added
- **Home:** today's calories vs. goal, calories left, protein / carbs / fat vs. goals, and the
  day's food grouped by meal.
- **Add food:** favorites and recent foods (offline), filter by typing, Open Food Facts search,
  and manual entry.
- **Amount:** serving picker (product serving, 100 g / 100 ml, or grams / ml), – / + quantity
  (0.5 steps for servings, 10 steps for grams), meal picker preselected by time of day.
- **Daily log:** step through days, edit or delete entries.
- **Goals & settings:** calorie and macro goals, weight unit, US-first or worldwide search.
- **Weight:** one entry per day, list view with change since last weigh-in, month calendar view.
- **Export** through the Tool Manager: `food-log.csv`, `weight.csv`, `foods.csv`,
  `food-log.md`, `weight.md`. Refreshed after every change.
- **Import** through the Tool Manager: upload any of the three CSVs; merged on next launch,
  duplicates skipped.
- GitHub Actions workflow that runs the unit tests, builds a minified release APK and publishes it
  as the `latest` GitHub release.

### Defaults chosen
- Weight in lb; search tries US products first, then worldwide. Both changeable in settings.
- Days roll over at local midnight.
- Goals: 2,000 kcal, 150 g protein, 200 g carbs, 65 g fat.

### Changed (from the SDK template)
- Removed the SDK's sample tool (`com.thelightphone.sample`) and its release workflows
  (`pr-check.yml`, `release-preview.yml`, `release.yml`).
- `tool/build.gradle.kts`: APK only includes `arm64-v8a` native libraries to keep it smaller.

### Known limits
- APK is about 11 MB, mostly SDK libraries. Worth trimming later.
- Online search needs a data connection; there is no offline food database beyond foods
  already used.

[Unreleased]: https://github.com/johnnyelectronicgear-glitch/Food-Log/compare/2155ece...HEAD
[0.1.0]: https://github.com/johnnyelectronicgear-glitch/Food-Log/commit/2155ece
