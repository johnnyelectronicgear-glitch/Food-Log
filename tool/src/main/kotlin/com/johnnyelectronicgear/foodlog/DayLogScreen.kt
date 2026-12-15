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
import com.thelightphone.sdk.ui.gridUnitsAsDp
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
            ValueRow(
                title = "${kcal(total.kcal)} kcal",
                value = "of ${kcal(data.goals.kcal)}",
                detail = total.macrosLine(),
                lightenValue = true,
            )
            ThinBar(
                progressOf(total.kcal, data.goals.kcal),
                modifier = Modifier.padding(end = 1f.gridUnitsAsDp(), bottom = 0.2f.gridUnitsAsDp()),
            )

            // every meal gets a section, so you can add straight to an empty one
            val byMeal = entries.groupBy { it.meal }
            Meal.entries.forEach { meal ->
                val items = byMeal[meal].orEmpty().sortedBy { it.id }
                Divider()
                SectionHeader(meal.label, if (items.isEmpty()) "–" else kcal(items.sumOf { it.total.kcal }))
                items.forEach { e ->
                    ValueRow(
                        title = e.name,
                        value = kcal(e.total.kcal),
                        detail = e.amountLabel(),
                        onClick = {
                            navigateTo(screenFactory = { AmountScreen(it, e.date, e.meal, entryId = e.id) })
                        },
                    )
                }
                ValueRow(
                    title = "+ Add to ${meal.label.lowercase()}",
                    value = "",
                    onClick = { navigateTo(screenFactory = { AddFoodScreen(it, iso, meal) }) },
                )
            }
        }
    }
}
