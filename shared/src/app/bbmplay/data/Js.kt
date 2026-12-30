package app.bbmplay.data

import kotlinx.serialization.json.*

val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = false; coerceInputValues = true }

/** Small steps through YouTube's deep answers: a missing step gives null instead of an error. */
operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.let { (it as Map<String, JsonElement>)[key] }
fun JsonElement?.at(vararg path: Any): JsonElement? {
    var e = this
    for (p in path) e = when (p) { is Int -> (e as? JsonArray)?.getOrNull(p); else -> e[p as String] }
    return e
}
val JsonElement?.str: String? get() = (this as? JsonPrimitive)?.contentOrNull
val JsonElement?.list: List<JsonElement> get() = (this as? JsonArray).orEmpty()
val JsonElement?.long: Long? get() = (this as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.toLong()
val JsonElement?.runs: List<JsonElement> get() = this["runs"].list
val JsonElement?.text: String? get() = this["simpleText"].str ?: runs.takeIf { it.isNotEmpty() }?.joinToString("") { it["text"].str.orEmpty() } ?: this["content"].str

/** Every value under [key], wherever it is. */
fun JsonElement?.all(key: String, out: MutableList<JsonElement> = mutableListOf()): List<JsonElement> {
    when (this) {
        is JsonObject -> for ((k, v) in this) { if (k == key) out += v else v.all(key, out) }
        is JsonArray -> forEach { it.all(key, out) }
        else -> Unit
    }
    return out
}
fun JsonElement?.first(key: String): JsonElement? {
    when (this) {
        is JsonObject -> { (this as Map<String, JsonElement>)[key]?.let { return it }; for (v in values) v.first(key)?.let { return it } }
        is JsonArray -> for (v in this) v.first(key)?.let { return it }
        else -> Unit
    }
    return null
}
