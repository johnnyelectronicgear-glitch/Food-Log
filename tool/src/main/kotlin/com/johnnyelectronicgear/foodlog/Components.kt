package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

/*
 * Shared building blocks for Food Log's look: black and white, one font in a few sizes,
 * numbers in a right-hand column, thin lines between sections.
 */

/** A thin full-width line between sections. */
@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 1f.gridUnitsAsDp(), top = 0.5f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp())
            .height(0.06f.gridUnitsAsDp())
            .background(LightThemeTokens.colors.content),
    )
}

/**
 * A row with text on the left and a number on the right, e.g. "Oatmeal  ·  300", with an
 * optional grey second line under the left text.
 */
@Composable
fun ValueRow(
    title: String,
    value: String,
    detail: String? = null,
    lightenValue: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(end = 1f.gridUnitsAsDp(), top = 0.4f.gridUnitsAsDp(), bottom = 0.4f.gridUnitsAsDp()),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 0.75f.gridUnitsAsDp())) {
            LightText(
                text = title,
                variant = LightTextVariant.Copy,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) {
                LightText(
                    text = detail,
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LightText(text = value, variant = LightTextVariant.Copy, align = TextAlign.End, lighten = lightenValue)
    }
}

/** A small grey heading with a number on the right, e.g. "BREAKFAST ... 420". */
@Composable
fun SectionHeader(text: String, value: String = "", onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(end = 1f.gridUnitsAsDp(), top = 0.2f.gridUnitsAsDp(), bottom = 0.2f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(
            text = text.uppercase(),
            variant = LightTextVariant.Fine,
            lighten = true,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotEmpty()) {
            LightText(text = value, variant = LightTextVariant.Fine, lighten = true, align = TextAlign.End)
        }
    }
}

/**
 * Label and "eaten / goal" on one line with a thin bar under it. The bar fills to the goal;
 * past the goal it stays full and the line reads "over".
 */
@Composable
fun GoalBar(label: String, eaten: String, goal: String, progress: Float, onClick: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(end = 1f.gridUnitsAsDp(), top = 0.35f.gridUnitsAsDp()),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LightText(text = label, variant = LightTextVariant.Detail, modifier = Modifier.weight(1f))
            LightText(text = "$eaten / $goal", variant = LightTextVariant.Detail, align = TextAlign.End)
        }
        ThinBar(progress, modifier = Modifier.padding(top = 0.2f.gridUnitsAsDp()))
    }
}

/** A hairline track with a thicker filled part, like LightOS's progress bar but slimmer. */
@Composable
fun ThinBar(progress: Float, modifier: Modifier = Modifier) {
    val content = LightThemeTokens.colors.content
    Box(modifier = modifier.fillMaxWidth().height(0.25f.gridUnitsAsDp()), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(0.06f.gridUnitsAsDp()).background(content))
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(0.25f.gridUnitsAsDp()).background(content))
    }
}

/** progress toward a goal, 0..1 (0 when there's no goal) */
fun progressOf(eaten: Double, goal: Double): Float = if (goal <= 0) 0f else (eaten / goal).toFloat().coerceIn(0f, 1f)
