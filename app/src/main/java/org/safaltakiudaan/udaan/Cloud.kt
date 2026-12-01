package org.safaltakiudaan.udaan

import android.content.Context
import android.net.Uri
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage

data class LiveInfo(val isLive: Boolean, val title: String, val schedule: String, val streamUrl: String)

/** Every Firebase call goes through here, so the app still runs before google-services.json exists. */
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
    }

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

    fun saveTeacher(context: Context, uid: String, data: Map<String, Any>) {
        val db = db(context) ?: return
        runCatching { db.collection("teachers").document(uid).set(data) }
    }

    fun fetchClasses(context: Context, done: (List<AudioItem>) -> Unit) {
        val db = db(context) ?: return done(emptyList())
        try {
            db.collection("classes").orderBy("createdAt", Query.Direction.DESCENDING).get()
                .addOnSuccessListener { snap ->
                    done(snap.documents.map { d ->
                        AudioItem(d.id, d.getString("title") ?: tr("Untitled class", "बिना शीर्षक की कक्षा"), d.getString("teacher") ?: "", d.getString("url") ?: "", d.getBoolean("free") ?: false)
                    }.filter { it.source.isNotBlank() })
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (e: Exception) {
            done(emptyList())
        }
    }

    fun fetchLive(context: Context, done: (LiveInfo) -> Unit) {
        val none = LiveInfo(false, "", "", "")
        val db = db(context) ?: return done(none)
        try {
            db.collection("live").document("current").get()
                .addOnSuccessListener { d ->
                    done(LiveInfo(
                        d.getBoolean("isLive") ?: false,
                        d.getString("title") ?: "",
                        d.getString("schedule") ?: "",
                        d.getString("streamUrl") ?: ""
                    ))
                }
                .addOnFailureListener { done(none) }
        } catch (e: Exception) {
            done(none)
        }
    }

    fun uploadClass(
        context: Context, file: Uri, title: String, teacher: String, free: Boolean,
        onProgress: (Int) -> Unit, done: (ok: Boolean, message: String) -> Unit
    ) {
        val uid = uid(context) ?: return done(false, tr("Please log in again", "कृपया दोबारा लॉगिन करें"))
        val root = storage(context)?.reference ?: return done(false, NOT_CONNECTED)
        val db = db(context) ?: return done(false, NOT_CONNECTED)
        try {
            val ref = root.child("classes/$uid/${System.currentTimeMillis()}")
            ref.putFile(file)
                .addOnProgressListener { t ->
                    if (t.totalByteCount > 0) onProgress((100 * t.bytesTransferred / t.totalByteCount).toInt())
                }
                .addOnSuccessListener {
                    ref.downloadUrl
                        .addOnSuccessListener { url ->
                            val entry = hashMapOf<String, Any>(
                                "title" to title, "teacher" to teacher, "teacherUid" to uid,
                                "url" to url.toString(), "free" to free, "createdAt" to System.currentTimeMillis()
                            )
                            db.collection("classes").add(entry)
                                .addOnSuccessListener { done(true, "") }
                                .addOnFailureListener { done(false, it.localizedMessage ?: "Could not save class") }
                        }
                        .addOnFailureListener { done(false, it.localizedMessage ?: "Could not read upload address") }
                }
                .addOnFailureListener { done(false, it.localizedMessage ?: "Upload failed") }
        } catch (e: Exception) {
            done(false, e.localizedMessage ?: "Upload failed")
        }
    }

    fun fetchTutorials(context: Context, done: (List<Tutorial>) -> Unit) {
        val db = db(context) ?: return done(emptyList())
        try {
            db.collection("tutorials").get()
                .addOnSuccessListener { snap ->
                    done(snap.documents.map { d ->
                        Tutorial(d.id, d.getString("title") ?: "", d.getString("url") ?: "", d.getBoolean("free") ?: false)
                    }.filter { it.title.isNotBlank() && it.url.isNotBlank() })
                }
                .addOnFailureListener { done(emptyList()) }
        } catch (e: Exception) {
            done(emptyList())
        }
    }

    fun saveTutorial(context: Context, tutorial: Tutorial) {
        val db = db(context) ?: return
        runCatching {
            db.collection("tutorials").add(
                hashMapOf<String, Any>(
                    "title" to tutorial.title, "url" to tutorial.url,
                    "free" to tutorial.free, "createdAt" to System.currentTimeMillis()
                )
            )
        }
    }
}
