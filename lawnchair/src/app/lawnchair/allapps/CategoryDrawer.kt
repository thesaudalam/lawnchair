package app.lawnchair.allapps

import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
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

/** "Categories" page shown inside the app drawer, under the tabs. */
class CategoryDrawer(private val launcher: LawnchairLauncher) {

    companion object {
        const val PAGE_TAG = "drawer_categories"
    }

    private val colors = M3Colors(launcher)
    private val content = LinearLayout(launcher).apply { orientation = LinearLayout.VERTICAL }

    val view = ScrollView(launcher).apply {
        // Looked up by the drawer so that scrolling this page doesn't close it.
        tag = PAGE_TAG
        isVerticalScrollBarEnabled = false
        addView(content)
    }

    fun refresh() {
        showCategories()
        view.scrollTo(0, 0)
    }

    private fun dp(value: Int) = (value * launcher.resources.displayMetrics.density).toInt()

    private fun card() = GradientDrawable().apply {
        setColor(this@CategoryDrawer.colors.container)
        cornerRadius = dp(24).toFloat()
    }

    private fun categories(): Map<String, List<AppInfo>> {
        return categorizeAppsWithSystemAndGoogle(visibleApps(), launcher)
            .filterValues { it.isNotEmpty() }
    }

    private fun showCategories() {
        content.removeAllViews()
        recentlyInstalled()?.let { content.addView(it) }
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
            setTextColor(colors.onSurface)
            setPadding(0, dp(6), 0, dp(6))
            setOnClickListener { showCategory(name, apps) }
        }
        return LinearLayout(launcher).apply {
            orientation = LinearLayout.VERTICAL
            addView(icons, ViewGroup.LayoutParams.MATCH_PARENT, size)
            addView(title, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun recentlyInstalled(): View? {
        val packages = launcher.packageManager
        val recent = visibleApps()
            .filter { it.appInfoFlags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .sortedByDescending { app ->
                val name = app.targetPackage.orEmpty()
                runCatching { packages.getPackageInfo(name, 0).firstInstallTime }.getOrDefault(0L)
            }
            .take(4)
        if (recent.isEmpty()) return null
        val width = launcher.resources.displayMetrics.widthPixels - dp(32)
        val row = LinearLayout(launcher).apply {
            background = card()
            setPadding(dp(8), dp(14), dp(8), dp(14))
        }
        recent.forEach { app ->
            val icon = icon(app, 0) { launch(app) }
            row.addView(icon, LinearLayout.LayoutParams(0, dp(54), 1f))
        }
        val title = TextView(launcher).apply {
            text = "Recently installed"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(colors.onSurface)
            setPadding(0, dp(6), 0, dp(6))
        }
        return LinearLayout(launcher).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(row, width, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(title, width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun visibleApps(): List<AppInfo> {
        val hidden = PreferenceManager2.getInstance(launcher).hiddenApps.firstCached()
        return launcher.appsView.appsStore.apps
            .filter { it.toComponentKey().toString() !in hidden }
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
                setTextColor(colors.onSurface)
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
            setTextColor(colors.primary)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setOnClickListener { onBack() }
        }
        val titleView = TextView(launcher).apply {
            text = title
            textSize = 24f
            setTextColor(colors.onSurface)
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
        runCatching {
            launcher.getSystemService(LauncherApps::class.java)
                .startMainActivity(component, app.user, null, null)
        }
    }
}
