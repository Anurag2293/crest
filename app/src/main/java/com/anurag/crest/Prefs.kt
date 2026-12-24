package com.anurag.crest

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.anurag.crest.data.objects
import org.json.JSONArray
import org.json.JSONObject

/** Keys live in their own file, which the backup rules leave out, so they never leave the phone. */
class Prefs(context: Context) {
    private val keys = context.getSharedPreferences("keys", Context.MODE_PRIVATE)
    private val main = context.getSharedPreferences("crest", Context.MODE_PRIVATE)

    var footballKey by mutableStateOf(keys.getString("football", "").orEmpty()); private set
    var cricketKey by mutableStateOf(keys.getString("cricket", "").orEmpty()); private set

    /** In the order they were followed. */
    var follows by mutableStateOf(
        JSONArray(main.getString("follows", "[]")).objects().map { Team(it.getString("id"), it.getString("name")) }
    ); private set

    fun saveFootballKey(key: String) { footballKey = key.trim(); keys.edit().putString("football", footballKey).apply() }
    fun saveCricketKey(key: String) { cricketKey = key.trim(); keys.edit().putString("cricket", cricketKey).apply() }

    fun isFollowed(id: String) = follows.any { it.id == id }

    fun toggle(team: Team) {
        follows = if (isFollowed(team.id)) follows.filter { it.id != team.id } else follows + team
        val json = JSONArray(follows.map { JSONObject().put("id", it.id).put("name", it.name) })
        main.edit().putString("follows", json.toString()).apply()
    }
}
