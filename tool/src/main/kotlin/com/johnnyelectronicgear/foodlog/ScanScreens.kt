package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.LightQrCodeScanner
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarcodeFormats
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Camera barcode scanner (Light SDK). Reads the barcode on the phone itself; camera images
 * aren't saved or sent anywhere. Returns the barcode number.
 */
class ScanScreen(sealedActivity: SealedLightActivity) : CalScreen<String>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        var pendingScan by remember { mutableStateOf<String?>(null) }

        LightTheme(colors = themeColors) {
            LightQrCodeScanner(
                title = "Scan barcode",
                formats = PRODUCT_FORMATS,
                onScanned = {},
                onScannedBarcode = { pendingScan = it.value },
                onBack = { goBack(null) },
                modifier = Modifier.background(LightThemeTokens.colors.background),
            )
        }

        // leave the scanner before the next screen opens (the SDK asks for this)
        LaunchedEffect(pendingScan) {
            val value = pendingScan?.filter { it.isDigit() } ?: return@LaunchedEffect
            pendingScan = null
            if (value.isNotEmpty()) goBack(value)
        }
    }

    private companion object {
        /** the barcodes printed on food packaging */
        val PRODUCT_FORMATS = listOf(
            LightBarcodeFormats.EAN_13, LightBarcodeFormats.EAN_8,
            LightBarcodeFormats.UPC_A, LightBarcodeFormats.UPC_E,
        )
    }
}

/**
 * Looks a scanned barcode up on Open Food Facts (sends only the barcode number). Found: tap it
 * to pick an amount. Not found: enter the food by hand, and the barcode is saved with it.
 * Returns true once something was added to the log.
 */
class BarcodeScreen(
    sealedActivity: SealedLightActivity,
    private val code: String,
    private val date: String,
    private val meal: Meal,
) : CalScreen<Boolean>(sealedActivity) {

    private var done by mutableStateOf(false)
    private var product by mutableStateOf<OpenFoodFacts.Product?>(null)
    private var failed by mutableStateOf(false)

    @Composable
    override fun Content() {
        LaunchedEffect(Unit) {
            if (done) return@LaunchedEffect
            try {
                product = withContext(Dispatchers.IO) { OpenFoodFacts.lookupBarcode(code) }
            } catch (e: Exception) {
                failed = true
            }
            done = true
        }

        CalPage(title = "Barcode", onBack = { goBack(false) }) {
            SectionLabel(code)
            val p = product
            when {
                !done -> EmptyNote("Looking up this barcode on Open Food Facts…")
                p != null -> {
                    val s = p.firstServing
                    ListRow(
                        title = p.name,
                        detail = listOfNotNull(
                            p.brand.takeIf { it.isNotBlank() },
                            "${amountLabel(Units.defaultAmount(s), s)} · ${kcal(s.nutrients.kcal * Units.defaultAmount(s))} kcal",
                        ).joinToString(" · "),
                        onClick = { pick(p) },
                    )
                    EmptyNote("From Open Food Facts. Tap it to choose an amount. It's saved on your phone, so the next scan works offline.")
                }
                failed -> EmptyNote("Couldn't reach Open Food Facts. Check your connection, or enter the food manually.")
                else -> EmptyNote("Open Food Facts doesn't know this barcode yet. Enter the food manually and the barcode is saved with it, so the next scan finds it.")
            }
            if (done) {
                ListRow(
                    title = "Enter manually",
                    detail = "Type in calories and macros from the label",
                    onClick = {
                        navigateTo(
                            screenFactory = { ManualFoodScreen(it, "", date, meal, code = code) },
                            resultCallback = { added -> if (added) goBack(true) },
                        )
                    },
                )
            }
        }
    }

    private fun pick(p: OpenFoodFacts.Product) {
        val foodId = repo.saveOnlineFood(p)
        navigateTo(
            screenFactory = { AmountScreen(it, date, meal, foodId = foodId) },
            resultCallback = { added -> if (added) goBack(true) },
        )
    }
}
