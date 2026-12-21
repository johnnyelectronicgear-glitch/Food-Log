package com.johnnyelectronicgear.foodlog

/**
 * Builds the files offered for download in the Tool Manager. The three CSVs can be uploaded
 * again through the import folder (see [Imports]).
 */
object Exports {
    const val DIR = "exports"

    val LOG_COLUMNS = listOf(
        "date", "meal", "food", "brand", "serving", "quantity", "calories", "protein_g", "carbs_g", "fat_g",
        "fiber_g", "sugar_g", "sodium_mg",
    )
    val WEIGHT_COLUMNS = listOf("date", "weight", "unit")
    val FOOD_COLUMNS = listOf(
        "food", "brand", "code", "serving", "grams", "calories", "protein_g", "carbs_g", "fat_g",
        "fiber_g", "sugar_g", "sodium_mg", "favorite",
    )

    fun files(data: CalData): Map<String, String> = mapOf(
        "food-log.csv" to logCsv(data),
        "weight.csv" to weightCsv(data),
        "foods.csv" to foodsCsv(data),
        "food-log.md" to logMarkdown(data),
        "weight.md" to weightMarkdown(data),
    )

    private fun sortedEntries(data: CalData) =
        data.entries.sortedWith(compareByDescending<FoodEntry> { it.date }.thenBy { it.meal.ordinal }.thenBy { it.id })

    /** one row per food eaten; calories and macros are the row's totals */
    fun logCsv(data: CalData): String = buildString {
        appendCsvRow(LOG_COLUMNS)
        sortedEntries(data).forEach { e ->
            val t = e.total
            appendCsvRow(
                listOf(
                    e.date, e.meal.label, e.name, e.brand, e.serving.label, e.quantity.trimmed(),
                    num(t.kcal), num(t.protein), num(t.carbs), num(t.fat),
                    num(t.fiber), num(t.sugar), num(t.sodium),
                ),
            )
        }
    }

    fun weightCsv(data: CalData): String = buildString {
        appendCsvRow(WEIGHT_COLUMNS)
        data.weightsByDate.forEach { w -> appendCsvRow(listOf(w.date, w.value.trimmed(), w.unit.label)) }
    }

    /**
     * One row per serving of each saved food; calories and macros are for one serving, and
     * `grams` is its weight (ml for drinks) when known. A "100 g" / "100 ml" row holds what
     * 100 g contains, which lets the food convert between units.
     */
    fun foodsCsv(data: CalData): String = buildString {
        appendCsvRow(FOOD_COLUMNS)
        data.foods.sortedBy { it.name.lowercase() }.forEach { f ->
            val rows = f.servings + listOfNotNull(
                f.per100?.let { Serving("100 ${f.baseUnit}", it, grams = 100.0) },
            )
            rows.forEach { s ->
                val n = s.nutrients
                appendCsvRow(
                    listOf(
                        f.name, f.brand, f.code, s.label, s.grams?.let { num(it) }.orEmpty(),
                        num(n.kcal), num(n.protein), num(n.carbs), num(n.fat),
                        num(n.fiber), num(n.sugar), num(n.sodium),
                        if (f.favorite) "yes" else "no",
                    ),
                )
            }
        }
    }

    fun logMarkdown(data: CalData): String = buildString {
        appendLine("# Food log")
        appendLine()
        if (data.entries.isEmpty()) appendLine("_Nothing logged yet._")
        sortedEntries(data).groupBy { it.date }.forEach { (date, entries) ->
            val total = entries.fold(Nutrients()) { s, e -> s + e.total }
            appendLine("## $date · ${kcal(total.kcal)} kcal")
            appendLine()
            appendLine("${total.macrosLine()} (goal ${kcal(data.goals.kcal)} kcal)")
            appendLine()
            entries.groupBy { it.meal }.forEach { (meal, items) ->
                val mealKcal = items.sumOf { it.total.kcal }
                appendLine("**${meal.label}** · ${kcal(mealKcal)} kcal")
                appendLine()
                items.forEach { e ->
                    val name = if (e.brand.isBlank()) e.name else "${e.name} (${e.brand})"
                    appendLine("- $name, ${e.amountLabel()}: ${kcal(e.total.kcal)} kcal, ${e.total.macrosLine()}")
                }
                appendLine()
            }
        }
    }

    fun weightMarkdown(data: CalData): String = buildString {
        appendLine("# Weight")
        appendLine()
        if (data.weights.isEmpty()) {
            appendLine("_No weights logged yet._")
            return@buildString
        }
        appendLine("| Date | Weight |")
        appendLine("|---|---|")
        data.weightsByDate.forEach { w -> appendLine("| ${w.date} | ${w.value.trimmed()} ${w.unit.label} |") }
    }

    /** one decimal at most */
    private fun num(v: Double): String = (Math.round(v * 10) / 10.0).trimmed()

    private fun StringBuilder.appendCsvRow(cells: List<String>) {
        append(cells.joinToString(",") { csvEscape(it) })
        append("\r\n")
    }

    private fun csvEscape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}
