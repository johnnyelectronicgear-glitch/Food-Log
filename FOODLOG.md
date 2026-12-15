# Food Log for Light Phone III

A simple calorie and macro tracker built as a Light Phone III tool with the
[Light SDK](https://github.com/lightphone/light-sdk). This repository is a copy of the SDK; the
tool's code lives in [`tool/`](tool) (`tool/src/main/kotlin/com/johnnyelectronicgear/foodlog`).

## What it does

- **Home: today at a glance.** Calories eaten vs. your goal, calories left, protein / carbs / fat
  vs. goals, and what you've logged per meal. **ADD FOOD** is one tap away.
- **Add food.** **Scan barcode** checks your saved foods, then Open Food Facts. Your favorites (★)
  and recent foods come first and work offline. Type a search to filter them. **Search Open Food
  Facts** looks the food up online; **Enter manually** lets you type in calories and macros
  yourself (add the serving weight to unlock unit conversion). Every food you use is saved on the
  phone, and a barcode Open Food Facts doesn't know is saved with the food you type in.
- **Amount.** Set the amount (– / + or type it), the serving or unit, and the meal. The meal is
  preselected by time of day.
- **Units.** Any food with a known weight converts between its servings and g, oz, lb and kg
  (drinks: ml, fl oz, cup, tbsp, tsp, L); switching unit keeps the same amount of food. Cups and
  spoons of solid foods depend on the food, so add them once per food ("1 cup = 140 g") with
  **+ Add a serving or unit**. Each food remembers the unit you used last.
- **Daily log.** One day at a time, grouped by Breakfast / Lunch / Dinner / Snacks. Step back
  through earlier days; tap an item to change its amount, serving or meal, or delete it.
- **Goals & settings.** Daily calories, protein, carbs and fat, set by hand. Weight unit (lb / kg)
  and whether food search looks at US products first or worldwide.
- **Weight.** Log a weight per day; see it as a list (with the change since the previous weigh-in)
  or a month calendar with a dot on each logged day. Tap a day to add or change its weight.
- **Export / import.** In the Tool Manager, the tool offers `food-log.csv`, `weight.csv`,
  `foods.csv`, and Markdown versions of the log and weights. Upload a CSV in the same format to
  the Import folder and it's added the next time the tool opens.

## Privacy: what leaves the phone

Everything you log is stored only on the phone. The tool goes online in exactly two cases:

- When you tap **Search Open Food Facts**, the words you searched for are sent to
  [Open Food Facts](https://world.openfoodfacts.org) (`search.openfoodfacts.org`).
- When you scan a barcode that isn't among your saved foods, the barcode number is sent to
  Open Food Facts (`world.openfoodfacts.org`).

Both send a User-Agent naming this tool, which Open Food Facts asks every app to send. Nothing
about you or your log is sent, and there are no accounts, ads, analytics or tracking.

The camera is used only while the barcode scanner is open. The barcode is read on the phone
(by the scanner built into Light's SDK); camera images are never saved or sent.

## Installing a build on your Light Phone III

Every push to `main` builds the app (a minified release build, the same kind Light's build
server makes) and publishes it as the [`latest` release](../../releases/tag/latest).

One-time setup (skip if you already did this for another tool):

1. Turn on developer mode for your LP3 in the [dashboard](https://dashboard.thelightphone.com)
   (Settings → Account → Developer Account). The phone needs LightOS 610 or newer.
2. Download [`light_debug_signing_key.txt`](docs/sideloading/light_debug_signing_key.txt).
3. Plug the phone into your computer with USB, open **Settings → Developer → Tool Manager** on
   the phone, open the `.local` address it shows in your computer's browser and enter the
   pairing code.
4. In the Tool Manager, open **Developer → Developer Keys** and upload
   `light_debug_signing_key.txt`.

Each new version:

1. Download the `.apk` from the [`latest` release](../../releases/tag/latest).
2. Open the Tool Manager as above, go to **Developer → Upload Tools**, and upload the `.apk`.
3. Food Log appears in your Toolbox shortly after.

## CSV formats

- `food-log.csv`: `date` (yyyy-mm-dd), `meal`, `food`, `brand`, `serving`, `quantity`,
  `calories`, `protein_g`, `carbs_g`, `fat_g`. Calories and macros are the row's totals. Only
  `date` and `food` are required. Rows already in the log are skipped.
- `weight.csv`: `date`, `weight`, `unit` (`lb` or `kg`). Days that already have a weight are skipped.
- `foods.csv`: `food`, `brand`, `code`, `serving`, `grams`, `calories`, `protein_g`, `carbs_g`,
  `fat_g`, `favorite` (`yes` / `no`), one row per serving, values per one serving. `grams` is the
  serving's weight (ml for drinks) when known. A row with serving `100 g` (or `100 ml`) gives
  what 100 g contains, which lets the food convert between units.

Column order doesn't matter, and column names aren't case-sensitive.

Food data from Open Food Facts is available under the
[Open Database License](https://opendatacommons.org/licenses/odbl/1-0/).
