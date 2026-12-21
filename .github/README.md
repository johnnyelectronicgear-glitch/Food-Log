# Food Log

A calorie and macro tracker for the Light Phone III, built as a LightOS tool with the
[Light SDK](https://github.com/lightphone/light-sdk). Written for one person's daily use first;
it may be submitted to Light's public tool library later.

- **Current version:** 0.5.0 (see [CHANGELOG](../CHANGELOG.md))
- **Tool id:** `com.johnnyelectronicgear.foodlog` (locked once submitted to Light, so don't change it)
- **Needs:** Light Phone III on LightOS 610 or newer, developer mode turned on
- **Latest APK:** [`latest` release](https://github.com/johnnyelectronicgear-glitch/Food-Log/releases/tag/latest)

> **Why this file lives in `.github/`.** This repo is a full copy of `lightphone/light-sdk` with
> the tool added. The root `README.md` belongs to the SDK and is left untouched so that pulling
> in SDK updates doesn't conflict with our docs. GitHub shows `.github/README.md` on the repo's
> front page. The SDK's own docs are in [`README.md`](../README.md) and [`docs/`](../docs);
> Food Log's docs are in [`docs/food-log/`](../docs/food-log).

## What it does

- **Home: today at a glance.** Calories eaten vs. goal with what's left, thin progress bars for
  calories, protein, carbs and fat, a one-line fiber / sugar / sodium summary, and what's logged
  per meal. **ADD FOOD** is one tap away; the gear (top right) opens Goals & settings.
- **Top foods.** Tap Calories, Protein, Carbs or Fat on Home to see the day's foods ranked by how
  much they gave, each with its share (%).
- **More nutrients.** Fiber against a goal, sugar and sodium against limits, each with its own
  top-foods list. Values come from Open Food Facts when the label lists them, or are typed in.
- **Add food.** **Scan barcode** checks saved foods first, then Open Food Facts. Favorites (★)
  and recent foods come first and work offline. Typing filters them. **Search Open Food Facts**
  looks the food up online. **Enter manually** takes calories and macros typed in by hand (adding
  the serving weight unlocks unit conversion). Every food used is saved on the phone, and a
  barcode Open Food Facts doesn't know is saved with the food typed in for it.
- **Amount.** Set the amount (– / + or typed), the serving or unit, and the meal. The meal is
  preselected by time of day.
- **Units.** A food with a known weight converts between its servings and g, oz, lb, kg (drinks:
  ml, fl oz, cup, tbsp, tsp, L). Switching unit keeps the same amount of food. Cups and spoons
  of solid foods depend on the food, so they're added once per food ("1 cup = 140 g") with
  **+ Add a serving or unit**. Each food remembers the unit used last.
- **Daily log.** One day at a time: Breakfast, Lunch, Dinner and Snacks, each with its total,
  separated by lines, and a "+ Add to …" row for that meal. Step back through earlier days or
  ahead to plan future ones (marked "Planned"), or tap **MONTH** for a calendar: a dot marks days
  with food logged, a ring days with food planned, and tapping a day opens it. Tap an item to
  change its amount, serving or meal, or delete it.
- **Goals & settings.** Daily calories, protein, carbs and fat, a fiber goal and sugar and sodium
  limits, set by hand. Weight unit (lb / kg)
  and whether food search tries US products first or goes straight to worldwide. The app's
  version is shown at the bottom.
- **Weight.** One weight per day, shown as a list (with change since the previous weigh-in) or a
  month calendar. Tap a day to add or change its weight.
- **Export / import.** The Tool Manager offers CSV and Markdown copies of the log, weights and
  saved foods. Upload a CSV to the Import folder and it's merged the next time the tool opens.

## What leaves the phone

Two things, both to [Open Food Facts](https://world.openfoodfacts.org), and only on a tap:

- the words typed into a food search, when **Search Open Food Facts** is tapped;
- a scanned barcode number, when that barcode isn't among the saved foods.

The camera is only on while the barcode scanner is open. The barcode is read on the phone and
images are never saved or sent. Everything else stays on the phone. No accounts, ads, analytics
or tracking. Details in [Data and privacy](../docs/food-log/data-and-privacy.md).

## Install on the phone

No adb, no Android Studio. Everything goes through the Tool Manager in a computer's browser.

One-time setup (skip if already done for another tool, e.g. LIFT):

1. Turn on developer mode in the [Light dashboard](https://dashboard.thelightphone.com):
   Settings → Account → Developer Account.
2. Download [`light_debug_signing_key.txt`](../docs/sideloading/light_debug_signing_key.txt).
3. Plug the phone into the computer with USB. On the phone open **Settings → Developer → Tool
   Manager**, open the `.local` address it shows in the computer's browser, and enter the
   pairing code.
4. In the Tool Manager, open **Developer → Developer Keys** and upload
   `light_debug_signing_key.txt`.

Each new version:

1. Download the `.apk` from the [`latest` release](https://github.com/johnnyelectronicgear-glitch/Food-Log/releases/tag/latest).
2. Open the Tool Manager as above, go to **Developer → Upload Tools**, and upload the `.apk`.
3. Food Log shows up in the Toolbox shortly after. Data from the previous version is kept.

## Docs

| Doc | Read it when |
|---|---|
| [CHANGELOG](../CHANGELOG.md) | You want to know what changed in each version |
| [Build and release](../docs/food-log/build-and-release.md) | You're changing code, bumping the version, or a build failed |
| [Architecture](../docs/food-log/architecture.md) | You're finding your way around the code |
| [Data and privacy](../docs/food-log/data-and-privacy.md) | You need to know where data is stored and what goes online |
| [File formats](../docs/food-log/file-formats.md) | You're exporting, editing or importing CSV files |
| [Updating the Light SDK](../docs/food-log/updating-the-sdk.md) | Light released a new SDK version |
| [Design decisions](../docs/food-log/decisions.md) | You're wondering why something works the way it does |

## Repo layout (what's ours)

```
tool/                                   the Food Log app (the SDK's tool module)
  lighttool.toml                        tool id, name, version, permissions
  src/main/kotlin/com/johnnyelectronicgear/foodlog/   all Food Log code
  src/test/kotlin/com/johnnyelectronicgear/foodlog/   unit tests
.github/workflows/build-foodlog.yml     builds the APK, publishes the `latest` release
.github/README.md                       this file
CHANGELOG.md                            Food Log version history
docs/food-log/                          Food Log docs
```

Everything else (`sdk/`, `plugin/`, `lint-rules/`, `builder/`, `examples/`, `docs/` outside
`docs/food-log/`, the root `README.md`) is Light's SDK and should only change by merging from
upstream.

## License and credits

The Light SDK is Light's; see [LICENSE](../LICENSE). Food data comes from
[Open Food Facts](https://world.openfoodfacts.org) and is available under the
[Open Database License](https://opendatacommons.org/licenses/odbl/1-0/).
