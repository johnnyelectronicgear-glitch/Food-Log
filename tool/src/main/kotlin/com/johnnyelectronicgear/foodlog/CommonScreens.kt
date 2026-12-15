package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** "Are you sure?" page. Returns true when confirmed. */
class ConfirmScreen(
    sealedActivity: SealedLightActivity,
    private val message: String,
    private val confirmLabel: String,
) : CalScreen<Boolean>(sealedActivity) {

    @Composable
    override fun Content() {
        CalPage(
            title = "Confirm",
            onBack = { goBack(false) },
            bottomItems = listOf(LightBarButton.Text(text = confirmLabel, onClick = { goBack(true) })),
        ) {
            LightText(
                text = message,
                variant = LightTextVariant.Copy,
                align = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4f.gridUnitsAsDp(), end = 1f.gridUnitsAsDp()),
            )
        }
    }
}

/** A short menu. Returns the index of the option picked. */
class OptionsScreen(
    sealedActivity: SealedLightActivity,
    private val title: String,
    private val options: List<String>,
) : CalScreen<Int>(sealedActivity) {

    @Composable
    override fun Content() {
        CalPage(title = title, onBack = { goBack(null) }) {
            options.forEachIndexed { i, label ->
                ListRow(title = label, onClick = { goBack(i) })
            }
        }
    }
}
