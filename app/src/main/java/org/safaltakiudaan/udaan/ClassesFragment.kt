package org.safaltakiudaan.udaan

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.google.android.material.tabs.TabLayout

class ClassesFragment : Fragment() {
    private var recorded: RecordedSection? = null
    private var tabs: TabLayout? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val rec = RecordedSection(ctx)
        val live = LiveSection(ctx).apply { visibility = View.GONE }
        val tutorials = TutorialsSection(ctx).apply { visibility = View.GONE }
        rec.onStarted = { live.stop(); tutorials.pausePlayback() }
        live.onStarted = { rec.pausePlayback(); tutorials.pausePlayback() }
        tutorials.onStarted = { live.stop(); rec.pausePlayback() }

        val tabLayout = TabLayout(ctx)
        tabLayout.addTab(tabLayout.newTab().setText(tr("Recorded", "रिकॉर्डेड")).setContentDescription(tr("Recorded classes tab", "रिकॉर्डेड कक्षाएँ टैब")))
        tabLayout.addTab(tabLayout.newTab().setText(tr("Live", "लाइव")).setContentDescription(tr("Live audio class tab", "लाइव ऑडियो कक्षा टैब")))
        tabLayout.addTab(tabLayout.newTab().setText(tr("Tutorials", "ट्यूटोरियल")).setContentDescription(tr("Tutorials tab", "ट्यूटोरियल टैब")))
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                val position = tab?.position ?: 0
                rec.visibility = if (position == 0) View.VISIBLE else View.GONE
                live.visibility = if (position == 1) View.VISIBLE else View.GONE
                tutorials.visibility = if (position == 2) View.VISIBLE else View.GONE
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        recorded = rec
        tabs = tabLayout
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(ctx.heading(tr("Classes", "कक्षाएँ")))
            addView(tabLayout)
            addView(rec, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(live, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(tutorials, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
    }

    fun playRecorded(item: AudioItem) {
        tabs?.getTabAt(0)?.select()
        recorded?.open(item)
    }

    fun selectLive() {
        tabs?.getTabAt(1)?.select()
    }

    fun selectTutorials() {
        tabs?.getTabAt(2)?.select()
    }

    override fun onStop() {
        super.onStop()
        recorded?.saveProgress()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        recorded = null
        tabs = null
    }
}
