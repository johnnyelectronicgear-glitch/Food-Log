package com.johnnyelectronicgear.foodlog

import android.util.Log
import com.thelightphone.sdk.LightFileShare
import com.thelightphone.sdk.SealedLightContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Holds all data in memory and saves it to a JSON file in the tool's private storage after
 * every change. Nothing here ever leaves the phone.
 */
class CalRepository private constructor(
    private val file: File,
    private val fileShare: LightFileShare,
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveLock = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<CalData> = _data.asStateFlow()

    private fun load(): CalData = try {
        if (file.exists()) {
            json.decodeFromString(CalData.serializer(), file.readText())
                .let { d -> d.copy(foods = d.foods.map { it.migrated() }) }
        } else CalData()
    } catch (e: Exception) {
        Log.e(TAG, "Could not read saved data, keeping a backup and starting fresh", e)
        file.copyTo(File(file.parentFile, "$FILE_NAME.broken"), overwrite = true)
        CalData()
    }

    private fun update(transform: (CalData) -> CalData) {
        val newData = synchronized(this) {
            transform(_data.value).also { _data.value = it }
        }
        saveScope.launch {
            saveLock.withLock {
                // only write the newest state; skip if a later change already superseded this one
                if (_data.value !== newData) return@withLock
                val tmp = File(file.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(json.encodeToString(CalData.serializer(), newData))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
                writeExports(newData)
            }
        }
    }

    /** refreshes the CSV / Markdown files that the Tool Manager offers for download */
    private fun writeExports(data: CalData) {
        try {
            Exports.files(data).forEach { (name, content) ->
                fileShare.write("${Exports.DIR}/$name") { it.write(content) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not write export files", e)
        }
    }

    /** imports every CSV waiting in the Tool Manager import folder; returns a summary or null */
    fun importPending(): String? {
        val files = fileShare.list(Imports.DIR).filter { it.isFile }
        if (files.isEmpty()) return null
        val messages = mutableListOf<String>()
        files.forEach { f ->
            val path = "${Imports.DIR}/${f.name}"
            val text = fileShare.read(path) { it.readText() }
            if (text != null) {
                var summary = ""
                update { d ->
                    val result = Imports.importCsv(d, text)
                    summary = result.summary
                    result.data
                }
                messages += "${f.name}: $summary"
            }
            fileShare.delete(path)
        }
        return messages.joinToString("\n")
    }

    /** writes the export files once, e.g. on first launch before anything changed */
    fun refreshExports() {
        saveScope.launch {
            saveLock.withLock { writeExports(_data.value) }
        }
    }

    // ── foods ────────────────────────────────────────────────────────

    /**
     * saves a food you typed in and returns its id. With [servingGrams] (the serving's weight in
     * grams) the food also converts to g / oz / lb / kg.
     */
    fun addFood(name: String, brand: String, serving: Serving, servingGrams: Double? = null, code: String = ""): Long {
        var id = 0L
        update { d ->
            id = d.nextId
            val food = if (servingGrams != null && servingGrams > 0) {
                Food(
                    id, name, brand, code, servings = listOf(serving.copy(grams = servingGrams)),
                    baseUnit = "g", per100 = serving.nutrients * (100.0 / servingGrams),
                )
            } else {
                Food(id, name, brand, code, servings = listOf(serving))
            }
            d.copy(foods = d.foods + food, nextId = d.nextId + 1)
        }
        return id
    }

    /** saves (or refreshes) a food from Open Food Facts so it works offline later; returns its id */
    fun saveOnlineFood(product: OpenFoodFacts.Product): Long {
        var id = 0L
        update { d ->
            val existing = d.foods.find { product.code.isNotBlank() && sameBarcode(it.code, product.code) }
            if (existing != null) {
                id = existing.id
                // keep servings you added yourself, refresh the rest
                val own = existing.servings.filter { s -> product.servings.none { it.label == s.label } }
                d.copy(
                    foods = d.foods.map {
                        if (it.id != existing.id) it
                        else it.copy(
                            name = product.name, brand = product.brand, baseUnit = product.baseUnit,
                            per100 = product.per100, servings = product.servings + own,
                        )
                    },
                )
            } else {
                id = d.nextId
                d.copy(foods = d.foods + product.toFood(id), nextId = d.nextId + 1)
            }
        }
        return id
    }

    /** a saved food with this barcode, if any */
    fun foodByBarcode(code: String): Food? =
        _data.value.foods.find { it.code.isNotBlank() && sameBarcode(it.code, code) }

    /**
     * Adds your own serving to a food, e.g. "1 cup" = 140 g, and returns it. Foods without a
     * known weight take [servings] of their first serving instead of grams.
     */
    fun addCustomServing(foodId: Long, name: String, grams: Double?, servings: Double?): Serving? {
        val food = _data.value.food(foodId) ?: return null
        val base = food.per100
        val serving = when {
            base != null && grams != null && grams > 0 ->
                Serving("1 $name (${grams.trimmed()} ${food.baseUnit})", base * (grams / 100.0), grams = grams)
            servings != null && servings > 0 && food.servings.isNotEmpty() -> {
                val first = food.servings.first()
                Serving("1 $name (${servings.trimmed()} × ${first.label})", first.nutrients * servings)
            }
            else -> return null
        }
        updateFood(foodId) { f -> f.copy(servings = f.servings.filterNot { it.label == serving.label } + serving) }
        return serving
    }

    /** removes one of your servings from a food (built-in units can't be removed) */
    fun deleteServing(foodId: Long, label: String) = updateFood(foodId) { f ->
        f.copy(servings = f.servings.filterNot { it.label == label })
    }

    fun toggleFavorite(foodId: Long) = updateFood(foodId) { it.copy(favorite = !it.favorite) }

    /** removes a food from your saved foods; anything already logged stays in the log */
    fun deleteFood(foodId: Long) = update { d ->
        d.copy(
            foods = d.foods.filterNot { it.id == foodId },
            entries = d.entries.map { if (it.foodId == foodId) it.copy(foodId = null) else it },
        )
    }

    private fun updateFood(foodId: Long, transform: (Food) -> Food) = update { d ->
        d.copy(foods = d.foods.map { if (it.id == foodId) transform(it) else it })
    }

    // ── log ──────────────────────────────────────────────────────────

    fun addEntry(date: String, meal: Meal, food: Food, serving: Serving, quantity: Double) = update { d ->
        val entry = FoodEntry(
            id = d.nextId,
            date = date,
            meal = meal,
            foodId = food.id,
            name = food.name,
            brand = food.brand,
            serving = serving,
            quantity = quantity,
        )
        d.copy(
            entries = d.entries + entry,
            foods = d.foods.map {
                if (it.id == food.id) it.copy(lastUsed = System.currentTimeMillis(), lastServing = serving.label) else it
            },
            nextId = d.nextId + 1,
        )
    }

    fun updateEntry(entryId: Long, meal: Meal, serving: Serving, quantity: Double) = update { d ->
        d.copy(
            entries = d.entries.map {
                if (it.id == entryId) it.copy(meal = meal, serving = serving, quantity = quantity) else it
            },
        )
    }

    fun deleteEntry(entryId: Long) = update { d -> d.copy(entries = d.entries.filterNot { it.id == entryId }) }

    // ── goals & settings ─────────────────────────────────────────────

    fun updateGoals(transform: (Goals) -> Goals) = update { it.copy(goals = transform(it.goals)) }

    fun updateSettings(transform: (Settings) -> Settings) = update { it.copy(settings = transform(it.settings)) }

    // ── weight ───────────────────────────────────────────────────────

    /** logs a weight for a day, replacing that day's weight if there is one */
    fun setWeight(date: String, value: Double, unit: WeightUnit) = update { d ->
        val existing = d.weights.find { it.date == date }
        if (existing != null) {
            d.copy(weights = d.weights.map { if (it.id == existing.id) it.copy(value = value, unit = unit) else it })
        } else {
            d.copy(weights = d.weights + WeightEntry(d.nextId, date, value, unit), nextId = d.nextId + 1)
        }
    }

    fun deleteWeight(entryId: Long) = update { d -> d.copy(weights = d.weights.filterNot { it.id == entryId }) }

    companion object {
        /** "0012345678905" and "012345678905" are the same product (EAN-13 vs UPC-A) */
        fun sameBarcode(a: String, b: String) = a.trimStart('0') == b.trimStart('0') && a.trimStart('0').isNotEmpty()

        private const val TAG = "CalRepository"
        private const val FILE_NAME = "foodlog-data.json"

        @Volatile
        private var instance: CalRepository? = null

        fun get(context: SealedLightContext): CalRepository =
            instance ?: synchronized(this) {
                instance ?: CalRepository(File(context.filesDir, FILE_NAME), context.fileShare)
                    .also { instance = it }
            }
    }
}
