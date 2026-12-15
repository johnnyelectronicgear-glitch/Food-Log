package com.johnnyelectronicgear.foodlog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FoodLogTest {

    private val oats = Food(1, "Oatmeal", "Quaker", servings = listOf(Serving("1 cup", Nutrients(300.0, 10.0, 54.0, 5.0))))
    private val banana = Food(2, "Banana, \"ripe\"", servings = listOf(Serving("1 medium", Nutrients(105.0, 1.3, 27.0, 0.4))), favorite = true)

    private val sample = CalData(
        foods = listOf(oats, banana),
        entries = listOf(
            FoodEntry(3, "2026-12-14", Meal.BREAKFAST, 1, "Oatmeal", "Quaker", oats.servings[0], 1.5),
            FoodEntry(4, "2026-12-15", Meal.SNACKS, 2, banana.name, "", banana.servings[0], 2.0),
        ),
        weights = listOf(
            WeightEntry(5, "2026-12-14", 182.4, WeightUnit.LB),
            WeightEntry(6, "2026-12-15", 82.5, WeightUnit.KG),
        ),
        nextId = 7,
    )

    @Test
    fun totalsAddUpPerDay() {
        assertEquals(450.0, sample.totalOn("2026-12-14").kcal, 0.001)
        assertEquals(210.0, sample.totalOn("2026-12-15").kcal, 0.001)
    }

    @Test
    fun foodLogRoundTripsThroughCsv() {
        val csv = Exports.logCsv(sample)
        val imported = Imports.importCsv(CalData(), csv).data
        assertEquals(2, imported.entries.size)
        val oatEntry = imported.entries.first { it.name == "Oatmeal" }
        assertEquals(Meal.BREAKFAST, oatEntry.meal)
        assertEquals(1.5, oatEntry.quantity)
        assertEquals("1 cup", oatEntry.serving.label)
        assertEquals(450.0, oatEntry.total.kcal, 0.1)
        assertEquals("Banana, \"ripe\"", imported.entries.first { it.meal == Meal.SNACKS }.name)
        // imported foods are saved so they show up in Add food
        assertEquals(2, imported.foods.size)
        // importing the same file again adds nothing
        val again = Imports.importCsv(imported, csv)
        assertEquals(2, again.data.entries.size)
        assertTrue(again.summary.contains("skipped 2"))
    }

    @Test
    fun weightsRoundTripAndSkipExistingDays() {
        val csv = Exports.weightCsv(sample)
        val imported = Imports.importCsv(CalData(), csv).data
        assertEquals(2, imported.weights.size)
        assertEquals(WeightUnit.KG, imported.weights.first { it.date == "2026-12-15" }.unit)
        assertEquals(2, Imports.importCsv(imported, csv).data.weights.size)
    }

    @Test
    fun foodsRoundTripWithFavorites() {
        val imported = Imports.importCsv(CalData(), Exports.foodsCsv(sample)).data
        assertEquals(2, imported.foods.size)
        assertTrue(imported.foods.first { it.name.startsWith("Banana") }.favorite)
        assertEquals("Quaker", imported.foods.first { it.name == "Oatmeal" }.brand)
    }

    @Test
    fun unknownCsvIsSkipped() {
        val result = Imports.importCsv(sample, "a,b\n1,2\n")
        assertTrue(result.summary.startsWith("skipped"))
        assertEquals(sample, result.data)
    }

    @Test
    fun parsesOpenFoodFactsSearchResults() {
        val body = """
            {"hits":[
              {"code":"0894700010045","product_name":"Plain Greek Yogurt","product_name_en":"Plain Nonfat Greek Yogurt",
               "brands":["chobani"],"serving_size":"170 g","serving_quantity":170,
               "nutriments":{"energy-kcal_100g":53,"proteins_100g":10,"carbohydrates_100g":3.5,"fat_100g":0}},
              {"code":"1","product_name":"No calories listed","nutriments":{"proteins_100g":1}},
              {"code":"2","product_name":"Juice","brands":"Tropicana, PepsiCo","serving_quantity":"240",
               "serving_quantity_unit":"ml","serving_size":"1 cup",
               "nutriments":{"energy-kj_100g":188.28,"carbohydrates_100g":10.4}}
            ],"count":3,"page_count":1}
        """.trimIndent()
        val products = OpenFoodFacts.parseSearch(body)
        assertEquals(2, products.size)

        val yogurt = products[0]
        assertEquals("Plain Nonfat Greek Yogurt", yogurt.name)
        assertEquals("Chobani", yogurt.brand)
        assertEquals("1 serving (170 g)", yogurt.firstServing.label)
        assertEquals(90.1, yogurt.firstServing.nutrients.kcal, 0.01)
        assertEquals(listOf("1 serving (170 g)", "100 g", GRAM_SERVING), yogurt.servings.map { it.label })

        val juice = products[1]
        assertEquals("Tropicana", juice.brand)
        assertEquals("1 cup (240 ml)", juice.firstServing.label)
        assertEquals(45.0, juice.servings[1].nutrients.kcal, 0.01)
        assertEquals(ML_SERVING, juice.servings.last().label)
    }

    @Test
    fun searchQueryIsCleanedAndEncoded() {
        assertEquals("greek yogurt 2%", OpenFoodFacts.cleanQuery("  greek: yogurt (2%)! "))
        val url = OpenFoodFacts.searchUrl("ben & jerry's")
        assertTrue(url.startsWith("https://search.openfoodfacts.org/search?q=ben%20%26%20jerry%27s&"))
    }

    @Test
    fun amountsAndNumbersReadNaturally() {
        assertEquals("1 cup", amountLabel(1.0, "1 cup"))
        assertEquals("1.5 × 1 cup", amountLabel(1.5, "1 cup"))
        assertEquals("150 g", amountLabel(150.0, GRAM_SERVING))
        assertEquals("1,240", kcal(1240.4))
        assertEquals(1.5, "1,5".toNumberOrNull())
        assertNull("abc".toNumberOrNull())
        assertEquals(Meal.LUNCH, Meal.forTime(java.time.LocalTime.of(12, 30)))
        assertEquals(Meal.SNACKS, Meal.parse("snack"))
        assertNotNull(sample.food(1))
        assertEquals(180.78, convertWeight(82.0, WeightUnit.KG, WeightUnit.LB), 0.01)
    }
}
