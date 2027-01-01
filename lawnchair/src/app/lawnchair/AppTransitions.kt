package app.lawnchair

import android.app.ActivityOptions
import android.content.Context
import android.view.View
import android.view.animation.PathInterpolator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.preferences.components.controls.PreferenceCategory
import com.android.launcher3.R

private const val PREFS_NAME = "app_transitions"
private const val KEY_STYLE = "open_style"

const val KEY_CLOSE = "close_anim"
const val KEY_UNLOCK = "unlock_anim"

private val styles = listOf("Zoom", "Reveal", "Fade", "Slide", "Off")

private fun transitionPrefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

private fun currentStyle(context: Context): String = transitionPrefs(context).getString(KEY_STYLE, null) ?: "Zoom"

fun makeAppTransition(
    source: View,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
): ActivityOptions {
    val context = source.context
    return when (currentStyle(context)) {
        "Reveal" -> ActivityOptions.makeClipRevealAnimation(source, x, y, width, height)
        "Fade" -> ActivityOptions.makeCustomAnimation(context, android.R.anim.fade_in, android.R.anim.fade_out)
        "Slide" -> ActivityOptions.makeCustomAnimation(context, android.R.anim.slide_in_left, android.R.anim.slide_out_right)
        "Off" -> ActivityOptions.makeCustomAnimation(context, 0, 0)
        else -> ActivityOptions.makeScaleUpAnimation(source, x, y, width, height)
    }
}

fun isTransitionOn(context: Context, key: String): Boolean = transitionPrefs(context).getBoolean(key, true)

/** Zooms and fades the home screen back into place. */
fun animateHome(view: View, fromScale: Float) {
    view.animate().cancel()
    view.scaleX = fromScale
    view.scaleY = fromScale
    view.alpha = 0f
    view.animate()
        .scaleX(1f)
        .scaleY(1f)
        .alpha(1f)
        .setDuration(350)
        .setInterpolator(PathInterpolator(0.05f, 0.7f, 0.1f, 1f))
        .start()
}

@Composable
private fun TransitionSwitch(label: String, key: String) {
    val context = LocalContext.current
    var checked by remember { mutableStateOf(isTransitionOn(context, key)) }
    val toggle = {
        checked = !checked
        transitionPrefs(context).edit().putBoolean(key, checked).apply()
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = toggle)
            .padding(vertical = 4.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { toggle() })
    }
}

@Composable
fun AppTransitionsCategory() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(currentStyle(context)) }
    var showDialog by remember { mutableStateOf(false) }

    PreferenceCategory(
        label = "App transitions",
        description = "Open, close and unlock animations",
        iconResource = R.drawable.ic_quickstep,
        onNavigate = { showDialog = true },
        isSelected = false,
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("App transitions") },
            text = {
                Column {
                    styles.forEach { style ->
                        val choose = {
                            selected = style
                            transitionPrefs(context).edit().putString(KEY_STYLE, style).apply()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = choose)
                                .padding(vertical = 4.dp),
                        ) {
                            RadioButton(selected = style == selected, onClick = choose)
                            Text(style)
                        }
                    }
                    TransitionSwitch("Close animation", KEY_CLOSE)
                    TransitionSwitch("Unlock animation", KEY_UNLOCK)
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}
