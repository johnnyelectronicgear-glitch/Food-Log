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
 * Choose serving, amount and meal, then add the food to the log. Pass [entryId] instead of
 * [foodId] to edit (or delete) something already logged. Returns true once saved.
 */
class AmountScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    initialMeal: Meal,
    private val foodId: Long? = null,
    private val entryId: Long? = null,
) : CalScreen<Boolean>(sealedActivity) {

    private var meal by mutableStateOf(initialMeal)
    private var serving by mutableStateOf<Serving?>(null)
    private var quantity by mutableStateOf<Double?>(null)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val entry = entryId?.let { id -> data.entries.find { it.id == id } }
        val food = data.food(foodId ?: entry?.foodId)
        if (food == null && entry == null) {
            CalPage(title = "Food", onBack = { goBack(false) }) { EmptyNote("This food was deleted.") }
            return
        }

        // the serving list: the food's own, plus the logged one if the food no longer has it
        val servings = buildList {
            food?.servings?.let { addAll(it) }
            entry?.serving?.let { s -> if (none { it.label == s.label }) add(0, s) }
        }
        val current = serving ?: entry?.serving ?: servings.first()
        val qty = quantity ?: entry?.quantity ?: defaultQuantity(current)
        val total = current.nutrients * qty
        val editing = entry != null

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
                LightBarButton.Text(text = "–", onClick = { quantity = (qty - step(current)).coerceAtLeast(step(current)) }),
                LightBarButton.Text(text = if (editing) "SAVE" else "ADD", onClick = {
                    if (editing) repo.updateEntry(entry!!.id, meal, current, qty)
                    else repo.addEntry(date, meal, food!!, current, qty)
                    goBack(true)
                }),
                LightBarButton.Text(text = "+", onClick = { quantity = qty + step(current) }),
            ),
        ) {
            val brand = food?.brand ?: entry?.brand
            if (!brand.isNullOrBlank()) SectionLabel(brand)

            LightText(
                text = "${kcal(total.kcal)} kcal",
                variant = LightTextVariant.Title,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
            LightText(
                text = "Protein ${grams(total.protein)} · Carbs ${grams(total.carbs)} · Fat ${grams(total.fat)}",
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(bottom = 0.5f.gridUnitsAsDp()),
            )

            FieldRow("Serving", current.label, "") {
                if (servings.size > 1) {
                    chooseOption("Serving", servings.map { "${it.label} · ${kcal(it.nutrients.kcal)} kcal" }) { i ->
                        val picked = servings[i]
                        // switching between "grams" and a serving changes what the amount means
                        if (isPerUnit(picked) != isPerUnit(current)) quantity = defaultQuantity(picked)
                        serving = picked
                    }
                }
            }
            FieldRow(if (isPerUnit(current)) "Amount (${unitOf(current)})" else "Amount", qty.trimmed(), "") {
                askNumber(if (isPerUnit(current)) "Amount in ${unitOf(current)}" else "Number of servings", qty) {
                    if (it > 0) quantity = it
                }
            }
            FieldRow("Meal", meal.label, "") {
                chooseOption("Meal", Meal.entries.map { it.label }) { meal = Meal.entries[it] }
            }

            if (food != null) {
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

    private fun isPerUnit(s: Serving) = s.label == GRAM_SERVING || s.label == ML_SERVING

    private fun unitOf(s: Serving) = if (s.label == ML_SERVING) "ml" else "g"

    private fun defaultQuantity(s: Serving) = if (isPerUnit(s)) 100.0 else 1.0

    /** what – and + change the amount by */
    private fun step(s: Serving) = if (isPerUnit(s)) 10.0 else 0.5
}
