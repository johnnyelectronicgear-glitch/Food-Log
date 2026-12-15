package com.johnnyelectronicgear.foodlog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import java.time.LocalDate

/** Everything eaten on one day, grouped by meal. Tap an item to edit or delete it. */
class DayLogScreen(
    sealedActivity: SealedLightActivity,
    initialDate: String,
) : CalScreen<Unit>(sealedActivity) {

    private var date by mutableStateOf(LocalDate.parse(initialDate))

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val iso = date.toString()
        val entries = data.entriesOn(iso)
        val total = data.totalOn(iso)
        val today = LocalDate.now()

        CalPage(
            title = dayName(iso),
            onBack = { goBack() },
            rightButton = LightBarButton.Text(text = "ADD", onClick = {
                val meal = if (date == today) Meal.forTime() else Meal.SNACKS
                navigateTo(screenFactory = { AddFoodScreen(it, iso, meal) })
            }),
            bottomItems = listOf(
                LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { date = date.minusDays(1) }),
                LightBarButton.Text(text = "TODAY", enabled = date != today, onClick = { date = today }),
                LightBarButton.LightIcon(
                    icon = LightIcons.ARROW_RIGHT,
                    enabled = date.isBefore(today),
                    onClick = { if (date.isBefore(today)) date = date.plusDays(1) },
                ),
            ),
        ) {
            LightText(
                text = "${kcal(total.kcal)} of ${kcal(data.goals.kcal)} kcal",
                variant = LightTextVariant.Copy,
            )
            LightText(text = total.macrosLine(), variant = LightTextVariant.Detail, lighten = true)

            if (entries.isEmpty()) {
                EmptyNote("Nothing logged on ${prettyDate(iso)}.")
            }
            val byMeal = entries.groupBy { it.meal }
            Meal.entries.filter { byMeal.containsKey(it) }.forEach { meal ->
                val items = byMeal.getValue(meal).sortedBy { it.id }
                SectionLabel("${meal.label} · ${kcal(items.sumOf { it.total.kcal })}")
                items.forEach { e ->
                    ListRow(
                        title = e.name,
                        detail = "${e.amountLabel()} · ${kcal(e.total.kcal)} kcal",
                        onClick = {
                            navigateTo(screenFactory = { AmountScreen(it, e.date, e.meal, entryId = e.id) })
                        },
                    )
                }
            }
        }
    }
}
