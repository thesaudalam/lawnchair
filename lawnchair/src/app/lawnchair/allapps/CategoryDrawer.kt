package app.lawnchair.allapps

import android.app.Dialog
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.lawnchair.LawnchairLauncher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.util.categorizeAppsWithSystemAndGoogle
import com.android.launcher3.model.data.AppInfo

/** Full screen "Categories" view of the app drawer. */
class CategoryDrawer(private val launcher: LawnchairLauncher) {

    private val dialog = Dialog(launcher, android.R.style.Theme_Material_NoActionBar)
    private val content = LinearLayout(launcher).apply { orientation = LinearLayout.VERTICAL }

    fun show() {
        val scroll = ScrollView(launcher).apply {
            fitsSystemWindows = true
            addView(content)
        }
        dialog.setContentView(scroll)
        dialog.window?.setBackgroundDrawable(ColorDrawable(0xF2141218.toInt()))
        showCategories()
        dialog.show()
    }

    private fun dp(value: Int) = (value * launcher.resources.displayMetrics.density).toInt()

    private fun card() = GradientDrawable().apply {
        setColor(0x22FFFFFF)
        cornerRadius = dp(24).toFloat()
    }

    private fun categories(): Map<String, List<AppInfo>> {
        val hidden = PreferenceManager2.getInstance(launcher).hiddenApps.firstCached()
        val apps = launcher.appsView.appsStore.apps
            .filter { it.toComponentKey().toString() !in hidden }
        return categorizeAppsWithSystemAndGoogle(apps, launcher).filterValues { it.isNotEmpty() }
    }

    private fun showCategories() {
        content.removeAllViews()
        content.addView(header("‹  All apps", "Categories") { dialog.dismiss() })
        val grid = GridLayout(launcher).apply { columnCount = 2 }
        val cardWidth = (launcher.resources.displayMetrics.widthPixels - dp(48)) / 2
        categories().forEach { (name, apps) ->
            val sorted = apps.sortedBy { it.title.toString().lowercase() }
            val params = GridLayout.LayoutParams().apply {
                width = cardWidth
                setMargins(dp(8), dp(8), dp(8), dp(4))
            }
            grid.addView(categoryCard(name, sorted, cardWidth), params)
        }
        grid.setPadding(dp(8), 0, dp(8), dp(24))
        content.addView(grid)
    }

    private fun categoryCard(name: String, apps: List<AppInfo>, size: Int): View {
        val cell = (size - dp(24)) / 2
        val icons = GridLayout(launcher).apply {
            columnCount = 2
            background = card()
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val large = if (apps.size > 4) 3 else apps.size
        apps.take(large).forEach { app ->
            icons.addView(icon(app, dp(8)) { launch(app) }, cell, cell)
        }
        if (apps.size > 4) {
            // The fourth cell previews the rest and opens the whole category.
            val more = GridLayout(launcher).apply {
                columnCount = 2
                setOnClickListener { showCategory(name, apps) }
            }
            apps.drop(3).take(4).forEach { app ->
                more.addView(icon(app, dp(3), null), cell / 2, cell / 2)
            }
            icons.addView(more, cell, cell)
        }
        val title = TextView(launcher).apply {
            text = name
            textSize = 13f
            maxLines = 1
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, dp(6))
            setOnClickListener { showCategory(name, apps) }
        }
        return LinearLayout(launcher).apply {
            orientation = LinearLayout.VERTICAL
            addView(icons, ViewGroup.LayoutParams.MATCH_PARENT, size)
            addView(title, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun showCategory(name: String, apps: List<AppInfo>) {
        content.removeAllViews()
        content.addView(header("‹  Categories", name) { showCategories() })
        val grid = GridLayout(launcher).apply { columnCount = 4 }
        val width = (launcher.resources.displayMetrics.widthPixels - dp(16)) / 4
        apps.forEach { app ->
            val label = TextView(launcher).apply {
                text = app.title
                textSize = 12f
                maxLines = 1
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            }
            val column = LinearLayout(launcher).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(10), dp(4), dp(10))
                setOnClickListener { launch(app) }
                addView(icon(app, 0, null), dp(54), dp(54))
                addView(label)
            }
            grid.addView(column, width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        grid.setPadding(dp(8), 0, dp(8), dp(24))
        content.addView(grid)
    }

    private fun header(back: String, title: String, onBack: () -> Unit): View {
        val backView = TextView(launcher).apply {
            text = back
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setOnClickListener { onBack() }
        }
        val titleView = TextView(launcher).apply {
            text = title
            textSize = 24f
            setTextColor(Color.WHITE)
            setPadding(dp(16), 0, dp(16), dp(8))
        }
        return LinearLayout(launcher).apply {
            orientation = LinearLayout.VERTICAL
            addView(backView)
            addView(titleView)
        }
    }

    private fun icon(app: AppInfo, padding: Int, onClick: (() -> Unit)?) = ImageView(launcher).apply {
        setImageDrawable(app.newIcon(launcher))
        setPadding(padding, padding, padding, padding)
        contentDescription = app.title
        if (onClick != null) setOnClickListener { onClick() } else isClickable = false
    }

    private fun launch(app: AppInfo) {
        val component = app.targetComponent ?: return
        dialog.dismiss()
        runCatching {
            launcher.getSystemService(LauncherApps::class.java)
                .startMainActivity(component, app.user, null, null)
        }
    }
}
