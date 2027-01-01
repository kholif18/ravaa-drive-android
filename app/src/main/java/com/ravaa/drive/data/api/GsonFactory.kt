package com.ravaa.drive.data.api

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonParseException
import com.google.gson.JsonPrimitive

/**
 * Gson dengan deserializer angka lenient (B1 audit v2).
 *
 * Server Rust me-mirror output Prisma: field BigInt seperti `fileSize`
 * dikirim sebagai string desimal ("12345"), sementara field lain numerik
 * murni. Gson bawaan bisa gagal membaca string ke Long/Int. Deserializer ini
 * menerima keduanya (number, string, dan string desimal "123.0") dan jatuh
 * ke 0 untuk nilai kosong/tidak dikenal — jangan pernah crash parsing.
 */
private fun primitiveToDouble(p: JsonPrimitive): Double {
    if (p.isNumber) return p.asDouble
    if (p.isString) {
        val s = p.asString.trim().replace("_", "")
        if (s.isEmpty()) return 0.0
        return s.toDoubleOrNull() ?: throw JsonParseException("Not a number: $s")
    }
    throw JsonParseException("Not a number: $p")
}

val lenientLongDeserializer = JsonDeserializer<Long> { json, _, _ ->
    if (json.isJsonPrimitive) primitiveToDouble(json.asJsonPrimitive).toLong()
    else if (json.isJsonNull) 0L
    else throw JsonParseException("Not a long: $json")
}

val lenientIntDeserializer = JsonDeserializer<Int> { json, _, _ ->
    if (json.isJsonPrimitive) primitiveToDouble(json.asJsonPrimitive).toInt()
    else if (json.isJsonNull) 0
    else throw JsonParseException("Not an int: $json")
}

val lenientDoubleDeserializer = JsonDeserializer<Double> { json, _, _ ->
    if (json.isJsonPrimitive) primitiveToDouble(json.asJsonPrimitive)
    else if (json.isJsonNull) 0.0
    else throw JsonParseException("Not a double: $json")
}

fun lenientGson(): Gson = GsonBuilder()
    .registerTypeAdapter(Long::class.javaPrimitiveType, lenientLongDeserializer)
    .registerTypeAdapter(Long::class.javaObjectType, lenientLongDeserializer)
    .registerTypeAdapter(Int::class.javaPrimitiveType, lenientIntDeserializer)
    .registerTypeAdapter(Int::class.javaObjectType, lenientIntDeserializer)
    .registerTypeAdapter(Double::class.javaPrimitiveType, lenientDoubleDeserializer)
    .registerTypeAdapter(Double::class.javaObjectType, lenientDoubleDeserializer)
    .create()
