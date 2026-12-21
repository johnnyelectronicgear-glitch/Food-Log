package com.johnnyelectronicgear.foodlog

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** Daily calorie and macro goals, set by hand, plus the tool's two settings. */
class GoalsScreen(sealedActivity: SealedLightActivity) : CalScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val goals = data.goals
        val settings = data.settings

        CalPage(title = "Goals & settings", onBack = { goBack() }) {
            SectionHeader("Daily goals")
            FieldRow("Calories", goals.kcal.trimmed(), "kcal") {
                askNumber("Calories per day", goals.kcal) { v -> repo.updateGoals { it.copy(kcal = v) } }
            }
            FieldRow("Protein", goals.protein.trimmed(), "grams") {
                askNumber("Protein per day (g)", goals.protein) { v -> repo.updateGoals { it.copy(protein = v) } }
            }
            FieldRow("Carbs", goals.carbs.trimmed(), "grams") {
                askNumber("Carbs per day (g)", goals.carbs) { v -> repo.updateGoals { it.copy(carbs = v) } }
            }
            FieldRow("Fat", goals.fat.trimmed(), "grams") {
                askNumber("Fat per day (g)", goals.fat) { v -> repo.updateGoals { it.copy(fat = v) } }
            }
            val macroKcal = goals.protein * 4 + goals.carbs * 4 + goals.fat * 9
            EmptyNote("Your macros add up to ${kcal(macroKcal)} kcal.")
            FieldRow("Fiber", goals.fiber.trimmed(), "grams") {
                askNumber("Fiber goal per day (g)", goals.fiber) { v -> repo.updateGoals { it.copy(fiber = v) } }
            }
            FieldRow("Sugar limit", goals.sugar.trimmed(), "grams") {
                askNumber("Most sugar per day (g)", goals.sugar) { v -> repo.updateGoals { it.copy(sugar = v) } }
            }
            FieldRow("Sodium limit", goals.sodium.trimmed(), "mg") {
                askNumber("Most sodium per day (mg)", goals.sodium) { v -> repo.updateGoals { it.copy(sodium = v) } }
            }

            Divider()
            SectionHeader("Settings")
            ListRow(
                title = "Weight unit: ${settings.weightUnit.label}",
                detail = "Tap to switch to ${if (settings.weightUnit == WeightUnit.LB) "kg" else "lb"}",
                onClick = {
                    repo.updateSettings {
                        it.copy(weightUnit = if (it.weightUnit == WeightUnit.LB) WeightUnit.KG else WeightUnit.LB)
                    }
                },
            )
            ListRow(
                title = "Food search: ${if (settings.usFirst) "US products first" else "worldwide"}",
                detail = "Tap to switch to ${if (settings.usFirst) "worldwide" else "US products first"}",
                onClick = { repo.updateSettings { it.copy(usFirst = !it.usFirst) } },
            )

            Divider()
            SectionHeader("Privacy")
            EmptyNote(
                "Everything you log stays on this phone. The only things that go online, to openfoodfacts.org, " +
                    "are the words you type when you tap \"Search Open Food Facts\" and the number of a barcode " +
                    "you scan that isn't saved yet. No account, no tracking.",
            )

            Divider()
            LightText(
                text = "Food Log · Version $CAL_VERSION",
                variant = LightTextVariant.Fine,
                lighten = true,
                modifier = Modifier.padding(top = 0.5f.gridUnitsAsDp(), bottom = 1f.gridUnitsAsDp()),
            )
        }
    }
}
