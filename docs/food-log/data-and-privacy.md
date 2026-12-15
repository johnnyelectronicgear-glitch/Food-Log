# Data and privacy

## Where data is stored

Everything lives in one file in the tool's private app storage on the phone:
`foodlog-data.json` (`context.filesDir`). Other apps can't read it. It holds the saved foods,
the log, weights, goals and settings (see [File formats](file-formats.md#foodlog-datajson)).

- **Saving:** after every change, written to `foodlog-data.json.tmp` and then renamed over the
  real file, so a crash mid-write doesn't leave a half-written file.
- **Corrupt file:** if the file can't be read at startup, it's copied to
  `foodlog-data.json.broken` and the tool starts empty. Nothing is deleted. Recovering it needs
  the file pulled off the phone, which today means adb.
- **Updating the tool** keeps the data. **Uninstalling** deletes it, so export first.
- **Backups:** the Export folder is marked `canBeBackedUp`, so it's included in the Tool
  Manager's backups. The CSVs in it are enough to rebuild everything except goals and settings
  (see [File formats](file-formats.md)).

## What leaves the phone

| When | Sent to | What is sent |
|---|---|---|
| You tap **Search Open Food Facts** | `search.openfoodfacts.org` over HTTPS | The search words, a filter for US products (if US-first is on), and a User-Agent `FoodLogLightPhoneTool/<version> (+repo URL)` |
| You scan a barcode that isn't among your saved foods | `world.openfoodfacts.org/api/v2/product/<barcode>.json` over HTTPS | The barcode number and the same User-Agent |

That is the only network code (`OpenFoodFacts.kt`), and the `INTERNET` permission in
`lighttool.toml` is only there for it. Like any web request, Open Food Facts can also see the
phone's IP address. Nothing about your log, weight, goals or identity is sent. No accounts, ads,
analytics, crash reporting or tracking.

If US-first is on and the US search finds nothing, a second, worldwide search is sent with the
same words.

## Camera

The `CAMERA` permission (added in 0.2.0) is used only while the barcode scanner is open
(`ScanScreens.kt`). The scanner is the Light SDK's own (`LightQrCodeScanner`, using ML Kit on the
phone). Only the decoded barcode number comes back to Food Log; camera images are never saved or
sent anywhere.

## What reaches your computer

The Tool Manager (over USB, in your own browser) can download the export files and upload
import files. That's a local connection between the phone and your computer, not the internet.

## Rule for future changes

Any new feature that sends data off the phone must be listed in the table above and in the
README, and the screen that triggers it should say so. The same goes for any new permission in
`lighttool.toml`.

## Open Food Facts

Open Food Facts is a free, crowd-sourced food database run by a non-profit. Its data is under
the [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/). Nutrition values
can be wrong or missing. Products with no calorie value are left out of the results; a missing
protein, carb or fat value is treated as 0.
