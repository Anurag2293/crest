package com.anurag.crest.data

import org.json.JSONArray
import org.json.JSONObject

fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
fun JSONObject.objects(key: String): List<JSONObject> = optJSONArray(key)?.objects().orEmpty()
/** The string at [key], or null when it is missing, JSON null or blank. */
fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
