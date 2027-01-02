package app.lawnchair

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.General
import app.lawnchair.ui.preferences.navigation.HomeScreenGrid
import com.android.launcher3.Insettable
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.statemanager.StateManager

/** Full screen frame that handles the system bar insets itself. */
private class Overlay(context: Context) :
    FrameLayout(context),
    Insettable {
    override fun setInsets(insets: Rect) = Unit
}

/** "Done" button and round actions shown while the home screen is in edit mode. */
class EditModeBar(private val launcher: LawnchairLauncher) : StateManager.StateListener<LauncherState> {

    private var views = emptyList<View>()

    override fun onStateTransitionStart(toState: LauncherState) {
        if (toState == LauncherState.EDIT_MODE) show() else hide()
    }

    override fun onStateTransitionComplete(finalState: LauncherState) {
        if (finalState == LauncherState.EDIT_MODE) show() else hide()
    }

    private fun dp(value: Int) = (value * launcher.resources.displayMetrics.density).toInt()

    private fun round(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun show() {
        launcher.hotseat.visibility = View.INVISIBLE
        if (views.isNotEmpty()) return
        val insets = launcher.deviceProfile.insets

        val done = TextView(launcher).apply {
            text = "Done"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = round(0x44FFFFFF, 20)
            setOnClickListener { launcher.stateManager.goToState(LauncherState.NORMAL) }
        }
        val doneParams = FrameLayout.LayoutParams(dp(64), dp(36), Gravity.TOP or Gravity.END)
        doneParams.topMargin = insets.top + dp(8)
        doneParams.rightMargin = dp(20)

        val bar = LinearLayout(launcher).apply { orientation = LinearLayout.HORIZONTAL }
        addAction(bar, R.drawable.ic_wallpaper, "Wallpapers") {
            runCatching { launcher.startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) }
        }
        addAction(bar, android.R.drawable.ic_menu_gallery, "Icons") {
            launcher.startActivity(PreferenceActivity.createIntent(launcher, General))
        }
        addAction(bar, R.drawable.ic_widget, "Widgets") { launcher.openWidgetPicker() }
        addAction(bar, R.drawable.ic_apps, "Layout") {
            launcher.startActivity(PreferenceActivity.createIntent(launcher, HomeScreenGrid))
        }
        addAction(bar, R.drawable.ic_setting, "More") {
            launcher.startActivity(Intent(launcher, PreferenceActivity::class.java))
        }
        val scroller = HorizontalScrollView(launcher).apply {
            isHorizontalScrollBarEnabled = false
            addView(bar)
        }
        val barParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        )
        barParams.bottomMargin = insets.bottom + dp(24)

        // The drag layer drops gravity, so position both inside our own full screen frame.
        val overlay = Overlay(launcher)
        overlay.addView(done, doneParams)
        overlay.addView(scroller, barParams)
        // Without an explicit size the drag layer wraps the frame, which puts the bar at the top.
        launcher.dragLayer.addView(
            overlay,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        views = listOf(overlay)
        overlay.alpha = 0f
        overlay.animate().alpha(1f).setDuration(300).start()
    }

    private fun addAction(bar: LinearLayout, iconRes: Int, label: String, onClick: () -> Unit) {
        val icon = ImageView(launcher).apply {
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            setPadding(dp(17), dp(17), dp(17), dp(17))
            background = round(0x44FFFFFF, 30)
        }
        val title = TextView(launcher).apply {
            text = label
            textSize = 12f
            maxLines = 1
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }
        val column = LinearLayout(launcher).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setOnClickListener { onClick() }
        }
        column.addView(icon, LinearLayout.LayoutParams(dp(56), dp(56)))
        column.addView(title)
        bar.addView(column, LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun hide() {
        if (views.isEmpty()) return
        views.forEach { view ->
            view.animate().alpha(0f).setDuration(200)
                .withEndAction { launcher.dragLayer.removeView(view) }
                .start()
        }
        views = emptyList()
        launcher.hotseat.visibility = View.VISIBLE
    }
}
