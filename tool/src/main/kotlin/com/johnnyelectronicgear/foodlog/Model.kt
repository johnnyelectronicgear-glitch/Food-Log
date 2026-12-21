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

/**
 * Calories (kcal); grams of protein, carbs, fat, fiber and sugar; milligrams of sodium. Fiber,
 * sugar and sodium were added in 0.5.0, so food saved earlier has them as 0.
 */
@Serializable
data class Nutrients(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    /** milligrams */
    val sodium: Double = 0.0,
) {
    operator fun plus(o: Nutrients) = Nutrients(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat,
        fiber + o.fiber, sugar + o.sugar, sodium + o.sodium,
    )
    operator fun times(q: Double) = Nutrients(
        kcal * q, protein * q, carbs * q, fat * q, fiber * q, sugar * q, sodium * q,
    )
    operator fun div(q: Double) = if (q == 0.0) this else times(1.0 / q)

    fun macrosLine(): String = "P ${grams(protein)} · C ${grams(carbs)} · F ${grams(fat)}"
}

/**
 * One way to measure a food, e.g. "1 cup (240 g)", with what one of it contains. [grams] is its
 * size in the food's base unit (grams, or ml for drinks) when known. [isUnit] marks plain
 * measuring units ("g", "oz", "cup"...), which read as "150 g" instead of "2 × 1 cup".
 */
@Serializable
data class Serving(
    val label: String,
    val nutrients: Nutrients,
    val grams: Double? = null,
    val isUnit: Boolean = false,
)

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
    /** "g" or "ml" when [per100] is known, so the food converts between units; "" otherwise */
    val baseUnit: String = "",
    /** what 100 g (or 100 ml) contains, when known */
    val per100: Nutrients? = null,
    /** label of the serving or unit used last time, offered first next time */
    val lastServing: String = "",
) {
    val displayName: String get() = if (brand.isBlank()) name else "$name · $brand"

    /** every way to measure this food: its named servings, then g/oz/lb/kg (or ml/fl oz/cup...) */
    fun portions(): List<Serving> {
        val base = per100 ?: return servings
        val units = Units.forBase(baseUnit).map { (unit, size) ->
            Serving(unit, base * (size / 100.0), grams = size, isUnit = true)
        }
        return servings + units
    }

    /** the portion to start with: the one used last time, else the first named serving */
    fun defaultPortion(): Serving? = portions().let { all -> all.find { it.label == lastServing } ?: all.firstOrNull() }
}

/** Measuring units and their size in grams (weight) or ml (volume). */
object Units {
    val WEIGHT = listOf("g" to 1.0, "oz" to 28.349523125, "lb" to 453.59237, "kg" to 1000.0)
    val VOLUME = listOf(
        "ml" to 1.0, "fl oz" to 29.5735295625, "cup" to 236.5882365,
        "tbsp" to 14.78676478125, "tsp" to 4.92892159375, "L" to 1000.0,
    )

    fun forBase(baseUnit: String) = if (baseUnit == "ml") VOLUME else WEIGHT

    fun isUnitLabel(label: String) = (WEIGHT + VOLUME).any { it.first == label }

    /** how much the – / + buttons change the amount */
    fun step(s: Serving): Double = when {
        s.isUnit && (s.label == "g" || s.label == "ml") -> 10.0
        s.isUnit && (s.label == "kg" || s.label == "L") -> 0.1
        s.isUnit && s.label == "tsp" -> 1.0
        else -> 0.5
    }

    /** the amount to start at when picking a portion */
    fun defaultAmount(s: Serving): Double = if (s.isUnit && (s.label == "g" || s.label == "ml")) 100.0 else 1.0

    /**
     * Keeps the same amount of food when switching portion, e.g. 2 oz -> 56.7 g. Falls back to
     * the new portion's default when either size is unknown.
     */
    fun convert(quantity: Double, from: Serving, to: Serving): Double {
        val a = from.grams
        val b = to.grams
        if (a == null || b == null || b <= 0) return defaultAmount(to)
        val raw = quantity * a / b
        val decimals = if (raw >= 100) 0 else if (raw >= 10) 1 else 2
        val f = Math.pow(10.0, decimals.toDouble())
        return (Math.round(raw * f) / f).takeIf { it > 0 } ?: defaultAmount(to)
    }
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

    fun amountLabel(): String = amountLabel(quantity, serving)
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
    /** a target to reach */
    val fiber: Double = 30.0,
    /** a limit to stay under (grams) */
    val sugar: Double = 50.0,
    /** a limit to stay under (milligrams) */
    val sodium: Double = 2300.0,
)

/** Everything the tool tracks, with how to read it from [Nutrients] and [Goals]. */
enum class Nutrient(val label: String, val unit: String, val isLimit: Boolean) {
    CALORIES("Calories", "kcal", false),
    PROTEIN("Protein", "g", false),
    CARBS("Carbs", "g", false),
    FAT("Fat", "g", false),
    FIBER("Fiber", "g", false),
    SUGAR("Sugar", "g", true),
    SODIUM("Sodium", "mg", true);

    fun of(n: Nutrients): Double = when (this) {
        CALORIES -> n.kcal
        PROTEIN -> n.protein
        CARBS -> n.carbs
        FAT -> n.fat
        FIBER -> n.fiber
        SUGAR -> n.sugar
        SODIUM -> n.sodium
    }

    fun goal(g: Goals): Double = when (this) {
        CALORIES -> g.kcal
        PROTEIN -> g.protein
        CARBS -> g.carbs
        FAT -> g.fat
        FIBER -> g.fiber
        SUGAR -> g.sugar
        SODIUM -> g.sodium
    }

    /** "1,240", "82" */
    fun number(v: Double): String = kcal(v)

    /** "82 g", "1,850 mg", "1,240 kcal" */
    fun amount(v: Double): String = "${number(v)} $unit"

    /** added in 0.5.0: older food counts as 0 */
    val isNew: Boolean get() = this == FIBER || this == SUGAR || this == SODIUM
}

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

/** (2, "1 cup") -> "2 × 1 cup"; (150, unit "g") -> "150 g"; (1, "1 serving") -> "1 serving" */
fun amountLabel(quantity: Double, serving: Serving): String = when {
    serving.isUnit -> "${quantity.trimmed()} ${serving.label}"
    // v0.1 stored grams as a "1 g" serving
    serving.label == "1 g" -> "${quantity.trimmed()} g"
    serving.label == "1 ml" -> "${quantity.trimmed()} ml"
    quantity == 1.0 -> serving.label
    else -> "${quantity.trimmed()} × ${serving.label}"
}

/**
 * Brings a food saved by v0.1 up to date: v0.1 kept Open Food Facts foods as "100 g" and "1 g"
 * servings; now what 100 g contains is stored once and every unit is worked out from it.
 */
fun Food.migrated(): Food {
    if (per100 != null) return this
    val hundred = servings.find { it.label == "100 g" || it.label == "100 ml" } ?: return this
    val unit = if (hundred.label == "100 ml") "ml" else "g"
    val base = hundred.nutrients
    val named = servings
        .filterNot { it.label in setOf("100 g", "100 ml", "1 g", "1 ml") }
        .map { s ->
            if (s.grams != null || base.kcal <= 0) s
            else s.copy(grams = (s.nutrients.kcal / base.kcal * 100.0).let { Math.round(it * 10) / 10.0 })
        }
    return copy(servings = named, baseUnit = unit, per100 = base)
}
