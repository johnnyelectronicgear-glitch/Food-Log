package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightFullscreenModal
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Base for every Food Log screen: gives access to the shared data store. */
abstract class CalScreen<T>(sealedActivity: SealedLightActivity) : SimpleLightScreen<T>(sealedActivity) {
    protected val repo: CalRepository by lazy { CalRepository.get(lightContext) }

    /** asks for a line of text with the Light keyboard; [onDone] only runs if they submit */
    protected fun askText(
        title: String,
        current: String,
        autoCapitalize: Boolean = true,
        onDone: (String) -> Unit,
    ) {
        editText(
            title = title,
            text = current,
            singleLine = true,
            autoCapitalize = autoCapitalize,
            submitLabel = "SAVE",
        ) { result ->
            if (result is com.thelightphone.sdk.textentry.LightTextEditResult.Submitted) {
                onDone(result.text.trim())
            }
        }
    }

    /** asks for a number; shows nothing and keeps the old value if it isn't one */
    protected fun askNumber(title: String, current: Double?, onDone: (Double) -> Unit) {
        askText(title, current?.trimmed().orEmpty(), autoCapitalize = false) { text ->
            text.toNumberOrNull()?.takeIf { it >= 0 }?.let(onDone)
        }
    }

    protected fun confirm(message: String, confirmLabel: String, onConfirm: () -> Unit) {
        navigateTo(
            screenFactory = { ConfirmScreen(it, message, confirmLabel) },
            resultCallback = { ok -> if (ok) onConfirm() },
        )
    }

    protected fun chooseOption(title: String, options: List<String>, onChoice: (Int) -> Unit) {
        navigateTo(
            screenFactory = { OptionsScreen(it, title, options) },
            resultCallback = { index -> onChoice(index) },
        )
    }
}

/** Standard page: top bar, scrolling body, optional bottom bar, optional message overlay. */
@Composable
fun CalPage(
    title: String,
    onBack: (() -> Unit)?,
    rightButton: LightBarButton? = null,
    bottomItems: List<LightBarButton?> = emptyList(),
    message: String? = null,
    onDismissMessage: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val themeColors by LightThemeController.colors.collectAsState()
    LightTheme(colors = themeColors) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = onBack?.let { LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = it) },
                    center = LightTopBarCenter.Text(title),
                    rightButton = rightButton,
                    modifier = Modifier.padding(bottom = 0.5f.gridUnitsAsDp()),
                )
                LightScrollView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 1f.gridUnitsAsDp()),
                ) {
                    content()
                }
                if (bottomItems.isNotEmpty()) LightBottomBar(bottomItems)
            }
            if (message != null) {
                LightFullscreenModal(message = message, onClose = onDismissMessage)
            }
        }
    }
}

/** A tappable list row with an optional second line. */
@Composable
fun ListRow(
    title: String,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(vertical = 0.6f.gridUnitsAsDp()),
    ) {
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
}

@Composable
fun SectionLabel(text: String) {
    LightText(
        text = text.uppercase(),
        variant = LightTextVariant.Fine,
        lighten = true,
        modifier = Modifier.padding(top = 1f.gridUnitsAsDp(), bottom = 0.25f.gridUnitsAsDp()),
    )
}

@Composable
fun EmptyNote(text: String) {
    LightText(
        text = text,
        variant = LightTextVariant.Detail,
        lighten = true,
        modifier = Modifier.padding(vertical = 0.6f.gridUnitsAsDp(), horizontal = 0f.gridUnitsAsDp()),
    )
}

fun todayIso(): String = LocalDate.now().toString()

/** "2026-12-15" -> "Tue, Dec 15" (adds the year when it isn't this year); unparseable text as-is */
fun prettyDate(iso: String): String = try {
    val date = LocalDate.parse(iso)
    val pattern = if (date.year == LocalDate.now().year) "EEE, MMM d" else "EEE, MMM d yyyy"
    date.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
} catch (e: Exception) {
    iso
}

/** "Today", "Yesterday" or the pretty date */
fun dayName(iso: String): String {
    val today = LocalDate.now()
    return when (iso) {
        today.toString() -> "Today"
        today.minusDays(1).toString() -> "Yesterday"
        today.plusDays(1).toString() -> "Tomorrow"
        else -> prettyDate(iso)
    }
}

fun isValidDate(text: String): Boolean = try {
    LocalDate.parse(text.trim()); true
} catch (e: Exception) {
    false
}
