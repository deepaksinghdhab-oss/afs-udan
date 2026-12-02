package org.safaltakiudaan.udaan

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

enum class Need { STORAGE, MICROPHONE }

/** Implemented by activities that own a [PermissionGate]. */
interface HasGate {
    val gate: PermissionGate
}

fun Context.findGate(): PermissionGate? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is HasGate) return current.gate
        current = current.baseContext
    }
    return null
}

/**
 * Runs an action only when the permission is granted. Explains why before asking,
 * and sends the user to Settings when Android will no longer show the system prompt.
 */
class PermissionGate(private val activity: AppCompatActivity) {
    private val prefs by lazy { AppPrefs(activity) }
    private var pendingNeed: Need? = null
    private var pendingAction: (() -> Unit)? = null

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onResult()
    }

    private fun permissionsFor(need: Need): Array<String> = when (need) {
        Need.STORAGE ->
            if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
            else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        Need.MICROPHONE -> arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    private fun granted(need: Need): Boolean = permissionsFor(need).all {
        ContextCompat.checkSelfPermission(activity, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun permanentlyDenied(need: Need): Boolean = prefs.asked(need.name) && permissionsFor(need).any {
        ContextCompat.checkSelfPermission(activity, it) != PackageManager.PERMISSION_GRANTED &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
    }

    fun require(need: Need, action: () -> Unit) {
        if (granted(need)) {
            action()
            return
        }
        pendingNeed = need
        pendingAction = action
        if (permanentlyDenied(need)) showSettings(need) else showRationale(need)
    }

    private fun reason(need: Need): String = when (need) {
        Need.STORAGE -> tr(
            "To open documents and audio files, $APP_NAME needs access to your files and audio. Without it, this action is blocked.",
            "दस्तावेज़ और ऑडियो फ़ाइलें खोलने के लिए $APP_NAME को आपकी फ़ाइलों और ऑडियो की अनुमति चाहिए। इसके बिना यह काम रुका रहेगा।"
        )
        Need.MICROPHONE -> tr(
            "To record your voice, $APP_NAME needs microphone access. Without it, recording is blocked.",
            "आवाज़ रिकॉर्ड करने के लिए $APP_NAME को माइक्रोफ़ोन की अनुमति चाहिए। इसके बिना रिकॉर्डिंग रुकी रहेगी।"
        )
    }

    private fun clear() {
        pendingNeed = null
        pendingAction = null
    }

    private fun showRationale(need: Need) {
        AlertDialog.Builder(activity)
            .setTitle(tr("Permission needed", "अनुमति ज़रूरी है"))
            .setMessage(reason(need))
            .setPositiveButton(tr("Allow", "अनुमति दें")) { _, _ ->
                prefs.markAsked(need.name)
                launcher.launch(permissionsFor(need))
            }
            .setNegativeButton(tr("Not now", "अभी नहीं")) { _, _ -> clear() }
            .setOnCancelListener { clear() }
            .show()
    }

    private fun showDenied(need: Need) {
        AlertDialog.Builder(activity)
            .setTitle(tr("Permission denied", "अनुमति नहीं मिली"))
            .setMessage(
                tr(
                    "Permission was denied, so this action is blocked. You can try again.",
                    "अनुमति नहीं मिली, इसलिए यह काम रुका हुआ है। आप दोबारा कोशिश कर सकते हैं।"
                )
            )
            .setPositiveButton(tr("Try again", "दोबारा कोशिश करें")) { _, _ ->
                val action = pendingAction
                if (action != null) require(need, action)
            }
            .setNegativeButton(tr("Close", "बंद करें")) { _, _ -> clear() }
            .setOnCancelListener { clear() }
            .show()
    }

    private fun showSettings(need: Need) {
        AlertDialog.Builder(activity)
            .setTitle(tr("Permission turned off", "अनुमति बंद है"))
            .setMessage(
                tr(
                    "${reason(need)} Open Settings, choose Permissions, allow it, then come back and try again.",
                    "${reason(need)} सेटिंग्स खोलें, अनुमतियाँ चुनें, इसे चालू करें, फिर वापस आकर दोबारा कोशिश करें।"
                )
            )
            .setPositiveButton(tr("Open Settings", "सेटिंग्स खोलें")) { _, _ ->
                clear()
                try {
                    activity.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))
                    )
                } catch (e: Exception) {
                    activity.toast(tr("Could not open Settings", "सेटिंग्स नहीं खुल सकीं"))
                }
            }
            .setNegativeButton(tr("Not now", "अभी नहीं")) { _, _ -> clear() }
            .setOnCancelListener { clear() }
            .show()
    }

    private fun onResult() {
        val need = pendingNeed ?: return
        if (granted(need)) {
            val action = pendingAction
            clear()
            action?.invoke()
        } else if (permanentlyDenied(need)) {
            showSettings(need)
        } else {
            showDenied(need)
        }
    }
}
