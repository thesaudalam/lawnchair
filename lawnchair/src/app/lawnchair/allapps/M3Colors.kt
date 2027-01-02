package app.lawnchair.allapps

import android.content.Context
import android.graphics.Color
import android.os.Build
import com.android.launcher3.util.Themes

/** Material 3 colors from the wallpaper palette, with the baseline palette before Android 12. */
class M3Colors(private val context: Context) {

    // Light text means the drawer is dark.
    private val dark =
        Color.luminance(Themes.getAttrColor(context, android.R.attr.textColorPrimary)) > 0.5f

    val primary: Int
        get() = if (dark) {
            dynamic(android.R.color.system_accent1_200, 0xFFD0BCFF)
        } else {
            dynamic(android.R.color.system_accent1_600, 0xFF6750A4)
        }

    val onPrimary: Int
        get() = if (dark) {
            dynamic(android.R.color.system_accent1_800, 0xFF381E72)
        } else {
            Color.WHITE
        }

    val container: Int
        get() = if (dark) {
            dynamic(android.R.color.system_neutral2_800, 0xFF2B2930)
        } else {
            dynamic(android.R.color.system_neutral2_100, 0xFFECE6F0)
        }

    val onSurface: Int
        get() = if (dark) {
            dynamic(android.R.color.system_neutral1_100, 0xFFE6E0E9)
        } else {
            dynamic(android.R.color.system_neutral1_900, 0xFF1D1B20)
        }

    private fun dynamic(resource: Int, fallback: Long) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getColor(resource)
    } else {
        fallback.toInt()
    }
}
