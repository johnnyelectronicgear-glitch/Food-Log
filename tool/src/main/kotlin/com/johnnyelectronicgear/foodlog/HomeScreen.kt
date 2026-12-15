package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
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
            title = "Food Log  $CAL_VERSION",
            onBack = null,
            bottomItems = listOf(
                LightBarButton.Text(text = "ADD FOOD", onClick = {
                    navigateTo(screenFactory = { AddFoodScreen(it, today, Meal.forTime()) })
                }),
            ),
            message = message,
            onDismissMessage = { message = null },
        ) {
            LightText(
                text = "${kcal(total.kcal)} / ${kcal(goals.kcal)}",
                variant = LightTextVariant.Title,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()),
            )
            LightText(
                text = if (left >= 0) "${kcal(left)} kcal left" else "${kcal(abs(left))} kcal over",
                variant = LightTextVariant.Copy,
                lighten = true,
            )
            SectionLabel("Macros")
            MacroLine("Protein", total.protein, goals.protein)
            MacroLine("Carbs", total.carbs, goals.carbs)
            MacroLine("Fat", total.fat, goals.fat)

            SectionLabel("Today")
            val todays = data.entriesOn(today)
            if (todays.isEmpty()) {
                EmptyNote("Nothing logged yet today.")
            } else {
                val byMeal = todays.groupBy { it.meal }
                Meal.entries.filter { byMeal.containsKey(it) }.forEach { meal ->
                    val items = byMeal.getValue(meal)
                    ListRow(
                        title = "${meal.label}  ${kcal(items.sumOf { it.total.kcal })}",
                        detail = items.joinToString(", ") { it.name },
                        onClick = { openLog(today) },
                    )
                }
            }

            SectionLabel("More")
            ListRow(
                title = "Daily log",
                detail = "Today and earlier days · edit or delete",
                onClick = { openLog(today) },
            )
            val lastWeight = data.weightsByDate.firstOrNull()
            ListRow(
                title = "Weight",
                detail = lastWeight?.let {
                    "${it.valueIn(data.settings.weightUnit).let { v -> (Math.round(v * 10) / 10.0).trimmed() }} " +
                        "${data.settings.weightUnit.label} · ${dayName(it.date)}"
                } ?: "No weights logged yet",
                onClick = { navigateTo(screenFactory = { WeightScreen(it) }) },
            )
            ListRow(
                title = "Goals & settings",
                detail = "${kcal(goals.kcal)} kcal · P ${grams(goals.protein)} · C ${grams(goals.carbs)} · F ${grams(goals.fat)}",
                onClick = { navigateTo(screenFactory = { GoalsScreen(it) }) },
            )
        }
    }

    @Composable
    private fun MacroLine(label: String, eaten: Double, goal: Double) {
        LightText(
            text = "$label  ${eaten.roundToInt()} / ${grams(goal)}",
            variant = LightTextVariant.Copy,
            modifier = Modifier.padding(vertical = 0.15f.gridUnitsAsDp()),
        )
    }

    private fun openLog(date: String) {
        navigateTo(screenFactory = { DayLogScreen(it, date) })
    }
}
