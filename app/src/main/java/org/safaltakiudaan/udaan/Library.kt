package org.safaltakiudaan.udaan

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

data class AudioItem(
    val id: String,
    val title: String,
    val teacher: String,
    val source: String,
    val free: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("teacher", teacher).put("source", source).put("free", free)

    companion object {
        fun fromJson(o: JSONObject) = AudioItem(
            o.optString("id"), o.optString("title"), o.optString("teacher"),
            o.optString("source"), o.optBoolean("free", false)
        )
    }
}

data class Tutorial(val id: String, val title: String, val url: String, val free: Boolean) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("url", url).put("free", free)

    companion object {
        fun fromJson(o: JSONObject) = Tutorial(
            o.optString("id"), o.optString("title"), o.optString("url"), o.optBoolean("free", false)
        )
    }
}

class LocalLibrary(private val prefs: AppPrefs) {
    fun all(): List<AudioItem> = try {
        val array = JSONArray(prefs.libraryJson)
        (0 until array.length())
            .mapNotNull { array.optJSONObject(it) }
            .map { AudioItem.fromJson(it) }
            .filter { it.id.isNotBlank() && (it.source.startsWith("http") || File(it.source).exists()) }
    } catch (e: JSONException) {
        emptyList()
    }

    fun add(item: AudioItem) {
        val array = JSONArray()
        array.put(item.toJson())
        all().forEach { array.put(it.toJson()) }
        prefs.libraryJson = array.toString()
    }
}

class LocalTutorials(private val prefs: AppPrefs) {
    fun all(): List<Tutorial> = try {
        val array = JSONArray(prefs.tutorialsJson)
        (0 until array.length())
            .mapNotNull { array.optJSONObject(it) }
            .map { Tutorial.fromJson(it) }
            .filter { it.title.isNotBlank() && it.url.isNotBlank() }
    } catch (e: JSONException) {
        emptyList()
    }

    fun add(tutorial: Tutorial) {
        val array = JSONArray()
        array.put(tutorial.toJson())
        all().forEach { array.put(it.toJson()) }
        prefs.tutorialsJson = array.toString()
    }
}
