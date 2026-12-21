package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.lightClickable
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Today at a glance: calories eaten vs. goal, macros, and one button to add food. */
@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) : CalScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        var message by remember { mutableStateOf<String?>(null) }
        val today = todayIso()

        // pick up any CSV uploaded through the Tool Manager since we were last on screen
        LaunchedEffect(Unit) {
            val summary = withContext(Dispatchers.IO) {
                repo.refreshExports()
                repo.importPending()
            }
            if (summary != null) message = "Imported\n\n$summary"
        }

        val total = data.totalOn(today)
        val goals = data.goals
        val left = goals.kcal - total.kcal

        CalPage(
            title = prettyDate(today),
            onBack = null,
            rightButton = LightBarButton.LightIcon(icon = LightIcons.SETTINGS, onClick = {
                navigateTo(screenFactory = { GoalsScreen(it) })
            }),
            bottomItems = listOf(
                LightBarButton.Text(text = "ADD FOOD", onClick = {
                    navigateTo(screenFactory = { AddFoodScreen(it, today, Meal.forTime()) })
                }),
            ),
            message = message,
            onDismissMessage = { message = null },
        ) {
            // calories: number on the left, what's left on the right, bar underneath
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .lightClickable { topFoods(today, Nutrient.CALORIES) }
                    .padding(end = 1f.gridUnitsAsDp(), top = 0.5f.gridUnitsAsDp()),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LightText(text = "${kcal(total.kcal)} kcal", variant = LightTextVariant.Heading)
                    LightText(text = "of ${kcal(goals.kcal)}", variant = LightTextVariant.Detail, lighten = true)
                }
                LightText(
                    text = if (left >= 0) "${kcal(left)} left" else "${kcal(abs(left))} over",
                    variant = LightTextVariant.Copy,
                    align = TextAlign.End,
                )
            }
            ThinBar(
                progressOf(total.kcal, goals.kcal),
                modifier = Modifier.padding(end = 1f.gridUnitsAsDp(), top = 0.3f.gridUnitsAsDp(), bottom = 0.3f.gridUnitsAsDp()),
            )
            listOf(Nutrient.PROTEIN, Nutrient.CARBS, Nutrient.FAT).forEach { n ->
                GoalBar(
                    label = "${n.label} ›",
                    eaten = n.number(n.of(total)),
                    goal = n.amount(n.goal(goals)),
                    progress = progressOf(n.of(total), n.goal(goals)),
                    onClick = { topFoods(today, n) },
                )
            }
            ValueRow(
                title = "More nutrients",
                value = "›",
                detail = "Fiber ${total.fiber.roundToInt()}/${grams(goals.fiber)} · " +
                    "Sugar ${total.sugar.roundToInt()}/${grams(goals.sugar)} · " +
                    "Sodium ${kcal(total.sodium)}/${kcal(goals.sodium)} mg",
                onClick = { navigateTo(screenFactory = { MoreNutrientsScreen(it, today) }) },
            )

            Divider(modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()))
            SectionHeader("Today")
            val todays = data.entriesOn(today)
            if (todays.isEmpty()) {
                EmptyNote("Nothing logged yet today.")
            } else {
                val byMeal = todays.groupBy { it.meal }
                Meal.entries.filter { byMeal.containsKey(it) }.forEach { meal ->
                    val items = byMeal.getValue(meal)
                    ValueRow(
                        title = meal.label,
                        value = kcal(items.sumOf { it.total.kcal }),
                        detail = items.joinToString(", ") { it.name },
                        onClick = { openLog(today) },
                    )
                }
            }

            Divider()
            ValueRow(
                title = "Daily log",
                value = "›",
                detail = "Any day: look back or plan ahead",
                onClick = { openLog(today) },
            )
            val lastWeight = data.weightsByDate.firstOrNull()
            ValueRow(
                title = "Weight",
                value = lastWeight?.let { "${oneDecimal(it.valueIn(data.settings.weightUnit))} ${data.settings.weightUnit.label}" } ?: "›",
                detail = lastWeight?.let { dayName(it.date) } ?: "No weights logged yet",
                onClick = { navigateTo(screenFactory = { WeightScreen(it) }) },
            )
        }
    }

    private fun topFoods(date: String, nutrient: Nutrient) {
        navigateTo(screenFactory = { TopFoodsScreen(it, date, nutrient) })
    }

    private fun openLog(date: String) {
        navigateTo(screenFactory = { DayLogScreen(it, date) })
    }
}
