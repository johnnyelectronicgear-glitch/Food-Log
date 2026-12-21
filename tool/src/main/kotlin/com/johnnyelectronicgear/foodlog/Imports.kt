package com.johnnyelectronicgear.foodlog

/**
 * Reads CSV files uploaded through the Tool Manager's import folder. The kind of file is worked
 * out from its columns (names matched case-insensitively, any order):
 *
 * - `date` + `weight` (weight.csv): adds weights; a day that already has one is skipped.
 * - `date` + `food` (food-log.csv): adds to the food log; identical rows already in the log are
 *   skipped. Foods that aren't saved yet are saved so they show up in Add food.
 * - `food` without `date` (foods.csv): adds saved foods; a food with the same name and brand
 *   gets any servings it didn't have. A "100 g" (or "100 ml") row sets what 100 g contains, so
 *   the food converts between units.
 */
object Imports {
    const val DIR = "import"

    class Result(val data: CalData, val summary: String)

    fun importCsv(data: CalData, text: String): Result {
        val rows = parseCsv(text.removePrefix("﻿")).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) return Result(data, "file was empty")
        val header = rows.first().map { it.trim().lowercase().replace(' ', '_') }
        val records = rows.drop(1).map { cells ->
            header.indices.associate { i -> header[i] to (cells.getOrNull(i)?.trim() ?: "") }
        }
        return when {
            "date" in header && "weight" in header -> importWeights(data, records)
            "date" in header && "food" in header -> importLog(data, records)
            "food" in header -> importFoods(data, records)
            else -> Result(data, "skipped, needs a date + weight, date + food, or food column")
        }
    }

    private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    // ── weight ───────────────────────────────────────────────────────

    private fun importWeights(start: CalData, records: List<Map<String, String>>): Result {
        var nextId = start.nextId
        val weights = start.weights.toMutableList()
        var added = 0
        var skipped = 0
        records.forEach { r ->
            val date = r.v("date")
            val value = r.v("weight").toNumberOrNull()
            if (!DATE.matches(date) || value == null || value <= 0) return@forEach
            if (weights.any { it.date == date }) {
                skipped++
                return@forEach
            }
            val unit = when (r.v("unit").lowercase()) {
                "kg", "kgs", "kilograms" -> WeightUnit.KG
                "lb", "lbs", "pounds" -> WeightUnit.LB
                else -> start.settings.weightUnit
            }
            weights += WeightEntry(nextId++, date, value, unit)
            added++
        }
        val parts = mutableListOf("added ${plural(added, "weight")}")
        if (skipped > 0) parts += "skipped $skipped already logged"
        return Result(start.copy(weights = weights, nextId = nextId), parts.joinToString(", "))
    }

    // ── food log ─────────────────────────────────────────────────────

    private fun importLog(start: CalData, records: List<Map<String, String>>): Result {
        var nextId = start.nextId
        val entries = start.entries.toMutableList()
        val foods = start.foods.toMutableList()
        var added = 0
        var skipped = 0
        records.forEach { r ->
            val date = r.v("date")
            val name = r.v("food")
            if (!DATE.matches(date) || name.isBlank()) return@forEach
            val quantity = r.v("quantity").toNumberOrNull()?.takeIf { it > 0 } ?: 1.0
            val total = nutrientsOf(r)
            val label = r.v("serving").ifBlank { "1 serving" }
            val serving = Serving(label, total / quantity, isUnit = Units.isUnitLabel(label))
            val meal = Meal.parse(r.v("meal"))
            val brand = r.v("brand")
            val duplicate = entries.any {
                it.date == date && it.meal == meal && it.name.equals(name, ignoreCase = true) &&
                    it.serving.label == serving.label && it.quantity == quantity
            }
            if (duplicate) {
                skipped++
                return@forEach
            }
            var food = foods.find { it.name.equals(name, ignoreCase = true) && it.brand.equals(brand, ignoreCase = true) }
            if (food == null) {
                food = Food(nextId++, name, brand, servings = listOf(serving))
                foods += food
            }
            entries += FoodEntry(nextId++, date, meal, food.id, name, brand, serving, quantity)
            added++
        }
        val parts = mutableListOf("added ${plural(added, "food")} to the log")
        if (skipped > 0) parts += "skipped $skipped already logged"
        return Result(start.copy(entries = entries, foods = foods, nextId = nextId), parts.joinToString(", "))
    }

    // ── saved foods ──────────────────────────────────────────────────

    private fun importFoods(start: CalData, records: List<Map<String, String>>): Result {
        var nextId = start.nextId
        val foods = start.foods.toMutableList()
        var added = 0
        var updated = 0
        records.filter { it.v("food").isNotBlank() }
            .groupBy { it.v("food").lowercase() to it.v("brand").lowercase() }
            .forEach { (_, rows) ->
                val first = rows.first()
                // a "100 g" / "100 ml" row says what 100 g contains; the rest are servings
                val hundred = rows.firstOrNull { it.v("serving").lowercase() in setOf("100 g", "100g", "100 ml", "100ml") }
                val baseUnit = hundred?.let { if (it.v("serving").lowercase().contains("ml")) "ml" else "g" }.orEmpty()
                val per100 = hundred?.let { nutrientsOf(it) }
                val servings = rows.filterNot { it === hundred }
                    .map {
                        Serving(
                            it.v("serving").ifBlank { "1 serving" }, nutrientsOf(it),
                            grams = it.v("grams").toNumberOrNull()?.takeIf { g -> g > 0 },
                        )
                    }
                    .distinctBy { it.label }
                    .let { if (it.isEmpty() && per100 == null) listOf(Serving("1 serving", Nutrients())) else it }
                val favorite = rows.any { it.v("favorite").lowercase() in setOf("yes", "y", "true", "1", "★") }
                val index = foods.indexOfFirst {
                    it.name.equals(first.v("food"), ignoreCase = true) && it.brand.equals(first.v("brand"), ignoreCase = true)
                }
                if (index >= 0) {
                    val f = foods[index]
                    val newServings = servings.filter { s -> f.servings.none { it.label == s.label } }
                    foods[index] = f.copy(
                        servings = f.servings + newServings,
                        favorite = f.favorite || favorite,
                        per100 = f.per100 ?: per100,
                        baseUnit = f.baseUnit.ifEmpty { baseUnit },
                    )
                    updated++
                } else {
                    foods += Food(
                        nextId++, first.v("food"), first.v("brand"), first.v("code"), servings, favorite,
                        baseUnit = baseUnit, per100 = per100,
                    )
                    added++
                }
            }
        val parts = mutableListOf("added ${plural(added, "food")}")
        if (updated > 0) parts += "updated $updated"
        return Result(start.copy(foods = foods, nextId = nextId), parts.joinToString(", "))
    }

    // ── shared ───────────────────────────────────────────────────────

    private fun Map<String, String>.v(key: String) = this[key].orEmpty()

    private fun Map<String, String>.n(vararg keys: String): Double =
        keys.firstNotNullOfOrNull { this[it]?.toNumberOrNull() } ?: 0.0

    private fun nutrientsOf(r: Map<String, String>) = Nutrients(
        kcal = r.n("calories", "kcal"),
        protein = r.n("protein_g", "protein"),
        carbs = r.n("carbs_g", "carbs", "carbohydrates"),
        fat = r.n("fat_g", "fat"),
        fiber = r.n("fiber_g", "fiber", "fibre_g"),
        sugar = r.n("sugar_g", "sugars_g", "sugar"),
        sodium = r.n("sodium_mg", "sodium"),
    )

    /** RFC 4180 CSV: quoted fields, doubled quotes, newlines inside quotes */
    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> { row += field.toString(); field.clear() }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row += field.toString(); field.clear()
                    rows += row; row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row += field.toString()
            rows += row
        }
        return rows
    }
}
