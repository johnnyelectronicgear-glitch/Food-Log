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

## [0.5.0] - 2026-12-21

`versionCode` 5. Stored data gains new fields with defaults; nothing to migrate.

### Added
- **Fiber, sugar and sodium.** Read from Open Food Facts (`fiber_100g`, `sugars_100g`,
  `sodium_100g`, or salt ÷ 2.5 when sodium is missing) and from three optional fields in manual
  entry. Food logged before 0.5.0 counts as 0.
- **More nutrients** screen (from Home): fiber vs. goal, sugar and sodium vs. limits, with
  progress bars and "over" past a limit. Home shows a one-line summary.
- **Top foods** screen: tap Calories, Protein, Carbs or Fat on Home (or Fiber, Sugar, Sodium on
  More nutrients) to see that day's foods ranked by how much they gave, with each one's share.
  The same food eaten twice that day is one line.
- Goals & settings: fiber goal (default 30 g), sugar limit (50 g) and sodium limit (2,300 mg).
- CSV: `fiber_g`, `sugar_g`, `sodium_mg` columns in `food-log.csv` and `foods.csv`.

### Changed
- Goals & settings opens from a gear icon in Home's top-right corner; the link at the bottom
  of Home is gone.

## [0.4.0] - 2026-12-16

`versionCode` 4. No changes to stored data, files or permissions.

### Added
- **Plan ahead:** the Daily log's › button now goes past today. Future days are marked
  "Planned" and food can be added to them like any other day; planned food counts toward that
  day's totals.
- **Calendar in the Daily log:** MONTH shows a month grid; a dot marks days with food logged,
  a ring days with food planned. Tap any day, past or future, to open it; DAY goes back.
- "Tomorrow" as a day name.

### Changed
- Home's top bar shows today's date instead of "Food Log" and the version number.
- The app name and version ("Food Log · Version 0.4.0") moved to the bottom of Goals & settings.
- The Daily log's top-right button is now MONTH (adding food is done from each meal's
  "+ Add to …" row).
- Goals & settings privacy note now mentions barcode lookups too.

## [0.3.0] - 2026-12-15

`versionCode` 3. A visual overhaul; no changes to stored data, files or permissions.

### Added
- Thin progress bars on Home for calories, protein, carbs and fat against your goals.
- Daily log: a divider line between meals, and every meal shown with its total (– when empty)
  and a "+ Add to <meal>" row that opens Add food for that meal and day.
- Shared look in `Components.kt`: `Divider`, `ValueRow` (text left, number right),
  `SectionHeader`, `GoalBar` and `ThinBar`.
- Food Log docs: `.github/README.md` (repo front page), this changelog, and `docs/food-log/`
  (build and release, architecture, data and privacy, file formats, SDK updates, design
  decisions).

### Changed
- Home: calories shown at heading size (was the largest title size) with "left" / "over" on
  the right of the same line; the Daily log, Weight and Goals links show their value on the right.
- Calories line up in a right-hand column on Home, Daily log, Add food, search results and the
  barcode screen; weights do the same in the Weight list (date left, weight right).
- Amount screen: total calories at heading size; favorites and serving options set off by a line.
- Section headings are small grey capitals with their total on the right, separated by thin
  lines (Home, Daily log, Add food, Weight, Goals).

## [0.2.0] - 2026-12-15

`versionCode` 2. Data saved by 0.1.0 is upgraded automatically on first launch.

### Added
- **Barcode scanning** (Add food → Scan barcode) with the SDK's on-phone scanner. Checks saved
  foods first (works offline), then looks the barcode up on Open Food Facts. Unknown barcodes go
  to manual entry and are saved with the food. EAN-13 and UPC-A match ignoring leading zeros.
- **Unit conversion:** foods with a known weight convert between named servings and g, oz, lb,
  kg (drinks: ml, fl oz, cup, tbsp, tsp, L). Switching unit keeps the same amount of food.
- **Custom servings:** "+ Add a serving or unit" on a food, e.g. "1 cup = 140 g".
- Optional serving weight on manually entered foods, which turns on unit conversion for them.
- Each food remembers the serving or unit used last time.
- `foods.csv` gains a `grams` column after `serving`; a `100 g` / `100 ml` row holds per-100
  values.

### Changed
- – / + steps: 10 for g and ml, 0.1 for kg and L, 1 for tsp, 0.5 for everything else.
- Food log CSV import: a serving label that is a plain unit (`g`, `oz`, `cup`, ...) imports as
  that unit.
- Storage: `Serving` gains `grams` and `isUnit`; `Food` gains `baseUnit`, `per100` and
  `lastServing`. 0.1.0's "100 g" and "1 g" servings are folded into `per100`.

### Privacy
- New `CAMERA` permission, used only while the scanner is open. Images are never saved or sent.
- New network call: barcode lookup (`world.openfoodfacts.org`), sends only the barcode number.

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

[Unreleased]: https://github.com/johnnyelectronicgear-glitch/Food-Log/compare/d32defb...HEAD
[0.2.0]: https://github.com/johnnyelectronicgear-glitch/Food-Log/commit/d32defb
[0.1.0]: https://github.com/johnnyelectronicgear-glitch/Food-Log/commit/2155ece
