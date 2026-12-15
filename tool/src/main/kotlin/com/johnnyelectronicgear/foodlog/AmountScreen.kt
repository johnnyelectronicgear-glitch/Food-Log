package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp

/**
 * Choose amount, unit and meal, then add the food to the log. Pass [entryId] instead of
 * [foodId] to edit (or delete) something already logged. Returns true once saved.
 *
 * Units: a food whose weight is known converts between its servings, g, oz, lb and kg (drinks:
 * ml, fl oz, cup, tbsp, tsp, L). Cups and spoons of solid foods depend on the food, so you add
 * them once per food ("1 cup = 140 g") and they're saved with it.
 */
class AmountScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    initialMeal: Meal,
    private val foodId: Long? = null,
    private val entryId: Long? = null,
) : CalScreen<Boolean>(sealedActivity) {

    private var meal by mutableStateOf(initialMeal)
    private var portion by mutableStateOf<Serving?>(null)
    private var quantity by mutableStateOf<Double?>(null)
    private var message by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val entry = entryId?.let { id -> data.entries.find { it.id == id } }
        val food = data.food(foodId ?: entry?.foodId)
        if (food == null && entry == null) {
            CalPage(title = "Food", onBack = { goBack(false) }) { EmptyNote("This food was deleted.") }
            return
        }

        // every way to measure it, plus the logged one if the food no longer has it
        val portions = buildList {
            food?.portions()?.let { addAll(it) }
            entry?.serving?.let { s -> if (none { it.label == s.label }) add(0, s) }
        }
        val current = portion ?: entry?.serving ?: food?.defaultPortion() ?: portions.first()
        val qty = quantity ?: entry?.quantity ?: Units.defaultAmount(current)
        val total = current.nutrients * qty
        val editing = entry != null
        val step = Units.step(current)

        CalPage(
            title = food?.name ?: entry!!.name,
            onBack = { goBack(false) },
            rightButton = if (editing) LightBarButton.LightIcon(icon = LightIcons.TRASH, onClick = {
                confirm("Delete ${entry!!.name} from ${dayName(entry.date)}?", "DELETE") {
                    repo.deleteEntry(entry.id)
                    goBack(true)
                }
            }) else null,
            bottomItems = listOf(
                LightBarButton.Text(text = "–", onClick = { quantity = roundAmount((qty - step).coerceAtLeast(step)) }),
                LightBarButton.Text(text = if (editing) "SAVE" else "ADD", onClick = {
                    if (editing) repo.updateEntry(entry!!.id, meal, current, qty)
                    else repo.addEntry(date, meal, food!!, current, qty)
                    goBack(true)
                }),
                LightBarButton.Text(text = "+", onClick = { quantity = roundAmount(qty + step) }),
            ),
            message = message,
            onDismissMessage = { message = null },
        ) {
            val brand = food?.brand ?: entry?.brand
            if (!brand.isNullOrBlank()) SectionHeader(brand)

            LightText(
                text = "${kcal(total.kcal)} kcal",
                variant = LightTextVariant.Heading,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
            LightText(
                text = "Protein ${grams(total.protein)} · Carbs ${grams(total.carbs)} · Fat ${grams(total.fat)}",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(bottom = 0.5f.gridUnitsAsDp()),
            )

            FieldRow("Amount", qty.trimmed(), "") {
                askNumber(if (current.isUnit) "Amount in ${current.label}" else "How many × ${current.label}", qty) {
                    if (it > 0) quantity = it
                }
            }
            FieldRow(if (current.isUnit) "Unit" else "Serving", current.label, "") {
                if (portions.size > 1) {
                    chooseOption("Measure in", portions.map { describe(it) }) { i ->
                        val picked = portions[i]
                        quantity = Units.convert(qty, current, picked)
                        portion = picked
                    }
                }
            }
            if (!current.isUnit && current.grams != null && food?.baseUnit?.isNotEmpty() == true) {
                EmptyNote("= ${(qty * current.grams).trimmed()} ${food.baseUnit}")
            }
            FieldRow("Meal", meal.label, "") {
                chooseOption("Meal", Meal.entries.map { it.label }) { meal = Meal.entries[it] }
            }

            if (food != null) {
                Divider()
                ListRow(
                    title = "+ Add a serving or unit",
                    detail = if (food.per100 != null) "e.g. 1 cup = 140 ${food.baseUnit}, 1 slice = 28 ${food.baseUnit}"
                    else "e.g. 1 bowl = 2 servings",
                    onClick = { addServing(food) },
                )
                // a food without a known weight must keep at least one serving
                val own = if (food.per100 != null) food.servings else food.servings.drop(1)
                if (own.isNotEmpty()) {
                    ListRow(
                        title = "Remove a serving",
                        detail = "Delete a serving you don't need",
                        onClick = {
                            chooseOption("Remove which?", own.map { it.label }) { i ->
                                val label = own[i].label
                                repo.deleteServing(food.id, label)
                                if (current.label == label) portion = null
                            }
                        },
                    )
                }
                ListRow(
                    title = if (food.favorite) "★ Favorite" else "☆ Add to favorites",
                    detail = if (food.favorite) "Tap to remove from favorites" else "Favorites are listed first",
                    onClick = { repo.toggleFavorite(food.id) },
                )
            }
            if (editing) {
                EmptyNote("Logged ${dayName(entry!!.date)} · ${entry.amountLabel()}")
            }
        }
    }

    /** "oz · 164 kcal" / "1 serving (170 g) · 90 kcal" */
    private fun describe(s: Serving): String =
        "${if (s.isUnit) "per 1 ${s.label}" else s.label} · ${kcal(s.nutrients.kcal)} kcal"

    /** asks for a name, then how big one is; saves it with the food and switches to it */
    private fun addServing(food: Food) {
        askText("Name, e.g. cup, slice, scoop", "", autoCapitalize = false) { raw ->
            val name = raw.trim().removePrefix("1 ").trim()
            if (name.isEmpty()) return@askText
            if (food.per100 != null) {
                askNumber("1 $name = how many ${food.baseUnit}?", null) { size ->
                    repo.addCustomServing(food.id, name, grams = size, servings = null)?.let { use(it) }
                }
            } else {
                val first = food.servings.firstOrNull()?.label ?: "serving"
                askNumber("1 $name = how many × $first?", null) { count ->
                    repo.addCustomServing(food.id, name, grams = null, servings = count)?.let { use(it) }
                }
            }
        }
    }

    private fun use(s: Serving) {
        portion = s
        quantity = 1.0
    }

    private fun roundAmount(v: Double) = Math.round(v * 100) / 100.0
}
