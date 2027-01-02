package app.lawnchair.allapps

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.R
import com.android.launcher3.allapps.ActivityAllAppsContainerView

/** "All | Categories" pill on top of the app drawer and an A-Z column on its right. */
class DrawerTabs(
    private val launcher: LawnchairLauncher,
    private val appsView: ActivityAllAppsContainerView<*>,
) {

    private val tabs = LinearLayout(launcher)
    private val letters = LinearLayout(launcher).apply { orientation = LinearLayout.VERTICAL }
    private var shownLetters = emptyList<String>()

    init {
        tabs.background = pill(0xFF3A373F.toInt())
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3))
        tabs.addView(tab("All", true) { scrollTo(0) }, dp(84), dp(34))
        tabs.addView(tab("Categories", false) { CategoryDrawer(launcher).show() }, dp(110), dp(34))

        val tabParams = RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        tabParams.addRule(RelativeLayout.CENTER_HORIZONTAL)
        appsView.addView(tabs, tabParams)

        val letterParams = RelativeLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT)
        letterParams.addRule(RelativeLayout.ALIGN_PARENT_END)
        appsView.addView(letters, letterParams)
        listenForTouches()

        appsView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> appsView.post { place() } }
    }

    fun setVisible(visible: Boolean) {
        val visibility = if (visible) View.VISIBLE else View.GONE
        tabs.visibility = visibility
        letters.visibility = visibility
    }

    private fun dp(value: Int) = (value * launcher.resources.displayMetrics.density).toInt()

    private fun pill(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(22).toFloat()
    }

    private fun tab(label: String, selected: Boolean, onClick: () -> Unit) = TextView(launcher).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(if (selected) Color.BLACK else Color.WHITE)
        if (selected) background = pill(0xFFE6E1E9.toInt())
        setOnClickListener { onClick() }
    }

    private fun place() {
        val list = appsView.activeRecyclerView ?: return
        if (!list.isAttachedToWindow || list.height == 0) return
        val bounds = Rect(0, 0, list.width, list.height)
        appsView.offsetDescendantRectToMyCoords(list, bounds)
        tabs.translationY = (bounds.top + list.paddingTop - dp(50)).toFloat()
        letters.translationY = (bounds.top + list.paddingTop + dp(16)).toFloat()
        appsView.findViewById<View>(R.id.fast_scroller)?.visibility = View.INVISIBLE
        updateLetters(bounds.height() - list.paddingTop - list.paddingBottom - dp(32))
    }

    private fun updateLetters(space: Int) {
        val names = appsView.personalAppList.fastScrollerSections.map { it.sectionName.toString() }
        if (names == shownLetters || names.isEmpty() || space <= 0) return
        shownLetters = names
        letters.removeAllViews()
        val height = minOf(space / names.size, dp(18))
        names.forEach { name ->
            val letter = TextView(launcher).apply {
                text = name
                textSize = 10f
                gravity = Gravity.CENTER
                includeFontPadding = false
                setTextColor(Color.LTGRAY)
            }
            letters.addView(letter, ViewGroup.LayoutParams.MATCH_PARENT, height)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun listenForTouches() {
        letters.setOnTouchListener { view, event ->
            view.parent.requestDisallowInterceptTouchEvent(true)
            val action = event.actionMasked
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                val sections = appsView.personalAppList.fastScrollerSections
                if (sections.isNotEmpty() && view.height > 0) {
                    val index = (event.y / view.height * sections.size).toInt()
                    scrollTo(sections[index.coerceIn(0, sections.lastIndex)].position)
                }
            }
            true
        }
    }

    private fun scrollTo(position: Int) {
        val manager = appsView.activeRecyclerView?.layoutManager as? LinearLayoutManager
        manager?.scrollToPositionWithOffset(position, 0)
    }
}
