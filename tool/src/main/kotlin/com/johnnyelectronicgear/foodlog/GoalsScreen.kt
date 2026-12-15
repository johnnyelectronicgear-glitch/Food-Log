package com.johnnyelectronicgear.foodlog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.SealedLightActivity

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
                "Everything you log stays on this phone. The only thing that goes online is the words you " +
                    "type when you tap \"Search Open Food Facts\", sent to openfoodfacts.org. No account, no tracking.",
            )
        }
    }
}
