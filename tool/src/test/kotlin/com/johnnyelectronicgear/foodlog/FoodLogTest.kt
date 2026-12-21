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
               "nutriments":{"energy-kj_100g":188.28,"carbohydrates_100g":10.4,"sugars_100g":9,"salt_100g":0.025}}
            ],"count":3,"page_count":1}
        """.trimIndent()
        val products = OpenFoodFacts.parseSearch(body)
        assertEquals(2, products.size)

        val yogurt = products[0]
        assertEquals("Plain Nonfat Greek Yogurt", yogurt.name)
        assertEquals("Chobani", yogurt.brand)
        assertEquals("1 serving (170 g)", yogurt.firstServing.label)
        assertEquals(90.1, yogurt.firstServing.nutrients.kcal, 0.01)
        assertEquals(170.0, yogurt.firstServing.grams)
        assertEquals("g", yogurt.baseUnit)
        assertEquals(53.0, yogurt.per100.kcal, 0.001)
        assertEquals(
            listOf("1 serving (170 g)", "g", "oz", "lb", "kg"),
            yogurt.toFood(1).portions().map { it.label },
        )

        val juice = products[1]
        assertEquals("Tropicana", juice.brand)
        assertEquals("1 cup (240 ml)", juice.firstServing.label)
        assertEquals("ml", juice.baseUnit)
        assertEquals(45.0, juice.per100.kcal, 0.01)
        assertEquals(9.0, juice.per100.sugar, 0.001)
        assertEquals(10.0, juice.per100.sodium, 0.001) // from salt: 0.025 g / 2.5 = 10 mg
        val cup = juice.toFood(1).portions().first { it.label == "cup" }
        assertEquals(106.5, cup.nutrients.kcal, 0.1)
    }

    @Test
    fun searchQueryIsCleanedAndEncoded() {
        assertEquals("greek yogurt 2%", OpenFoodFacts.cleanQuery("  greek: yogurt (2%)! "))
        val url = OpenFoodFacts.searchUrl("ben & jerry's")
        assertTrue(url.startsWith("https://search.openfoodfacts.org/search?q=ben%20%26%20jerry%27s&"))
    }

    @Test
    fun amountsAndNumbersReadNaturally() {
        val cup = Serving("1 cup", Nutrients(100.0))
        assertEquals("1 cup", amountLabel(1.0, cup))
        assertEquals("1.5 × 1 cup", amountLabel(1.5, cup))
        assertEquals("150 g", amountLabel(150.0, Serving("g", Nutrients(1.0), grams = 1.0, isUnit = true)))
        assertEquals("150 g", amountLabel(150.0, Serving("1 g", Nutrients(1.0)))) // saved by v0.1
        assertEquals("1,240", kcal(1240.4))
        assertEquals(1.5, "1,5".toNumberOrNull())
        assertNull("abc".toNumberOrNull())
        assertEquals(Meal.LUNCH, Meal.forTime(java.time.LocalTime.of(12, 30)))
        assertEquals(Meal.SNACKS, Meal.parse("snack"))
        assertNotNull(sample.food(1))
        assertEquals(180.78, convertWeight(82.0, WeightUnit.KG, WeightUnit.LB), 0.01)
    }

    private val almonds = Food(
        9, "Almonds", "Blue Diamond", "0041570054161",
        servings = listOf(Serving("1 serving (28 g)", Nutrients(164.0, 6.0, 6.0, 14.0), grams = 28.0)),
        baseUnit = "g", per100 = Nutrients(585.7, 21.4, 21.4, 50.0),
    )

    @Test
    fun convertsBetweenUnitsKeepingTheSameAmount() {
        val portions = almonds.portions()
        val serving = portions[0]
        val g = portions.first { it.label == "g" }
        val oz = portions.first { it.label == "oz" }
        assertEquals(56.0, Units.convert(2.0, serving, g))
        assertEquals(1.98, Units.convert(2.0, serving, oz))
        assertEquals(166.0, oz.nutrients.kcal, 0.1)
        // unknown size: start over at the default amount
        assertEquals(1.0, Units.convert(3.0, Serving("1 bowl", Nutrients()), oz))
        assertEquals(100.0, Units.convert(3.0, Serving("1 bowl", Nutrients()), g))
        assertEquals(10.0, Units.step(g))
        assertEquals(0.5, Units.step(oz))
    }

    @Test
    fun remembersTheLastPortionUsed() {
        assertEquals("1 serving (28 g)", almonds.defaultPortion()?.label)
        assertEquals("oz", almonds.copy(lastServing = "oz").defaultPortion()?.label)
    }

    @Test
    fun upgradesFoodsSavedByVersion01() {
        val old = Food(
            1, "Yogurt", "Chobani", "123",
            servings = listOf(
                Serving("1 serving (170 g)", Nutrients(90.1, 17.0, 6.0, 0.0)),
                Serving("100 g", Nutrients(53.0, 10.0, 3.5, 0.0)),
                Serving("1 g", Nutrients(0.53, 0.1, 0.035, 0.0)),
            ),
        )
        val new = old.migrated()
        assertEquals("g", new.baseUnit)
        assertEquals(53.0, new.per100?.kcal)
        assertEquals(listOf("1 serving (170 g)"), new.servings.map { it.label })
        assertEquals(170.0, new.servings[0].grams)
        assertEquals(new, new.migrated())
    }

    @Test
    fun foodsWithUnitsRoundTripThroughCsv() {
        val data = CalData(foods = listOf(almonds.copy(favorite = true)))
        val imported = Imports.importCsv(CalData(), Exports.foodsCsv(data)).data.foods.single()
        assertEquals("g", imported.baseUnit)
        assertEquals(585.7, imported.per100!!.kcal, 0.01)
        assertEquals(28.0, imported.servings.single().grams)
        assertEquals("0041570054161", imported.code)
        assertTrue(imported.favorite)
    }

    @Test
    fun loggedUnitsStayUnitsAfterImport() {
        val oz = almonds.portions().first { it.label == "oz" }
        val data = CalData(entries = listOf(FoodEntry(1, "2026-12-15", Meal.SNACKS, 9, "Almonds", "", oz, 1.5)))
        val entry = Imports.importCsv(CalData(), Exports.logCsv(data)).data.entries.single()
        assertEquals("1.5 oz", entry.amountLabel())
    }

    @Test
    fun parsesBarcodeLookups() {
        val found = """{"code":"0041570054161","status":1,"product":{"product_name":"Almonds","brands":"Blue Diamond",
            "serving_size":"28 g","serving_quantity":28,"nutriments":{"energy-kcal_100g":579,"proteins_100g":21}}}"""
        val p = OpenFoodFacts.parseProductResponse(found, "0041570054161")
        assertNotNull(p)
        assertEquals("Almonds", p.name)
        assertEquals("0041570054161", p.code)
        assertNull(OpenFoodFacts.parseProductResponse("""{"status":0,"status_verbose":"product not found"}""", "1"))
        assertTrue(OpenFoodFacts.productUrl("0041570054161").startsWith("https://world.openfoodfacts.org/api/v2/product/0041570054161.json?fields="))
        assertTrue(CalRepository.sameBarcode("041570054161", "0041570054161"))
    }

    @Test
    fun fiberSugarAndSodiumRoundTripThroughCsv() {
        val bar = Serving("1 bar", Nutrients(200.0, 10.0, 25.0, 7.0, fiber = 5.0, sugar = 12.0, sodium = 180.0))
        val data = CalData(
            foods = listOf(Food(1, "Bar", servings = listOf(bar))),
            entries = listOf(FoodEntry(2, "2026-12-20", Meal.SNACKS, 1, "Bar", "", bar, 2.0)),
        )
        val log = Imports.importCsv(CalData(), Exports.logCsv(data)).data.entries.single()
        assertEquals(10.0, log.total.fiber, 0.01)
        assertEquals(24.0, log.total.sugar, 0.01)
        assertEquals(360.0, log.total.sodium, 0.01)
        val food = Imports.importCsv(CalData(), Exports.foodsCsv(data)).data.foods.single()
        assertEquals(180.0, food.servings.single().nutrients.sodium, 0.01)
    }

    @Test
    fun nutrientsReadTheirGoals() {
        val total = Nutrients(1240.0, 82.0, 120.0, 40.0, 12.0, 41.0, 1850.0)
        assertEquals(1850.0, Nutrient.SODIUM.of(total))
        assertEquals(2300.0, Nutrient.SODIUM.goal(Goals()))
        assertEquals("1,850 mg", Nutrient.SODIUM.amount(1850.0))
        assertTrue(Nutrient.SUGAR.isLimit)
        assertEquals(30.0, Nutrient.FIBER.goal(Goals()))
    }
}
