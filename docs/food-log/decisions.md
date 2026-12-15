# Design decisions

Short notes on why things are the way they are. Newest first. Add to this when making a choice
someone would otherwise have to rediscover.

### 2026-12-15 (0.3.0): Progress bars, and always show all four meals
Johnny's choices. Thin black-and-white bars make "how close to the goal" readable at a glance
without extra numbers. The Daily log always lists Breakfast, Lunch, Dinner and Snacks, even when
empty, so the layout never shifts and each meal has its own "+ Add" row. Calories sit in one
right-hand column everywhere so totals are easy to scan.

### 2026-12-15 (0.2.0): Units come from per-100 values, not a density table
A food that knows what 100 g (or ml) contains converts to every weight unit, or every volume
unit for drinks. Cups and spoons of solids depend on the food (a cup of flour vs. a cup of
rice), so no densities are guessed and there's no built-in table: the user adds "1 cup = 140 g"
once per food. Switching unit keeps the same amount of food (2 oz → 56.7 g). Each food remembers
the unit last used.

### 2026-12-15 (0.2.0): Barcode lookup is offline first
A scan checks saved foods first, then Open Food Facts. An unknown barcode goes to manual entry
and is saved with that food, so the next scan works offline. EAN-13 and UPC-A are compared
ignoring leading zeros, because the same product can be printed as either.

### 2026-12-15: Docs live in `.github/README.md` and `docs/food-log/`
The root `README.md` and `docs/` belong to the Light SDK. Keeping ours in separate paths means
SDK merges never conflict with our docs. GitHub shows `.github/README.md` as the front page.

### 2026-12-15: One JSON file instead of a database (Room)
Same as LIFT. The whole data set is small, easy to inspect, easy to back up, and one immutable
object makes the UI simple. Revisit only if saves get slow (years of data is still well under
1 MB).

### 2026-12-15: Log entries copy their serving
An entry stores the serving label and nutrients it was logged with instead of pointing at the
food. Editing or deleting a saved food never rewrites history.

### 2026-12-15: Online search only on an explicit tap
Searching as you type would send partial words to Open Food Facts and use data on every
keystroke. The user's own foods are searched first, offline; going online is a separate button
that says what it sends. Keeps the "what leaves the phone" answer to one line.

### 2026-12-15: Open Food Facts via Search-a-licious
`search.openfoodfacts.org` is Open Food Facts' newer search API: faster and better ranked than
the old `/cgi/search.pl`, free, no API key, and the data is open (ODbL). US-first adds a
`countries:"en:united-states"` filter and falls back to worldwide if nothing is found.

### 2026-12-15: Defaults
lb for weight and US products first (Johnny's in the US); both are settings. Meal preselected by
time of day (before 11:00 breakfast, before 16:00 lunch, before 21:00 dinner, then snacks).
Days roll over at local midnight. Quantity steps are 0.5 for servings and 10 for grams / ml.

### 2026-12-15: CSV + Markdown through the Tool Manager
Same as LIFT: CSV for spreadsheets and re-import, Markdown for reading. Imports never overwrite,
so re-importing an export is safe.

### 2026-12-15: Separate repo, not a fork
GitHub allows one fork of light-sdk per account and LIFT has it. This repo is a full-history copy
so upstream still merges cleanly. See [Updating the SDK](updating-the-sdk.md).

### 2026-12-15: Name "Food Log", id `com.johnnyelectronicgear.foodlog`
Earlier working names were Calories and Cal Count. The id can't change once submitted to Light.
The in-tool day screen is called "Daily log" so it doesn't clash with the tool name.

### Deferred
- Smaller APK (~11 MB now, mostly SDK libraries).
