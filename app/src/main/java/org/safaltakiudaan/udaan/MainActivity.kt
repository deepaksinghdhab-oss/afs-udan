package org.safaltakiudaan.udaan

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity(), HasGate {
    override val gate = PermissionGate(this)

    lateinit var speech: SpeechEngine
        private set

    private lateinit var nav: BottomNavigationView
    private lateinit var prefs: AppPrefs
    private lateinit var drawer: DrawerLayout
    private lateinit var drawerItems: LinearLayout
    private var shownHindi = false

    private val closeDrawerOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            drawer.closeDrawer(GravityCompat.START)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = APP_NAME
        prefs = AppPrefs(this)
        shownHindi = Lang.hindi
        speech = SpeechRouter(applicationContext, prefs)
        onBackPressedDispatcher.addCallback(this, closeDrawerOnBack)
        buildLayout()
        fillDrawer()
        Cloud.refreshAccount(this) {
            if (!isFinishing && !isDestroyed) fillDrawer()
        }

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
            return
        }
        fillDrawer()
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

        val hamburger = iconButton(R.drawable.ic_menu, tr("Open navigation drawer", "नेविगेशन ड्रॉअर खोलें")) {
            drawer.openDrawer(GravityCompat.START)
        }
        val appTitle = TextView(this).apply {
            text = APP_NAME
            textSize = 20f
            ViewCompat.setAccessibilityHeading(this, true)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(hamburger)
            addView(appTitle)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar)
            addView(container, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }

        drawerItems = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(24))
        }
        val background = TypedValue()
        theme.resolveAttribute(android.R.attr.colorBackground, background, true)
        val panel = ScrollView(this).apply {
            setBackgroundColor(background.data)
            addView(drawerItems)
        }
        ViewCompat.setAccessibilityPaneTitle(panel, tr("Navigation drawer", "नेविगेशन ड्रॉअर"))

        drawer = DrawerLayout(this).apply {
            addView(content, DrawerLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(panel, DrawerLayout.LayoutParams(dp(300), MATCH_PARENT, Gravity.START))
            addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
                override fun onDrawerOpened(drawerView: View) {
                    closeDrawerOnBack.isEnabled = true
                }

                override fun onDrawerClosed(drawerView: View) {
                    closeDrawerOnBack.isEnabled = false
                }
            })
        }
        setContentView(drawer)
    }

    private fun fillDrawer() {
        drawerItems.removeAllViews()
        drawerItems.addView(heading(tr("Menu", "मेनू"), 22f))

        fun item(label: String, action: () -> Unit) {
            drawerItems.addView(bigButton(label) {
                drawer.closeDrawer(GravityCompat.START)
                action()
            })
        }

        item(tr("Home", "होम")) { showTab(R.id.nav_home) }
        item(tr("Document", "दस्तावेज़")) { showTab(R.id.nav_document) }
        item(tr("Recorded classes", "रिकॉर्डेड कक्षाएँ")) { showTab(R.id.nav_classes) }
        item(tr("Live class", "लाइव कक्षा")) { openLive() }
        item(tr("Tutorials", "ट्यूटोरियल")) { openTutorials() }
        if (prefs.role == "teacher" || prefs.isAdmin) {
            item(tr("Teacher dashboard", "शिक्षक डैशबोर्ड")) { startActivity(Intent(this, TeacherActivity::class.java)) }
        }
        if (prefs.isAdmin) {
            item(tr("Admin panel", "एडमिन पैनल")) { startActivity(Intent(this, AdminActivity::class.java)) }
        }
        item(tr("Settings", "सेटिंग्स")) { startActivity(Intent(this, SettingsActivity::class.java)) }
        item(tr("Feedback", "प्रतिक्रिया")) { info("feedback") }
        item(tr("Help", "सहायता")) { info("help") }
        item(tr("About and contact", "परिचय और संपर्क")) { info("about") }
    }

    private fun info(type: String) {
        startActivity(Intent(this, InfoActivity::class.java).putExtra("type", type))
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
