package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlin.math.roundToInt

/**
 * The foods that gave the most of one nutrient on a day, with each one's share. The same food
 * eaten more than once that day is one line.
 */
class TopFoodsScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
    private val nutrient: Nutrient,
) : CalScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val entries = data.entriesOn(date)
        val total = nutrient.of(data.totalOn(date))
        val goal = nutrient.goal(data.goals)
        val rows = entries
            .groupBy { it.name.lowercase() to it.brand.lowercase() }
            .map { (_, items) -> items.first() to items.sumOf { nutrient.of(it.total) } }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }

        CalPage(title = "${nutrient.label} · ${dayName(date)}", onBack = { goBack() }) {
            ValueRow(
                title = nutrient.amount(total),
                value = "${if (nutrient.isLimit) "limit" else "of"} ${nutrient.amount(goal)}",
                lightenValue = true,
            )
            ThinBar(
                progressOf(total, goal),
                modifier = Modifier.padding(end = 1f.gridUnitsAsDp(), bottom = 0.2f.gridUnitsAsDp()),
            )
            Divider()
            SectionHeader("Top foods", "share")
            if (rows.isEmpty()) {
                EmptyNote(if (entries.isEmpty()) "Nothing logged on this day." else "None of this day's food lists ${nutrient.label.lowercase()}.")
            }
            rows.forEach { (entry, amount) ->
                val share = if (total > 0) (amount / total * 100).roundToInt() else 0
                ValueRow(
                    title = entry.name,
                    value = "${nutrient.amount(amount)}  ${share}%",
                    detail = entry.brand.takeIf { it.isNotBlank() },
                )
            }
            if (nutrient.isNew) {
                EmptyNote("Food logged before version 0.5.0, or without ${nutrient.label.lowercase()} on its label, counts as 0.")
            }
        }
    }
}

/** Fiber, sugar and sodium for a day against their goal / limits. Tap one for its top foods. */
class MoreNutrientsScreen(
    sealedActivity: SealedLightActivity,
    private val date: String,
) : CalScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val total = data.totalOn(date)
        CalPage(title = "More nutrients · ${dayName(date)}", onBack = { goBack() }) {
            listOf(Nutrient.FIBER, Nutrient.SUGAR, Nutrient.SODIUM).forEach { n ->
                val eaten = n.of(total)
                val goal = n.goal(data.goals)
                GoalBar(
                    label = "${n.label}${if (n.isLimit) " (limit)" else ""} ›",
                    eaten = n.number(eaten),
                    goal = n.amount(goal) + if (n.isLimit && eaten > goal) " · over" else "",
                    progress = progressOf(eaten, goal),
                    onClick = { navigateTo(screenFactory = { TopFoodsScreen(it, date, n) }) },
                )
            }
            Divider(modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp()))
            EmptyNote(
                "Fiber, sugar (total sugars) and sodium come from Open Food Facts when the label lists them, " +
                    "or from what you type in. Food logged before version 0.5.0 counts as 0. " +
                    "Change the goal and limits in settings (⚙ on Home).",
            )
        }
    }
}
