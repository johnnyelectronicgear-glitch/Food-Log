package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One food as a row: name (and brand · usual amount) on the left, calories on the right. */
@Composable
fun FoodRow(food: Food, onClick: () -> Unit) {
    val serving = food.defaultPortion()
    val amount = serving?.let { Units.defaultAmount(it) } ?: 1.0
    ValueRow(
        title = (if (food.favorite) "★ " else "") + food.name,
        value = serving?.let { kcal(it.nutrients.kcal * amount) }.orEmpty(),
        detail = listOfNotNull(
            food.brand.takeIf { it.isNotBlank() },
            serving?.let { amountLabel(amount, it) },
        ).joinToString(" · "),
        onClick = onClick,
    )
}

@Composable
fun FieldRow(label: String, value: String, placeholder: String, onClick: () -> Unit) {
    LightTextField(
        label = "$label:",
        value = value,
        placeholder = placeholder,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 1f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
    )
}

/**
 * Pick what to add: your favorites and recent foods first (on the phone, offline), then an
 * online search on Open Food Facts, or typing a food in by hand. Returns true once something
 * was added to the log.
 */
class AddFoodScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    initialMeal: Meal,
) : CalScreen<Boolean>(sealedActivity) {

    private var meal by mutableStateOf(initialMeal)
    private var query by mutableStateOf("")

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        val matches = data.foods.filter { f ->
            words.all { w -> f.name.lowercase().contains(w) || f.brand.lowercase().contains(w) }
        }
        val favorites = matches.filter { it.favorite }.sortedBy { it.name.lowercase() }
        val recent = matches.filterNot { it.favorite }.sortedByDescending { it.lastUsed }.take(MAX_RECENT)

        CalPage(
            title = if (date == todayIso()) "Add food" else "Add · ${prettyDate(date)}",
            onBack = { goBack(false) },
        ) {
            FieldRow("Meal", meal.label, "") {
                chooseOption("Meal", Meal.entries.map { it.label }) { meal = Meal.entries[it] }
            }
            ListRow(
                title = "Scan barcode",
                detail = "Checks your saved foods, then Open Food Facts (sends only the barcode number)",
                onClick = { scan() },
            )
            FieldRow("Search", query, "food name") {
                askText("Search foods", query) { query = it }
            }

            if (query.isNotBlank()) {
                ListRow(
                    title = "Search Open Food Facts for \"$query\"",
                    detail = "Online · sends only these words to openfoodfacts.org",
                    onClick = {
                        navigateTo(
                            screenFactory = { OnlineResultsScreen(it, query, date, meal) },
                            resultCallback = { added -> if (added) goBack(true) },
                        )
                    },
                )
            }
            ListRow(
                title = "Enter manually",
                detail = "Type in calories and macros yourself",
                onClick = {
                    navigateTo(
                        screenFactory = { ManualFoodScreen(it, query, date, meal) },
                        resultCallback = { added -> if (added) goBack(true) },
                    )
                },
            )

            if (favorites.isNotEmpty()) {
                Divider()
                SectionHeader("Favorites", "kcal")
                favorites.forEach { FoodRow(it) { open(it) } }
            }
            if (recent.isNotEmpty()) {
                Divider()
                SectionHeader(if (query.isBlank()) "Recent" else "My foods", "kcal")
                recent.forEach { FoodRow(it) { open(it) } }
            }
            if (favorites.isEmpty() && recent.isEmpty()) {
                EmptyNote(
                    if (data.foods.isEmpty()) "Foods you add are saved here so they work offline next time. Search for one to start."
                    else "None of your saved foods match. Try Open Food Facts, or enter it manually.",
                )
            }
        }
    }

    private fun scan() {
        navigateTo(
            screenFactory = { ScanScreen(it) },
            resultCallback = { code ->
                val saved = repo.foodByBarcode(code)
                if (saved != null) {
                    open(saved)
                } else {
                    navigateTo(
                        screenFactory = { BarcodeScreen(it, code, date, meal) },
                        resultCallback = { added -> if (added) goBack(true) },
                    )
                }
            },
        )
    }

    private fun open(food: Food) {
        navigateTo(
            screenFactory = { AmountScreen(it, date, meal, foodId = food.id) },
            resultCallback = { added -> if (added) goBack(true) },
        )
    }

    private companion object {
        const val MAX_RECENT = 40
    }
}

/** Open Food Facts results for one search. Returns true once something was added to the log. */
class OnlineResultsScreen(
    sealedActivity: SealedLightActivity,
    private val query: String,
    private val date: String,
    private val meal: Meal,
) : CalScreen<Boolean>(sealedActivity) {

    private var results by mutableStateOf<List<OpenFoodFacts.Product>?>(null)
    private var error by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        LaunchedEffect(Unit) {
            if (results != null) return@LaunchedEffect
            try {
                results = withContext(Dispatchers.IO) { OpenFoodFacts.search(query, data.settings.usFirst) }
            } catch (e: Exception) {
                error = "Couldn't reach Open Food Facts.\n\nCheck your connection, or go back and enter the food manually."
                results = emptyList()
            }
        }

        CalPage(
            title = "\"$query\"",
            onBack = { goBack(false) },
            message = error,
            onDismissMessage = { error = null },
        ) {
            val list = results
            when {
                list == null -> EmptyNote("Searching Open Food Facts…")
                list.isEmpty() -> EmptyNote("No results. Try fewer or different words, or enter it manually.")
                else -> {
                    SectionHeader("From Open Food Facts", "kcal")
                    list.forEach { p ->
                        val s = p.firstServing
                        val amount = Units.defaultAmount(s)
                        ValueRow(
                            title = p.name,
                            value = kcal(s.nutrients.kcal * amount),
                            detail = listOfNotNull(p.brand.takeIf { it.isNotBlank() }, amountLabel(amount, s))
                                .joinToString(" · "),
                            onClick = { pick(p) },
                        )
                    }
                }
            }
        }
    }

    private fun pick(product: OpenFoodFacts.Product) {
        // saved to the phone so it shows up under Recent and works offline next time
        val foodId = repo.saveOnlineFood(product)
        navigateTo(
            screenFactory = { AmountScreen(it, date, meal, foodId = foodId) },
            resultCallback = { added -> if (added) goBack(true) },
        )
    }
}

/** Type a food in by hand. Returns true once it was added to the log. */
class ManualFoodScreen(
    sealedActivity: SealedLightActivity,
    initialName: String,
    private val date: String,
    private val meal: Meal,
    /** barcode of a scanned product Open Food Facts didn't know, so the next scan finds it */
    private val code: String = "",
) : CalScreen<Boolean>(sealedActivity) {

    private var name by mutableStateOf(initialName.replaceFirstChar { it.uppercase() })
    private var brand by mutableStateOf("")
    private var serving by mutableStateOf("1 serving")
    private var servingGrams by mutableStateOf<Double?>(null)
    private var calories by mutableStateOf<Double?>(null)
    private var protein by mutableStateOf<Double?>(null)
    private var carbs by mutableStateOf<Double?>(null)
    private var fat by mutableStateOf<Double?>(null)
    private var fiber by mutableStateOf<Double?>(null)
    private var sugar by mutableStateOf<Double?>(null)
    private var sodium by mutableStateOf<Double?>(null)
    private var message by mutableStateOf<String?>(null)
    /** set once saved, so coming back here and tapping NEXT again doesn't save a second copy */
    private var savedId: Long? = null

    @Composable
    override fun Content() {
        CalPage(
            title = "New food",
            onBack = { goBack(false) },
            bottomItems = listOf(LightBarButton.Text(text = "NEXT", onClick = { save() })),
            message = message,
            onDismissMessage = { message = null },
        ) {
            FieldRow("Name", name, "e.g. Oatmeal") { askText("Name", name) { name = it } }
            FieldRow("Brand", brand, "optional") { askText("Brand", brand) { brand = it } }
            if (code.isNotBlank()) EmptyNote("Barcode $code will be saved with this food.")
            FieldRow("Serving", serving, "e.g. 1 cup") { askText("Serving", serving, autoCapitalize = false) { serving = it } }
            FieldRow("Weighs", servingGrams?.let { "${it.trimmed()} g" }.orEmpty(), "grams, optional") {
                askNumber("Serving weight in grams (on the label)", servingGrams) { servingGrams = it.takeIf { g -> g > 0 } }
            }
            Divider()
            SectionHeader("In one serving")
            FieldRow("Calories", calories?.trimmed().orEmpty(), "kcal") { askNumber("Calories", calories) { calories = it } }
            FieldRow("Protein", protein?.trimmed().orEmpty(), "grams") { askNumber("Protein (g)", protein) { protein = it } }
            FieldRow("Carbs", carbs?.trimmed().orEmpty(), "grams") { askNumber("Carbs (g)", carbs) { carbs = it } }
            FieldRow("Fat", fat?.trimmed().orEmpty(), "grams") { askNumber("Fat (g)", fat) { fat = it } }
            FieldRow("Fiber", fiber?.trimmed().orEmpty(), "grams, optional") { askNumber("Fiber (g)", fiber) { fiber = it } }
            FieldRow("Sugar", sugar?.trimmed().orEmpty(), "grams, optional") { askNumber("Sugar (g)", sugar) { sugar = it } }
            FieldRow("Sodium", sodium?.trimmed().orEmpty(), "mg, optional") { askNumber("Sodium (mg)", sodium) { sodium = it } }
            EmptyNote(
                "Saved on your phone so you can pick it again later. With the serving weight, " +
                    "you can also log it in g, oz, lb or kg.",
            )
        }
    }

    private fun save() {
        val kcal = calories
        if (name.isBlank() || kcal == null) {
            message = "Add a name and calories first."
            return
        }
        savedId?.let { repo.deleteFood(it) }
        val foodId = repo.addFood(
            name = name.trim(),
            brand = brand.trim(),
            serving = Serving(
                serving.ifBlank { "1 serving" },
                Nutrients(
                    kcal, protein ?: 0.0, carbs ?: 0.0, fat ?: 0.0,
                    fiber = fiber ?: 0.0, sugar = sugar ?: 0.0, sodium = sodium ?: 0.0,
                ),
            ),
            servingGrams = servingGrams,
            code = code,
        )
        savedId = foodId
        navigateTo(
            screenFactory = { AmountScreen(it, date, meal, foodId = foodId) },
            resultCallback = { added -> if (added) goBack(true) },
        )
    }
}
