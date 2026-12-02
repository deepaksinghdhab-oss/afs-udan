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
    val free: Boolean = false,
    val subject: String = "",
    val chapter: String = "",
    val notes: String = "",
    val isPublic: Boolean = true,
    val ownerUid: String = "",
    val kind: String = KIND_CLASS,
    val createdAt: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("teacher", teacher).put("source", source).put("free", free)
        .put("subject", subject).put("chapter", chapter).put("notes", notes).put("isPublic", isPublic)
        .put("ownerUid", ownerUid).put("kind", kind).put("createdAt", createdAt)

    companion object {
        const val KIND_CLASS = "class"
        const val KIND_TUTORIAL = "tutorial"

        fun fromJson(o: JSONObject) = AudioItem(
            id = o.optString("id"), title = o.optString("title"), teacher = o.optString("teacher"),
            source = o.optString("source"), free = o.optBoolean("free", false),
            subject = o.optString("subject"), chapter = o.optString("chapter"), notes = o.optString("notes"),
            isPublic = o.optBoolean("isPublic", true), ownerUid = o.optString("ownerUid"),
            kind = o.optString("kind", KIND_CLASS).ifBlank { KIND_CLASS }, createdAt = o.optLong("createdAt", 0L)
        )
    }
}

/** What a teacher or admin posts: audio plus its details. */
data class AudioPost(
    val title: String,
    val subject: String,
    val chapter: String,
    val notes: String,
    val isPublic: Boolean,
    val free: Boolean,
    val kind: String,
    val teacher: String
)

data class Tutorial(
    val id: String,
    val title: String,
    val url: String,
    val free: Boolean,
    val ownerUid: String = ""
) {
    fun toJson(): JSONObject =
        JSONObject().put("id", id).put("title", title).put("url", url).put("free", free).put("ownerUid", ownerUid)

    companion object {
        fun fromJson(o: JSONObject) = Tutorial(
            o.optString("id"), o.optString("title"), o.optString("url"), o.optBoolean("free", false), o.optString("ownerUid")
        )
    }
}

/** A student's voice question about a class. [audio] is a download address or a local file path. */
data class Question(
    val id: String,
    val classId: String,
    val classTitle: String,
    val teacherUid: String,
    val studentUid: String,
    val studentName: String,
    val audio: String,
    val createdAt: Long,
    val answered: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("classId", classId).put("classTitle", classTitle).put("teacherUid", teacherUid)
        .put("studentUid", studentUid).put("studentName", studentName).put("audio", audio)
        .put("createdAt", createdAt).put("answered", answered)

    companion object {
        fun fromJson(o: JSONObject) = Question(
            o.optString("id"), o.optString("classId"), o.optString("classTitle"), o.optString("teacherUid"),
            o.optString("studentUid"), o.optString("studentName"), o.optString("audio"),
            o.optLong("createdAt", 0L), o.optBoolean("answered", false)
        )
    }
}

data class UserInfo(val uid: String, val name: String, val email: String, val role: String, val blocked: Boolean)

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

class LocalQuestions(private val prefs: AppPrefs) {
    fun all(): List<Question> = try {
        val array = JSONArray(prefs.questionsJson)
        (0 until array.length())
            .mapNotNull { array.optJSONObject(it) }
            .map { Question.fromJson(it) }
            .filter { it.id.isNotBlank() && File(it.audio).exists() }
    } catch (e: JSONException) {
        emptyList()
    }

    fun add(question: Question) = save(listOf(question) + all())

    fun markAnswered(id: String) = save(all().map { if (it.id == id) it.copy(answered = true) else it })

    private fun save(list: List<Question>) {
        val array = JSONArray()
        list.forEach { array.put(it.toJson()) }
        prefs.questionsJson = array.toString()
    }
}
