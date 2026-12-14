package com.example.ai

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

object JsonUtil {
    private val moshi: Moshi = Moshi.Builder().build()

    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )
    private val mapAdapter: JsonAdapter<Map<String, Any?>> = moshi.adapter(mapType)

    fun parseObject(json: String): Map<String, Any?> =
        mapAdapter.fromJson(json) ?: emptyMap()

    fun toJson(map: Map<String, Any?>): String =
        mapAdapter.toJson(map)
}

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.optMap(key: String): Map<String, Any?>? = this[key] as? Map<String, Any?>

@Suppress("UNCHECKED_CAST")
fun Map<String, Any?>.optList(key: String): List<Any?>? = this[key] as? List<Any?>

fun Map<String, Any?>.optString(key: String, default: String = ""): String =
    (this[key] as? String) ?: this[key]?.toString() ?: default

fun Map<String, Any?>.optInt(key: String, default: Int = 0): Int =
    (this[key] as? Number)?.toInt() ?: default

fun Map<String, Any?>.optLong(key: String, default: Long = 0L): Long =
    (this[key] as? Number)?.toLong() ?: default
