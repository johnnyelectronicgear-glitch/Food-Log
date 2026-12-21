# Architecture

Food Log is about 2,000 lines of Kotlin in one package,
`tool/src/main/kotlin/com/johnnyelectronicgear/foodlog/`. It follows the same pattern as the
LIFT workout tool: one in-memory data object, saved to one JSON file, with Compose screens on
top. No database, no ViewModels per screen, no background services.

## Data flow

```
 screens (Compose)                         CalRepository (singleton)
 ─────────────────                         ─────────────────────────
 HomeScreen ──┐                            data: StateFlow<CalData>
 AddFood...   │  repo.data.collectAsState  ──────────────────────────►  screens redraw
 AmountScreen ├──────────────────────────►
 DayLog...    │  repo.addEntry(...) etc.   update { old -> new }
 Weight...    │                              │ 1. swap in the new CalData (immutable copy)
 Goals...  ───┘                              │ 2. on a background thread:
                                             │    write foodlog-data.json (tmp file + rename)
                                             └─   rewrite export CSV / Markdown files

 OpenFoodFacts.search(words)       ── HTTPS ──► search.openfoodfacts.org   (only on button tap)
 OpenFoodFacts.lookupBarcode(code) ── HTTPS ──► world.openfoodfacts.org    (only for unknown barcodes)
```

Every change goes through `CalRepository.update`, which replaces the whole `CalData` value. It's
simple and fast at this size (years of logging is still well under a megabyte). If a later save
starts before an earlier one, the earlier one is skipped, so only the newest state is written.

## Files

| File | What's in it |
|---|---|
| `Model.kt` | Data classes (`CalData`, `Food`, `Serving`, `FoodEntry`, `WeightEntry`, `Goals`, `Settings`), `Units` (conversion table, – / + steps), v0.1 migration (`Food.migrated()`), meal-by-time rule, formatting helpers |
| `CalRepository.kt` | Load/save of the JSON file, every operation that changes data, export refresh, import of uploaded CSVs |
| `OpenFoodFacts.kt` | The only network code: name search and barcode lookup, parsing results into foods |
| `ScanScreens.kt` | `ScanScreen` (SDK camera scanner, returns the barcode) and `BarcodeScreen` (saved food, online lookup, or manual entry) |
| `Exports.kt` | Builds the CSV and Markdown files for the Tool Manager |
| `Imports.kt` | Parses uploaded CSVs and merges them into `CalData` |
| `ToolEntryPoint.kt` | What the Tool Manager shows: the Export folder and the Import upload box |
| `Version.kt` | `CAL_VERSION`, shown in the header; must match `lighttool.toml` |
| `Ui.kt` | `CalScreen` base class (gives each screen `repo`, text/number prompts), page layout (`CalPage`), date helpers |
| `Components.kt` | The shared look: `Divider`, `ValueRow` (text left, number right), `SectionHeader`, `GoalBar` / `ThinBar` progress bars |
| `HomeScreen.kt` | Today's totals with progress bars (tap one for its top foods), fiber/sugar/sodium summary, meals, gear to settings; runs pending imports on open |
| `NutrientScreens.kt` | `TopFoodsScreen` (a day's foods ranked by one nutrient, with share) and `MoreNutrientsScreen` (fiber, sugar, sodium) |
| `AddFoodScreens.kt` | `AddFoodScreen` (favorites, recent, filter), `OnlineResultsScreen`, `ManualFoodScreen` |
| `AmountScreen.kt` | Serving, quantity and meal for a new or existing entry |
| `DayLogScreen.kt` | One day's entries under all four meals (with "+ Add to …"), any day past or future, plus a MONTH calendar to jump to a day |
| `WeightScreen.kt` | Weight list and month calendar; also holds `MonthCalendar`, shared with the Daily log |
| `GoalsScreen.kt` | Goals and settings; the app name and version are at the bottom |
| `CommonScreens.kt` | Generic confirm and pick-one-option screens |

## Screen map

```
Home ──► Add food ──► (my foods) ─────────────► Amount ──► back to Home
  │           ├──► Scan barcode ──► Barcode ──► Amount (or Enter manually)
  │           ├──► Search Open Food Facts ──► Amount
  │           └──► Enter manually ──────────► Amount
  ├──► Daily log ──► tap entry ──► Amount (edit / delete)
  │           ├──► MONTH (calendar) ──► tap a day ──► Daily log for that day
  │           └──► + Add to <meal> ──► Add food
  ├──► Calories / Protein / Carbs / Fat ──► Top foods
  ├──► More nutrients ──► Fiber / Sugar / Sodium ──► Top foods
  ├──► Weight
  └──► ⚙ (top right) ──► Goals & settings
```

Navigation uses the SDK's `navigateTo`; LightOS provides the back button.

## Tests

`tool/src/test/kotlin/com/johnnyelectronicgear/foodlog/FoodLogTest.kt` covers the parts that
don't need a phone: daily totals, CSV round trips for all three files, duplicate skipping on
import, Open Food Facts search and barcode parsing, unit conversion, v0.1 data migration, search
query cleaning, and number formatting. Screens are
not unit tested; check them on the phone.

## Constraints from the SDK

The Light Gradle plugin only allows libraries on its allow-list, and its lint rules block some
Android APIs (for example `LocalContext`, `startActivity`, casting to `Activity`). A new
dependency may simply not be allowed. The list is in `plugin/src/main/resources/com/thelightphone/plugin/allowed-dependencies.txt`, and the
rules are in `plugin/src/main/kotlin/com/thelightphone/plugin/LightSdkPlugin.kt`. UI should use the SDK's
`com.thelightphone.sdk.ui` components so it looks like the rest of LightOS.
