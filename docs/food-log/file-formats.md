# File formats

## Export (Tool Manager → Food Log → Export)

Rewritten after every change, and once each time the tool opens.

| File | Contents | Can be imported back |
|---|---|---|
| `food-log.csv` | Everything eaten, one row per entry, newest day first | Yes |
| `weight.csv` | Every weigh-in, newest first | Yes |
| `foods.csv` | Saved foods, one row per serving size | Yes |
| `food-log.md` | The log as readable Markdown, one section per day with totals | No |
| `weight.md` | Weights as a Markdown table | No |

CSV details: comma-separated, header row first, UTF-8, Windows line endings (CRLF), values quoted only when they contain a
comma, quote or line break. Numbers use `.` as the decimal point and are rounded to one decimal.
Dates are `yyyy-mm-dd`.

### food-log.csv

| Column | Example | Notes |
|---|---|---|
| `date` | `2026-12-15` | Required on import |
| `meal` | `Lunch` | `Breakfast`, `Lunch`, `Dinner`, `Snacks`. Anything else imports as Snacks |
| `food` | `Greek Yogurt` | Required on import |
| `brand` | `Fage` | May be empty |
| `serving` | `1 serving (170 g)` | A plain unit (`g`, `oz`, `lb`, `kg`, `ml`, `fl oz`, `cup`, `tbsp`, `tsp`, `L`) means the quantity is in that unit. Logs from 0.1.0 may say `1 g` / `1 ml`, meaning grams / ml |
| `quantity` | `1.5` | Defaults to 1 |
| `calories` | `225` | Total for the row (serving × quantity), not per serving |
| `protein_g` | `27` | Total for the row |
| `carbs_g` | `9` | Total for the row |
| `fat_g` | `7.5` | Total for the row |
| `fiber_g`, `sugar_g`, `sodium_mg` | `3`, `1.2`, `540` | Totals for the row. Added in 0.5.0; 0 for food logged earlier |

### weight.csv

| Column | Example | Notes |
|---|---|---|
| `date` | `2026-12-15` | Required |
| `weight` | `182.4` | Required, must be above 0 |
| `unit` | `lb` | `lb` or `kg` (also accepts `lbs`, `pounds`, `kgs`, `kilograms`). Empty = the unit set in settings |

### foods.csv

| Column | Example | Notes |
|---|---|---|
| `food` | `Banana` | Required |
| `brand` | | May be empty |
| `code` | `0123456789012` | Open Food Facts barcode; empty for foods typed in by hand |
| `serving` | `1 medium (118 g)` | One row per serving size of the same food. A `100 g` or `100 ml` row is special: it holds what 100 g (ml) contains and turns on unit conversion |
| `grams` | `118` | Weight of one serving in g (ml for drinks), if known. Added in 0.2.0; may be empty |
| `calories`, `protein_g`, `carbs_g`, `fat_g` | `105`, `1.3`, `27`, `0.4` | For **one** serving |
| `fiber_g`, `sugar_g`, `sodium_mg` | `3.1`, `14.4`, `1` | For **one** serving. Added in 0.5.0; sodium in milligrams |
| `favorite` | `yes` | `yes` / `no` (also `y`, `true`, `1`, `★`) |

## Import (Tool Manager → Food Log → Import → Upload CSV)

The uploaded file sits in the import folder until the tool is next opened, then it's merged and
deleted. The home screen shows a one-line result per file.

- **Which file is which** is decided by the header, not the file name: `date` + `weight` →
  weights; `date` + `food` → log; `food` only → saved foods. Anything else is skipped.
- Column order doesn't matter. Column names are not case-sensitive, and spaces become `_`
  (`Protein g` works). Extra columns are ignored.
- **Nothing is overwritten.** Log rows are skipped when the same day, meal, food, serving and
  quantity already exist. Weights are skipped for days that already have one. For saved foods,
  new serving sizes are added to an existing food (same name and brand) and existing ones are
  left alone.
- Rows with a bad date or missing required value are skipped silently.
- Importing a log row also saves its food, so it shows up in recent foods.

Import is meant for restoring an export or bringing in history from a spreadsheet or another
app. To bring in data from another app, rename its columns to match the tables above.

## foodlog-data.json

The tool's own storage file (see [Data and privacy](data-and-privacy.md)). It's the serialized
`CalData` class in `Model.kt`. Not meant to be edited by hand, but readable:

```json
{
  "foods":   [{ "id": 3, "name": "Banana", "brand": "", "code": "",
                "servings": [{ "label": "1 medium (118 g)", "grams": 118.0, "isUnit": false,
                               "nutrients": { "kcal": 105.0, "protein": 1.3, "carbs": 27.0, "fat": 0.4 } }],
                "favorite": true, "lastUsed": 1797369693124,
                "baseUnit": "g",
                "per100": { "kcal": 89.0, "protein": 1.1, "carbs": 22.8, "fat": 0.3 },
                "lastServing": "1 medium (118 g)" }],
  "entries": [{ "id": 4, "date": "2026-12-15", "meal": "BREAKFAST", "foodId": 3,
                "name": "Banana", "brand": "", "serving": { ... }, "quantity": 1.0 }],
  "weights": [{ "id": 5, "date": "2026-12-15", "value": 182.4, "unit": "LB" }],
  "goals":    { "kcal": 2000.0, "protein": 150.0, "carbs": 200.0, "fat": 65.0,
                "fiber": 30.0, "sugar": 50.0, "sodium": 2300.0 },
  "settings": { "weightUnit": "LB", "usFirst": true },
  "nextId": 6
}
```

Field notes (0.2.0):

- `per100` + `baseUnit` (`g` or `ml`) are what make a food convertible; every unit (g, oz, cup...)
  is computed from them, not stored. `baseUnit` is `""` when the weight is unknown.
- `grams` on a serving is its size in the base unit; `isUnit` marks plain units, which read as
  "150 g" instead of "2 × 1 cup".
- 0.1.0 stored Open Food Facts foods as "100 g" and "1 g" servings. `Food.migrated()` in
  `Model.kt` converts those on load.

Each log entry keeps its own copy of the serving, so editing or deleting a saved food never
changes past days. Unknown keys are ignored when reading, so adding a field with a default value
is a safe change; renaming or removing one is not, because older data would load without it.

Since 0.5.0 every `nutrients` / `per100` object can also hold `fiber`, `sugar` (grams) and
`sodium` (milligrams); missing means 0.
