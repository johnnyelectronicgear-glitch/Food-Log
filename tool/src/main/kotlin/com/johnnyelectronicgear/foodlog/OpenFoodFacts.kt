package com.johnnyelectronicgear.foodlog

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.io.IOException
import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Food search on Open Food Facts (openfoodfacts.org), a free, open food database.
 *
 * PRIVACY: this is the only code in the tool that uses the internet. It runs only when you tap
 * "Search Open Food Facts" (sends only the words you searched for) or scan a barcode that isn't
 * among your saved foods (sends only the barcode number), plus a User-Agent naming this tool,
 * which Open Food Facts asks every app to send. Nothing about you or your log is sent.
 */
object OpenFoodFacts {

    private const val SEARCH_URL = "https://search.openfoodfacts.org/search"
    private const val PRODUCT_URL = "https://world.openfoodfacts.org/api/v2/product"
    private const val USER_AGENT =
        "FoodLogLightPhoneTool/$CAL_VERSION (+https://github.com/johnnyelectronicgear-glitch/food-log)"
    private const val FIELDS =
        "code,product_name,product_name_en,brands,serving_size,serving_quantity,serving_quantity_unit,nutriments"
    private const val US_FILTER = "countries:\"en:united-states\""
    private val PLAIN_AMOUNT = Regex("""[\d.,]+\s*(g|gr|grams?|ml|mL)""", RegexOption.IGNORE_CASE)

    private val json = Json { ignoreUnknownKeys = true }

    private val client by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
            }
        }
    }

    /**
     * A food as Open Food Facts describes it, already converted to what the tool needs:
     * what 100 g (or 100 ml) contains, plus the package's serving size when it has one.
     */
    data class Product(
        val code: String,
        val name: String,
        val brand: String,
        val baseUnit: String,
        val per100: Nutrients,
        val servings: List<Serving>,
    ) {
        fun toFood(id: Long) = Food(
            id = id, name = name, brand = brand, code = code, servings = servings,
            baseUnit = baseUnit, per100 = per100,
        )

        /** what the list shows: the package serving, or 100 g */
        val firstServing: Serving get() = toFood(0).portions().first()
    }

    /**
     * Searches by name. With [usFirst], looks at US products first and falls back to worldwide
     * when that finds nothing. Throws [IOException] when Open Food Facts can't be reached.
     */
    suspend fun search(query: String, usFirst: Boolean): List<Product> {
        val words = cleanQuery(query)
        if (words.isBlank()) return emptyList()
        if (usFirst) {
            val us = runCatching { fetch(searchUrl("$words $US_FILTER")) }.getOrNull()
            if (!us.isNullOrEmpty()) return us
        }
        return fetch(searchUrl(words))
    }

    /**
     * Looks up one product by its barcode. Sends only the barcode number. Returns null when
     * Open Food Facts doesn't know it (or it has no calories listed); throws [IOException]
     * when Open Food Facts can't be reached.
     */
    suspend fun lookupBarcode(barcode: String): Product? {
        val digits = barcode.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        val response = try {
            client.get(productUrl(digits)) { header(HttpHeaders.UserAgent, USER_AGENT) }
        } catch (e: Exception) {
            throw IOException("Could not reach Open Food Facts", e)
        }
        if (response.status.value == 404) return null
        if (!response.status.isSuccess()) throw IOException("Open Food Facts answered ${response.status.value}")
        return parseProductResponse(response.bodyAsText(), digits)
    }

    fun productUrl(barcode: String) = "$PRODUCT_URL/$barcode.json?fields=${enc(FIELDS)}"

    /** Reads {"status": 1, "product": {...}}; null when the product isn't found. */
    fun parseProductResponse(body: String, barcode: String): Product? {
        val root = json.parseToJsonElement(body) as? JsonObject ?: return null
        val product = root["product"] as? JsonObject ?: return null
        return parseProduct(product)?.let { if (it.code.isBlank()) it.copy(code = barcode) else it }
    }

    private suspend fun fetch(url: String): List<Product> {
        val response = try {
            client.get(url) { header(HttpHeaders.UserAgent, USER_AGENT) }
        } catch (e: Exception) {
            throw IOException("Could not reach Open Food Facts", e)
        }
        if (!response.status.isSuccess()) throw IOException("Open Food Facts answered ${response.status.value}")
        return parseSearch(response.bodyAsText())
    }

    fun searchUrl(q: String, pageSize: Int = 25): String =
        "$SEARCH_URL?q=${enc(q)}&langs=en&page_size=$pageSize&fields=${enc(FIELDS)}"

    /** keeps letters, digits, spaces and a few harmless marks, so the text can't break the query */
    fun cleanQuery(text: String): String =
        text.replace(Regex("[^\\p{L}\\p{N}%' ]+"), " ").replace(Regex("\\s+"), " ").trim()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    // ── parsing ──────────────────────────────────────────────────────

    /** Reads a Search-a-licious response ({"hits": [...]}); skips products without a name or calories. */
    fun parseSearch(body: String): List<Product> {
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val hits = root["hits"] as? JsonArray ?: return emptyList()
        return hits.mapNotNull { (it as? JsonObject)?.let(::parseProduct) }
            .distinctBy { it.code.ifBlank { it.name + it.brand } }
    }

    fun parseProduct(p: JsonObject): Product? {
        val name = (p.str("product_name_en") ?: p.str("product_name"))?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val nutriments = p["nutriments"] as? JsonObject ?: return null
        val per100 = per100(nutriments) ?: return null
        val brand = brandOf(p["brands"])
        val liquid = p.str("serving_quantity_unit")?.lowercase() == "ml"
        val unit = if (liquid) "ml" else "g"

        val servings = mutableListOf<Serving>()
        val servingQty = p.num("serving_quantity")?.takeIf { it > 0 && it < 5000 }
        if (servingQty != null) {
            val sizeText = p.str("serving_size")?.trim().orEmpty()
            val label = when {
                sizeText.isEmpty() -> "1 serving (${servingQty.trimmed()} $unit)"
                // "170 g", "30g", "1 cup (240 ml)": already says the weight
                PLAIN_AMOUNT.matches(sizeText) || sizeText.contains('(') -> "1 serving ($sizeText)"
                // "1 cup", "2 cookies": add the weight
                else -> "$sizeText (${servingQty.trimmed()} $unit)"
            }
            servings += Serving(label, per100 * (servingQty / 100.0), grams = servingQty)
        }
        return Product(
            code = p.str("code").orEmpty(), name = name, brand = brand,
            baseUnit = unit, per100 = per100, servings = servings,
        )
    }

    private fun per100(n: JsonObject): Nutrients? {
        val kcal = n.num("energy-kcal_100g")
            ?: n.num("energy-kj_100g")?.let { it / 4.184 }
            ?: n.num("energy_100g")?.let { it / 4.184 } // "energy" is in kJ
            ?: return null
        return Nutrients(
            kcal = kcal,
            protein = n.num("proteins_100g") ?: 0.0,
            carbs = n.num("carbohydrates_100g") ?: 0.0,
            fat = n.num("fat_100g") ?: 0.0,
            fiber = n.num("fiber_100g") ?: 0.0,
            sugar = n.num("sugars_100g") ?: 0.0,
            // grams -> milligrams; labels without sodium often list salt (salt = sodium × 2.5)
            sodium = (n.num("sodium_100g") ?: n.num("salt_100g")?.let { it / 2.5 })?.let { it * 1000.0 } ?: 0.0,
        )
    }

    /** "Chobani, Danone" or ["chobani", "danone"] -> "Chobani" */
    private fun brandOf(e: JsonElement?): String {
        val first = when (e) {
            is JsonPrimitive -> e.contentOrNull?.split(',')?.firstOrNull()
            is JsonArray -> e.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
            else -> null
        }?.trim()?.removePrefix("xx:")?.removePrefix("en:").orEmpty()
        return first.split(' ', '-').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }.trim()
    }

    private fun JsonObject.str(key: String): String? = when (val v = this[key]) {
        is JsonPrimitive -> v.contentOrNull
        is JsonArray -> v.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
        else -> null
    }

    private fun JsonObject.num(key: String): Double? =
        (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toNumberOrNull() }
            ?.takeIf { it.isFinite() && it >= 0 }
}
