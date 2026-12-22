package com.fernandocorreia.khepri.feature.progress.data

import com.fernandocorreia.khepri.core.api.ApiJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** The contract's `trainingstats_*` golden responses. */
internal object Goldens {
    fun text(name: String): String =
        requireNotNull(javaClass.getResource("/trainingstats_$name.golden.json")) { name }.readText()

    fun json(name: String): JsonObject = ApiJson.default.parseToJsonElement(text(name)).jsonObject

    fun <T> decode(serializer: KSerializer<T>, json: JsonObject): T =
        ApiJson.default.decodeFromJsonElement(serializer, json)

    fun <T> decode(serializer: KSerializer<T>, name: String): T = decode(serializer, json(name))
}

internal fun JsonObject.with(key: String, value: JsonElement): JsonObject = JsonObject(this + (key to value))

internal fun JsonObject.edit(key: String, change: (JsonObject) -> JsonObject): JsonObject =
    with(key, change(getValue(key).jsonObject))

/** Changes the first object of the array under [key]. */
internal fun JsonObject.editFirst(key: String, change: (JsonObject) -> JsonObject): JsonObject {
    val items = getValue(key).jsonArray
    return with(key, JsonArray(listOf(change(items.first().jsonObject)) + items.drop(1)))
}
