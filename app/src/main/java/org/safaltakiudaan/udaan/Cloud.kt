package org.safaltakiudaan.udaan

import android.content.Context
import android.net.Uri
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import java.io.File

data class LiveInfo(val isLive: Boolean, val title: String, val schedule: String, val streamUrl: String)

/**
 * Every Firebase call goes through here, so the app still runs before google-services.json exists.
 * The client only hides buttons; the real limits (teacher-only upload, admin delete and block)
 * are enforced by the rules in firebase/firestore.rules and firebase/storage.rules.
 */
@Suppress("DEPRECATION")
object Cloud {
    const val NOT_CONNECTED = "Firebase is not connected yet"

    fun ready(context: Context): Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    } catch (e: Exception) {
        false
    }

    private fun auth(context: Context): FirebaseAuth? =
        if (ready(context)) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    private fun db(context: Context): FirebaseFirestore? =
        if (ready(context)) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null

    private fun storage(context: Context): FirebaseStorage? =
        if (ready(context)) runCatching { FirebaseStorage.getInstance() }.getOrNull() else null

    fun uid(context: Context): String? = auth(context)?.currentUser?.uid

    fun signOut(context: Context) {
        runCatching { auth(context)?.signOut() }
        runCatching { GoogleSignIn.getClient(context, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut() }
        val prefs = AppPrefs(context)
        prefs.isAdmin = false
        prefs.blocked = false
    }

    // ---- Sign in -------------------------------------------------------------------------

    fun googleClient(context: Context): GoogleSignInClient? {
        if (!ready(context)) return null
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return try {
            val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(context.getString(resId))
                .requestEmail()
                .build()
            GoogleSignIn.getClient(context, options)
        } catch (e: Exception) {
            null
        }
    }

    fun signInWithGoogle(context: Context, idToken: String, done: (ok: Boolean, message: String) -> Unit) {
        val auth = auth(context) ?: return done(false, NOT_CONNECTED)
        try {
            auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val user = auth.currentUser
                        done(true, user?.displayName ?: user?.email ?: "")
                    } else {
                        done(false, task.exception?.localizedMessage ?: "Google sign-in failed")
                    }
                }
        } catch (e: Exception) {
            done(false, e.localizedMessage ?: "Google sign-in failed")
        }
    }

    fun emailAuth(context: Context, email: String, password: String, register: Boolean, done: (ok: Boolean, message: String) -> Unit) {
        val auth = auth(context) ?: return done(false, NOT_CONNECTED)
        try {
            val task = if (register) auth.createUserWithEmailAndPassword(email, password)
            else auth.signInWithEmailAndPassword(email, password)
            task.addOnCompleteListener { t ->
                if (t.isSuccessful) done(true, "") else done(false, t.exception?.localizedMessage ?: "Could not sign in")
            }
        } catch (e: Exception) {
            done(false, e.localizedMessage ?: "Could not sign in")
        }
    }

    // ---- Account state: admin and blocked ------------------------------------------------

    /** Records who signed in, so the admin can list and block users. */
    fun saveUserProfile(context: Context, role: String, name: String) {
        val user = auth(context)?.currentUser ?: return
        val db = db(context) ?: return
        runCatching {
            db.collection("users").document(user.uid).set(
                hashMapOf<String, Any>(
                    "name" to name, "email" to (user.email ?: ""), "role" to role,
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
        }
    }

    /** Refreshes the cached admin and blocked flags. Offline, the cached values stay. */
    fun refreshAccount(context: Context, done: () -> Unit = {}) {
        val prefs = AppPrefs(context)
        val uid = uid(context)
        val db = db(context)
        if (uid == null || db == null) {
            prefs.isAdmin = false
            prefs.blocked = false
            done()
            return
        }
        try {
            db.collection("admins").document(uid).get()
                .addOnSuccessListener { admin ->
                    prefs.isAdmin = admin.exists()
                    db.collection("blocked").document(uid).get()
                        .addOnSuccessListener { entry ->
                            prefs.blocked = entry.exists()
                            done()
                        }
                        .addOnFailureListener { done() }
                }
                .addOnFailureListener { done() }
        } catch (e: Exception) {
            done()
        }
    }

    fun fetchUsers(context: Context, done: (List<UserInfo>) -> Unit) {
        val db = db(context) ?: return done(emptyList())
        try {
            db.collection("blocked").get()
                .addOnSuccessListener { blockedSnap ->
                    val blockedIds = blockedSnap.documents.map { it.id }.toSet()
                    db.collection("users").get()
                        .addOnSuccessListener { snap ->
                            done(
                                snap.documents.map { d ->
                                    UserInfo(
                                        d.id, d.getString("name") ?: "", d.getString("email") ?: "",
                                        d.getString("role") ?: "", d.id in blockedIds
                                    )
                                }.sortedBy { it.name.lowercase() }
                            )
                        }
                        .addOnFailureListener { done(emptyList()) }
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (e: Exception) {
            done(emptyList())
        }
    }

    fun setBlocked(context: Context, uid: String, blocked: Boolean, done: (Boolean) -> Unit) {
        val db = db(context) ?: return done(false)
        try {
            val ref = db.collection("blocked").document(uid)
            val task = if (blocked) ref.set(hashMapOf<String, Any>("blockedAt" to System.currentTimeMillis())) else ref.delete()
            task.addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
        } catch (e: Exception) {
            done(false)
        }
    }

    fun saveTeacher(context: Context, uid: String, data: Map<String, Any>) {
        val db = db(context) ?: return
        runCatching { db.collection("teachers").document(uid).set(data) }
    }

    // ---- Storage helpers -----------------------------------------------------------------

    private fun upload(context: Context, path: String, file: Uri, onProgress: (Int) -> Unit, done: (url: String?, message: String) -> Unit) {
        val root = storage(context)?.reference ?: return done(null, NOT_CONNECTED)
        try {
            val ref = root.child(path)
            ref.putFile(file)
                .addOnProgressListener { t ->
                    if (t.totalByteCount > 0) onProgress((100 * t.bytesTransferred / t.totalByteCount).toInt())
                }
                .addOnSuccessListener {
                    ref.downloadUrl
                        .addOnSuccessListener { url -> done(url.toString(), "") }
                        .addOnFailureListener { done(null, it.localizedMessage ?: tr("Upload failed", "अपलोड विफल रहा")) }
                }
                .addOnFailureListener { done(null, it.localizedMessage ?: tr("Upload failed", "अपलोड विफल रहा")) }
        } catch (e: Exception) {
            done(null, e.localizedMessage ?: tr("Upload failed", "अपलोड विफल रहा"))
        }
    }

    private fun deleteFile(context: Context, url: String) {
        runCatching { storage(context)?.getReferenceFromUrl(url)?.delete() }
    }

    // ---- Classes and audio tutorials -----------------------------------------------------

    fun uploadClass(
        context: Context, file: Uri, post: AudioPost,
        onProgress: (Int) -> Unit, done: (ok: Boolean, message: String) -> Unit
    ) {
        val uid = uid(context) ?: return done(false, tr("Please log in again", "कृपया दोबारा लॉगिन करें"))
        val db = db(context) ?: return done(false, NOT_CONNECTED)
        upload(context, "classes/$uid/${System.currentTimeMillis()}", file, onProgress) { url, message ->
            if (url == null) {
                done(false, message)
                return@upload
            }
            val entry = hashMapOf<String, Any>(
                "title" to post.title, "subject" to post.subject, "chapter" to post.chapter, "notes" to post.notes,
                "teacher" to post.teacher, "ownerUid" to uid, "url" to url, "free" to post.free,
                "isPublic" to post.isPublic, "kind" to post.kind, "createdAt" to System.currentTimeMillis()
            )
            try {
                db.collection("classes").add(entry)
                    .addOnSuccessListener { done(true, "") }
                    .addOnFailureListener {
                        deleteFile(context, url)
                        done(false, it.localizedMessage ?: tr("Could not save the post", "पोस्ट सहेजी नहीं जा सकी"))
                    }
            } catch (e: Exception) {
                done(false, e.localizedMessage ?: tr("Could not save the post", "पोस्ट सहेजी नहीं जा सकी"))
            }
        }
    }

    private fun docToItem(d: DocumentSnapshot): AudioItem? {
        val url = d.getString("url") ?: return null
        if (url.isBlank()) return null
        return AudioItem(
            id = d.id,
            title = d.getString("title") ?: tr("Untitled class", "बिना शीर्षक की कक्षा"),
            teacher = d.getString("teacher") ?: "",
            source = url,
            free = d.getBoolean("free") ?: false,
            subject = d.getString("subject") ?: "",
            chapter = d.getString("chapter") ?: "",
            notes = d.getString("notes") ?: "",
            isPublic = d.getBoolean("isPublic") ?: true,
            ownerUid = d.getString("ownerUid") ?: d.getString("teacherUid") ?: "",
            kind = d.getString("kind") ?: AudioItem.KIND_CLASS,
            createdAt = d.getLong("createdAt") ?: 0L
        )
    }

    /** Everyone gets public posts; a signed-in teacher also gets their own private ones; [all] is for the admin. */
    fun fetchClasses(context: Context, all: Boolean, done: (List<AudioItem>) -> Unit) {
        val db = db(context) ?: return done(emptyList())
        val collection = db.collection("classes")
        val queries = mutableListOf<Query>()
        if (all) {
            queries += collection
        } else {
            queries += collection.whereEqualTo("isPublic", true)
            uid(context)?.let { queries += collection.whereEqualTo("ownerUid", it) }
        }
        val found = linkedMapOf<String, AudioItem>()
        var remaining = queries.size
        fun finishOne() {
            remaining--
            if (remaining == 0) done(found.values.sortedByDescending { it.createdAt })
        }
        for (query in queries) {
            try {
                query.get()
                    .addOnSuccessListener { snap ->
                        snap.documents.mapNotNull { docToItem(it) }.forEach { found[it.id] = it }
                        finishOne()
                    }
                    .addOnFailureListener { finishOne() }
            } catch (e: Exception) {
                finishOne()
            }
        }
    }

    fun deleteClass(context: Context, item: AudioItem, done: (Boolean) -> Unit) {
        val db = db(context) ?: return done(false)
        try {
            db.collection("classes").document(item.id).delete()
                .addOnSuccessListener {
                    deleteFile(context, item.source)
                    done(true)
                }
                .addOnFailureListener { done(false) }
        } catch (e: Exception) {
            done(false)
        }
    }

    // ---- YouTube tutorials ---------------------------------------------------------------

    fun fetchTutorials(context: Context, done: (List<Tutorial>) -> Unit) {
        val db = db(context) ?: return done(emptyList())
        try {
            db.collection("tutorials").get()
                .addOnSuccessListener { snap ->
                    done(snap.documents.map { d ->
                        Tutorial(
                            d.id, d.getString("title") ?: "", d.getString("url") ?: "",
                            d.getBoolean("free") ?: false, d.getString("ownerUid") ?: ""
                        )
                    }.filter { it.title.isNotBlank() && it.url.isNotBlank() })
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (e: Exception) {
            done(emptyList())
        }
    }

    fun saveTutorial(context: Context, tutorial: Tutorial) {
        val db = db(context) ?: return
        val uid = uid(context) ?: return
        runCatching {
            db.collection("tutorials").add(
                hashMapOf<String, Any>(
                    "title" to tutorial.title, "url" to tutorial.url, "free" to tutorial.free,
                    "ownerUid" to uid, "createdAt" to System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteTutorial(context: Context, id: String, done: (Boolean) -> Unit) {
        val db = db(context) ?: return done(false)
        try {
            db.collection("tutorials").document(id).delete()
                .addOnSuccessListener { done(true) }
                .addOnFailureListener { done(false) }
        } catch (e: Exception) {
            done(false)
        }
    }

    // ---- Student voice questions ---------------------------------------------------------

    fun sendQuestion(context: Context, file: File, question: Question, done: (ok: Boolean, message: String) -> Unit) {
        val uid = uid(context) ?: return done(false, tr("Please log in again", "कृपया दोबारा लॉगिन करें"))
        val db = db(context) ?: return done(false, NOT_CONNECTED)
        upload(context, "questions/$uid/${System.currentTimeMillis()}.m4a", Uri.fromFile(file), {}) { url, message ->
            if (url == null) {
                done(false, message)
                return@upload
            }
            val entry = hashMapOf<String, Any>(
                "classId" to question.classId, "classTitle" to question.classTitle,
                "teacherUid" to question.teacherUid, "studentUid" to uid,
                "studentName" to question.studentName, "audioUrl" to url,
                "createdAt" to System.currentTimeMillis(), "answered" to false
            )
            try {
                db.collection("questions").add(entry)
                    .addOnSuccessListener { done(true, "") }
                    .addOnFailureListener {
                        deleteFile(context, url)
                        done(false, it.localizedMessage ?: tr("Could not send", "भेजा नहीं जा सका"))
                    }
            } catch (e: Exception) {
                done(false, e.localizedMessage ?: tr("Could not send", "भेजा नहीं जा सका"))
            }
        }
    }

    /** A teacher gets questions for their own classes; [teacherUid] = null returns all (admin). */
    fun fetchQuestions(context: Context, teacherUid: String?, done: (List<Question>) -> Unit) {
        val db = db(context) ?: return done(emptyList())
        val collection = db.collection("questions")
        val query: Query = if (teacherUid == null) collection else collection.whereEqualTo("teacherUid", teacherUid)
        try {
            query.get()
                .addOnSuccessListener { snap ->
                    done(
                        snap.documents.map { d ->
                            Question(
                                d.id, d.getString("classId") ?: "", d.getString("classTitle") ?: "",
                                d.getString("teacherUid") ?: "", d.getString("studentUid") ?: "",
                                d.getString("studentName") ?: "", d.getString("audioUrl") ?: "",
                                d.getLong("createdAt") ?: 0L, d.getBoolean("answered") ?: false
                            )
                        }.filter { it.audio.isNotBlank() }.sortedByDescending { it.createdAt }
                    )
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (e: Exception) {
            done(emptyList())
        }
    }

    fun markAnswered(context: Context, id: String) {
        val db = db(context) ?: return
        runCatching { db.collection("questions").document(id).update("answered", true) }
    }

    fun deleteQuestion(context: Context, question: Question, done: (Boolean) -> Unit) {
        val db = db(context) ?: return done(false)
        try {
            db.collection("questions").document(question.id).delete()
                .addOnSuccessListener {
                    deleteFile(context, question.audio)
                    done(true)
                }
                .addOnFailureListener { done(false) }
        } catch (e: Exception) {
            done(false)
        }
    }

    // ---- Live class ----------------------------------------------------------------------

    fun fetchLive(context: Context, done: (LiveInfo) -> Unit) {
        val none = LiveInfo(false, "", "", "")
        val db = db(context) ?: return done(none)
        try {
            db.collection("live").document("current").get()
                .addOnSuccessListener { d ->
                    done(
                        LiveInfo(
                            d.getBoolean("isLive") ?: false, d.getString("title") ?: "",
                            d.getString("schedule") ?: "", d.getString("streamUrl") ?: ""
                        )
                    )
                }
                .addOnFailureListener { done(none) }
        } catch (e: Exception) {
            done(none)
        }
    }
}
