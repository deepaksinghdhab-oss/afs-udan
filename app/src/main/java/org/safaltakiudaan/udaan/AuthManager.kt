package org.safaltakiudaan.udaan

import android.app.Activity

/**
 * Firebase-Authentication-ready seam. Everything in the UI calls only this object.
 * To enable later: add google-services.json, uncomment the Firebase lines in the Gradle files,
 * and implement signInWithGoogle() with Credential Manager + FirebaseAuth.
 */
object AuthManager {
    const val isConfigured = false

    fun signInWithGoogle(activity: Activity, onResult: (success: Boolean, message: String) -> Unit) {
        if (!isConfigured) {
            onResult(false, "Google Sign-In will work once Firebase is connected. Please use Skip Login, Continue.")
            return
        }
        // TODO: Credential Manager -> GoogleIdTokenCredential -> FirebaseAuth.signInWithCredential(...)
    }
}
