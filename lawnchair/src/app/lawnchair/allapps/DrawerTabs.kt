package app.lawnchair.allapps

import android.annotation.SuppressLint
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
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.statemanager.StateManager

/** "All | Categories" pill on top of the app drawer and an A-Z column on its right. */
class DrawerTabs(
    private val launcher: LawnchairLauncher,
    private val appsView: ActivityAllAppsContainerView<*>,
) {

    private val colors = M3Colors(launcher)
    private val tabs = LinearLayout(launcher)
    private val letters = LinearLayout(launcher).apply { orientation = LinearLayout.VERTICAL }
    private var shownLetters = emptyList<String>()
    private val categories = CategoryDrawer(launcher)
    private var showingCategories = false
    private var shown = true
    private val allTab = tab("All") { select(false) }
    private val categoriesTab = tab("Categories") { select(true) }

    init {
        tabs.background = pill(colors.container)
        tabs.setPadding(dp(3), dp(3), dp(3), dp(3))
        tabs.addView(allTab, dp(84), dp(34))
        tabs.addView(categoriesTab, dp(110), dp(34))
        appsView.addView(categories.view, RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))
        // The drawer always reopens on "All".
        launcher.stateManager.addStateListener(
            object : StateManager.StateListener<LauncherState> {
                override fun onStateTransitionComplete(finalState: LauncherState) {
                    if (finalState == LauncherState.NORMAL) select(false)
                }
            },
        )
        select(false)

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
        shown = visible
        update()
    }

    fun showCategories() = select(true)

    private fun select(showCategories: Boolean) {
        showingCategories = showCategories
        if (showCategories) categories.refresh() else scrollTo(0)
        style(allTab, !showCategories)
        style(categoriesTab, showCategories)
        update()
        place()
    }

    private fun style(tab: TextView, selected: Boolean) {
        tab.setTextColor(if (selected) colors.onPrimary else colors.onSurface)
        tab.background = if (selected) pill(colors.primary) else null
    }

    private fun update() {
        val page = shown && showingCategories
        tabs.visibility = if (shown) View.VISIBLE else View.GONE
        categories.view.visibility = if (page) View.VISIBLE else View.GONE
        letters.visibility = if (shown && !showingCategories) View.VISIBLE else View.GONE
        appsView.activeRecyclerView?.visibility = if (page) View.INVISIBLE else View.VISIBLE
    }

    private fun dp(value: Int) = (value * launcher.resources.displayMetrics.density).toInt()

    private fun pill(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(22).toFloat()
    }

    private fun tab(label: String, onClick: () -> Unit) = TextView(launcher).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
    }

    private fun place() {
        val list = appsView.activeRecyclerView ?: return
        if (!list.isAttachedToWindow || list.height == 0) return
        val bounds = Rect(0, 0, list.width, list.height)
        appsView.offsetDescendantRectToMyCoords(list, bounds)
        tabs.translationY = (bounds.top + list.paddingTop - dp(64)).toFloat()
        letters.translationY = (bounds.top + list.paddingTop + dp(16)).toFloat()
        appsView.findViewById<View>(R.id.fast_scroller)?.visibility = View.INVISIBLE
        val page = categories.view
        page.translationY = (bounds.top + list.paddingTop - dp(8)).toFloat()
        val pageHeight = bounds.height() - list.paddingTop - list.paddingBottom + dp(8)
        if (pageHeight > 0 && page.layoutParams.height != pageHeight) {
            page.layoutParams = page.layoutParams.apply { height = pageHeight }
        }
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
                setTextColor(colors.onSurface)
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
