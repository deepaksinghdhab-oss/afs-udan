package org.safaltakiudaan.udaan

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {
    lateinit var speech: SpeechEngine
        private set

    private lateinit var nav: BottomNavigationView
    private lateinit var prefs: AppPrefs
    private var shownHindi = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = APP_NAME
        prefs = AppPrefs(this)
        shownHindi = Lang.hindi
        speech = SpeechRouter(applicationContext, prefs)
        buildLayout()

        if (savedInstanceState == null) {
            addFragments()
            val opened = routeIncoming(intent)
            if (!opened && !prefs.onboardingDone && !prefs.hideWelcome) showOnboarding(this)
        }
    }

    override fun onResume() {
        super.onResume()
        if (shownHindi != Lang.hindi) {
            shownHindi = Lang.hindi
            recreate()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeIncoming(intent)
    }

    override fun onDestroy() {
        speech.shutdown()
        super.onDestroy()
    }

    fun showTab(itemId: Int) {
        nav.selectedItemId = itemId
    }

    fun openLive() {
        showTab(R.id.nav_classes)
        classes()?.selectLive()
    }

    fun openTutorials() {
        showTab(R.id.nav_classes)
        classes()?.selectTutorials()
    }

    fun resumeLast(item: AudioItem) {
        showTab(R.id.nav_classes)
        classes()?.playRecorded(item)
    }

    private fun classes() = supportFragmentManager.findFragmentByTag(TAG_CLASSES) as? ClassesFragment

    private fun buildLayout() {
        val container = FrameLayout(this).apply { id = R.id.container }
        nav = BottomNavigationView(this).apply {
            id = R.id.bottom_nav
            inflateMenu(R.menu.bottom_nav)
            menu.findItem(R.id.nav_home)?.title = tr("Home", "होम")
            menu.findItem(R.id.nav_document)?.title = tr("Document", "दस्तावेज़")
            menu.findItem(R.id.nav_classes)?.title = tr("Classes", "कक्षाएँ")
            setOnItemSelectedListener { item ->
                show(
                    when (item.itemId) {
                        R.id.nav_document -> TAG_DOCUMENT
                        R.id.nav_classes -> TAG_CLASSES
                        else -> TAG_HOME
                    }
                )
                true
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(container, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        })
    }

    private fun addFragments() {
        val document = DocumentFragment()
        val classes = ClassesFragment()
        supportFragmentManager.beginTransaction()
            .add(R.id.container, HomeFragment(), TAG_HOME)
            .add(R.id.container, document, TAG_DOCUMENT)
            .add(R.id.container, classes, TAG_CLASSES)
            .hide(document)
            .hide(classes)
            .commitNow()
    }

    private fun show(tag: String) {
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()
        for (name in listOf(TAG_HOME, TAG_DOCUMENT, TAG_CLASSES)) {
            val fragment = fm.findFragmentByTag(name) ?: continue
            if (name == tag) tx.show(fragment) else tx.hide(fragment)
        }
        tx.commitNow()
    }

    private fun routeIncoming(intent: Intent?): Boolean {
        if (intent == null) return false
        val document = supportFragmentManager.findFragmentByTag(TAG_DOCUMENT) as? DocumentFragment ?: return false
        if (!document.openIncoming(intent)) return false
        showTab(R.id.nav_document)
        return true
    }

    companion object {
        private const val TAG_HOME = "home"
        private const val TAG_DOCUMENT = "document"
        private const val TAG_CLASSES = "classes"
    }
}
