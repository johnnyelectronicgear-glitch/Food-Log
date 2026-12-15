package com.johnnyelectronicgear.foodlog

import java.text.NumberFormat
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** Everything the tool stores on the phone, saved as one JSON file. */
@Serializable
data class CalData(
    /** foods you've used or saved: your own "database", works offline */
    val foods: List<Food> = emptyList(),
    /** everything you've eaten, any order (screens sort as needed) */
    val entries: List<FoodEntry> = emptyList(),
    val weights: List<WeightEntry> = emptyList(),
    val goals: Goals = Goals(),
    val settings: Settings = Settings(),
    val nextId: Long = 1,
) {
    fun entriesOn(date: String): List<FoodEntry> = entries.filter { it.date == date }

    fun totalOn(date: String): Nutrients =
        entriesOn(date).fold(Nutrients()) { sum, e -> sum + e.total }

    fun food(id: Long?): Food? = id?.let { fid -> foods.find { it.id == fid } }

    /** newest first */
    val weightsByDate: List<WeightEntry> get() = weights.sortedByDescending { it.date }
}

/** Calories (kcal) and grams of protein, carbs and fat. */
@Serializable
data class Nutrients(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
) {
    operator fun plus(o: Nutrients) = Nutrients(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)
    operator fun times(q: Double) = Nutrients(kcal * q, protein * q, carbs * q, fat * q)
    operator fun div(q: Double) = if (q == 0.0) this else times(1.0 / q)

    fun macrosLine(): String = "P ${grams(protein)} · C ${grams(carbs)} · F ${grams(fat)}"
}

/** One way to measure a food, e.g. "1 cup (240 g)", with what that amount contains. */
@Serializable
data class Serving(val label: String, val nutrients: Nutrients)

@Serializable
data class Food(
    val id: Long,
    val name: String,
    val brand: String = "",
    /** Open Food Facts barcode, empty for foods you typed in */
    val code: String = "",
    val servings: List<Serving>,
    val favorite: Boolean = false,
    /** epoch millis of the last time it was logged; 0 = never */
    val lastUsed: Long = 0,
) {
    val displayName: String get() = if (brand.isBlank()) name else "$name · $brand"
}

@Serializable
enum class Meal(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACKS("Snacks");

    companion object {
        /** the meal you're most likely logging right now */
        fun forTime(time: LocalTime = LocalTime.now()): Meal = when {
            time.hour < 11 -> BREAKFAST
            time.hour < 16 -> LUNCH
            time.hour < 21 -> DINNER
            else -> SNACKS
        }

        fun parse(text: String): Meal = entries.firstOrNull {
            it.name.equals(text.trim(), ignoreCase = true) ||
                it.label.equals(text.trim(), ignoreCase = true) ||
                (text.trim().equals("snack", ignoreCase = true) && it == SNACKS)
        } ?: SNACKS
    }
}

/** One thing eaten. Keeps its own copy of the serving so later edits to the food don't change history. */
@Serializable
data class FoodEntry(
    val id: Long,
    /** yyyy-MM-dd */
    val date: String,
    val meal: Meal,
    val foodId: Long?,
    val name: String,
    val brand: String = "",
    val serving: Serving,
    val quantity: Double,
) {
    val total: Nutrients get() = serving.nutrients * quantity

    fun amountLabel(): String = amountLabel(quantity, serving.label)
}

@Serializable
enum class WeightUnit(val label: String) { LB("lb"), KG("kg") }

@Serializable
data class WeightEntry(
    val id: Long,
    /** yyyy-MM-dd */
    val date: String,
    val value: Double,
    val unit: WeightUnit,
) {
    fun valueIn(target: WeightUnit): Double = convertWeight(value, unit, target)
}

@Serializable
data class Goals(
    val kcal: Double = 2000.0,
    val protein: Double = 150.0,
    val carbs: Double = 200.0,
    val fat: Double = 65.0,
)

@Serializable
data class Settings(
    val weightUnit: WeightUnit = WeightUnit.LB,
    /** search US products on Open Food Facts first, falling back to worldwide */
    val usFirst: Boolean = true,
)

// ── formatting helpers ───────────────────────────────────────────

private const val LB_PER_KG = 2.2046226218

fun convertWeight(value: Double, from: WeightUnit, to: WeightUnit): Double = when {
    from == to -> value
    from == WeightUnit.KG -> value * LB_PER_KG
    else -> value / LB_PER_KG
}

/** 1240.4 -> "1,240" */
fun kcal(value: Double): String = NumberFormat.getIntegerInstance(Locale.US).format(value.roundToInt())

/** 12.34 -> "12g" */
fun grams(value: Double): String = "${value.roundToInt()}g"

/** 2.0 -> "2", 1.5 -> "1.5", 0.333 -> "0.33" */
fun Double.trimmed(): String {
    if (abs(this - this.roundToInt()) < 0.001) return this.roundToInt().toString()
    return String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')
}

/** "1,5" or " 2 " -> number; null when it isn't one */
fun String.toNumberOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()

fun plural(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"

/** (2, "1 cup") -> "2 × 1 cup"; (150, "1 g") -> "150 g"; (1, "1 serving") -> "1 serving" */
fun amountLabel(quantity: Double, servingLabel: String): String = when {
    servingLabel == GRAM_SERVING -> "${quantity.trimmed()} g"
    servingLabel == ML_SERVING -> "${quantity.trimmed()} ml"
    quantity == 1.0 -> servingLabel
    else -> "${quantity.trimmed()} × $servingLabel"
}

/** serving labels that mean "the quantity is a weight in grams / a volume in ml" */
const val GRAM_SERVING = "1 g"
const val ML_SERVING = "1 ml"
