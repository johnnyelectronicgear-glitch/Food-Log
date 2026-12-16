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
import java.time.YearMonth

/**
 * One day's food, grouped by meal; tap an item to edit or delete it. Works for any day: past
 * days to look back, future days to plan ahead (marked "Planned"). MONTH shows a calendar to jump
 * to a day: a dot marks days with food logged, a ring days with food planned.
 */
class DayLogScreen(
    sealedActivity: SealedLightActivity,
    initialDate: String,
) : CalScreen<Unit>(sealedActivity) {

    private var date by mutableStateOf(LocalDate.parse(initialDate))
    private var calendar by mutableStateOf(false)
    private var month by mutableStateOf(YearMonth.from(LocalDate.parse(initialDate)))

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val iso = date.toString()
        val entries = data.entriesOn(iso)
        val total = data.totalOn(iso)
        val today = LocalDate.now()

        if (calendar) {
            val days = data.entries.map { it.date }.toSet()
            CalPage(
                title = "Daily log",
                onBack = { goBack() },
                rightButton = LightBarButton.Text(text = "DAY", onClick = { calendar = false }),
                bottomItems = listOf(
                    LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { month = month.minusMonths(1) }),
                    LightBarButton.Text(text = "TODAY", onClick = { month = YearMonth.now() }),
                    LightBarButton.LightIcon(icon = LightIcons.ARROW_RIGHT, onClick = { month = month.plusMonths(1) }),
                ),
            ) {
                MonthCalendar(
                    month = month,
                    today = today,
                    hasEntry = { day -> day.toString() in days },
                    onDayClick = { day ->
                        date = day
                        calendar = false
                    },
                    allowFuture = true,
                )
                EmptyNote("Tap a day to open it. A dot means food logged, a ring means food planned.")
            }
            return
        }

        CalPage(
            title = dayName(iso),
            onBack = { goBack() },
            rightButton = LightBarButton.Text(text = "MONTH", onClick = {
                month = YearMonth.from(date)
                calendar = true
            }),
            bottomItems = listOf(
                LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { date = date.minusDays(1) }),
                LightBarButton.Text(text = "TODAY", enabled = date != today, onClick = { date = today }),
                LightBarButton.LightIcon(icon = LightIcons.ARROW_RIGHT, onClick = { date = date.plusDays(1) }),
            ),
        ) {
            if (date.isAfter(today)) SectionHeader("Planned · ${prettyDate(iso)}")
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
