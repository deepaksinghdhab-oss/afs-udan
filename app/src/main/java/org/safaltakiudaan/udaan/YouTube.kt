package org.safaltakiudaan.udaan

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object YouTube {
    private const val APP = "com.google.android.youtube"

    fun isYouTubeLink(url: String): Boolean {
        if (!url.startsWith("http")) return false
        val host = Uri.parse(url).host?.lowercase() ?: return false
        return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
    }

    fun videoId(url: String): String? {
        val uri = Uri.parse(url)
        val host = uri.host?.lowercase() ?: return null
        val query = uri.getQueryParameter("v")
        return when {
            host == "youtu.be" -> uri.lastPathSegment
            query != null -> query
            else -> {
                val parts = uri.pathSegments
                if (parts.size >= 2 && parts[0] in setOf("shorts", "embed", "live")) parts[1] else null
            }
        }
    }

    /** Opens the YouTube app first, then any other app or browser that can show the link. */
    fun open(context: Context, url: String, title: String) {
        val web = Uri.parse(url)
        val id = videoId(url)
        val attempts = mutableListOf<Intent>()
        if (id != null) attempts += Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$id")).setPackage(APP)
        attempts += Intent(Intent.ACTION_VIEW, web).setPackage(APP)
        attempts += Intent(Intent.ACTION_VIEW, web)

        context.toast(tr("Opening $title in YouTube", "$title को YouTube में खोल रहे हैं"))
        for (intent in attempts) {
            try {
                context.startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                continue
            }
        }
        context.toast(tr("No app can open this link", "इस लिंक को खोलने वाला कोई ऐप नहीं है"))
    }
}
