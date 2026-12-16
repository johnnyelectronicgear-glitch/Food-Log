package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Weight log, as a month calendar with a dot on each logged day, or a newest-first list. */
class WeightScreen(sealedActivity: SealedLightActivity) : CalScreen<Unit>(sealedActivity) {

    private var calendar by mutableStateOf(false)
    private var month by mutableStateOf(YearMonth.now())

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val unit = data.settings.weightUnit
        val sorted = data.weightsByDate
        val today = LocalDate.now()

        CalPage(
            title = "Weight",
            onBack = { goBack() },
            rightButton = LightBarButton.Text(
                text = if (calendar) "LIST" else "MONTH",
                onClick = { calendar = !calendar },
            ),
            bottomItems = if (calendar) listOf(
                LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { month = month.minusMonths(1) }),
                LightBarButton.Text(text = "TODAY", onClick = { month = YearMonth.now() }),
                LightBarButton.LightIcon(icon = LightIcons.ARROW_RIGHT, onClick = { month = month.plusMonths(1) }),
            ) else listOf(
                LightBarButton.Text(text = "LOG WEIGHT", onClick = { editDay(today.toString(), data) }),
            ),
        ) {
            if (calendar) {
                val byDate = data.weights.associateBy { it.date }
                MonthCalendar(
                    month = month,
                    today = today,
                    hasEntry = { day -> byDate.containsKey(day.toString()) },
                    onDayClick = { day -> editDay(day.toString(), data) },
                )
                EmptyNote("Tap a day to log or change its weight.")
                val inMonth = sorted.filter { it.date.startsWith(month.toString()) }
                if (inMonth.isNotEmpty()) {
                    Divider()
                    SectionHeader(month.month.getDisplayName(TextStyle.FULL, Locale.US))
                }
                inMonth.forEach { w -> WeightRow(w, sorted, unit, data) }
            } else {
                if (sorted.isEmpty()) EmptyNote("No weights yet. Tap LOG WEIGHT to add today's.")
                sorted.forEach { w -> WeightRow(w, sorted, unit, data) }
            }
        }
    }

    @Composable
    private fun WeightRow(w: WeightEntry, sorted: List<WeightEntry>, unit: WeightUnit, data: CalData) {
        val previous = sorted.getOrNull(sorted.indexOf(w) + 1)
        val change = previous?.let { p ->
            val c = w.valueIn(unit) - p.valueIn(unit)
            "${if (c >= 0) "+" else "–"}${oneDecimal(kotlin.math.abs(c))} since ${prettyDate(p.date)}"
        }
        ValueRow(
            title = dayName(w.date),
            value = "${oneDecimal(w.valueIn(unit))} ${unit.label}",
            detail = change,
            onClick = { editDay(w.date, data) },
        )
    }

    /** log a weight for [date], or change / delete the one already there */
    private fun editDay(date: String, data: CalData) {
        val unit = data.settings.weightUnit
        val existing = data.weights.find { it.date == date }
        val ask = {
            askNumber("Weight on ${dayName(date)} (${unit.label})", existing?.valueIn(unit)?.let { oneDecimal(it).toDouble() }) { v ->
                if (v > 0) repo.setWeight(date, v, unit)
            }
        }
        if (existing == null) {
            ask()
        } else {
            chooseOption("${dayName(date)} · ${oneDecimal(existing.valueIn(unit))} ${unit.label}", listOf("Change", "Delete")) { i ->
                if (i == 0) ask() else repo.deleteWeight(existing.id)
            }
        }
    }
}

fun oneDecimal(v: Double): String = String.format(Locale.US, "%.1f", v)

/**
 * Sunday-first month grid; today is underlined. Days with an entry get a dot underneath, or a
 * ring when the day is still ahead (planned). Days up to today can be tapped, and future days
 * too with [allowFuture]. */
@Composable
fun MonthCalendar(
    month: YearMonth,
    today: LocalDate,
    hasEntry: (LocalDate) -> Boolean,
    onDayClick: (LocalDate) -> Unit,
    allowFuture: Boolean = false,
) {
    val content = LightThemeTokens.colors.content
    Column(modifier = Modifier.fillMaxWidth().padding(end = 1f.gridUnitsAsDp())) {
        LightText(
            text = "${month.month.getDisplayName(TextStyle.FULL, Locale.US)} ${month.year}",
            variant = LightTextVariant.Copy,
            align = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 0.5f.gridUnitsAsDp()),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                LightText(
                    text = d,
                    variant = LightTextVariant.Fine,
                    lighten = true,
                    align = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value % 7 // Sunday = 0
        val cells = leading + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNumber = r * 7 + c - leading + 1
                    Box(
                        modifier = Modifier.weight(1f).height(2.2f.gridUnitsAsDp()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        if (dayNumber in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNumber)
                            val logged = hasEntry(date)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { m -> if (allowFuture || !date.isAfter(today)) m.lightClickable { onDayClick(date) } else m },
                            ) {
                                LightText(
                                    text = dayNumber.toString(),
                                    variant = LightTextVariant.Detail,
                                    align = TextAlign.Center,
                                    underline = date == today,
                                    lighten = date.isAfter(today),
                                )
                                if (logged) {
                                    val dot = Modifier
                                        .padding(top = 0.1f.gridUnitsAsDp())
                                        .size(0.3f.gridUnitsAsDp())
                                    Box(
                                        modifier = if (date.isAfter(today)) {
                                            dot.border(0.06f.gridUnitsAsDp(), content, CircleShape)
                                        } else {
                                            dot.background(content, CircleShape)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
