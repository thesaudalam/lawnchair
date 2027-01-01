package app.lawnchair

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.lawnchair.ui.preferences.components.controls.PreferenceCategory
import com.android.launcher3.BubbleTextView
import com.android.launcher3.R
import kotlin.math.sin

private const val PREFS_NAME = "app_transitions"
private const val KEY_STYLE = "open_style"

const val KEY_CLOSE = "close_anim"
const val KEY_UNLOCK = "unlock_anim"

private val styles = listOf("Splash", "Zoom", "Reveal", "Fade", "Slide", "Off")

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
        "Splash", "Fade" -> ActivityOptions.makeCustomAnimation(context, android.R.anim.fade_in, android.R.anim.fade_out)
        "Slide" -> ActivityOptions.makeCustomAnimation(context, android.R.anim.slide_in_left, android.R.anim.slide_out_right)
        "Off" -> ActivityOptions.makeCustomAnimation(context, 0, 0)
        else -> ActivityOptions.makeScaleUpAnimation(source, x, y, width, height)
    }
}

fun isTransitionOn(context: Context, key: String): Boolean = transitionPrefs(context).getBoolean(key, true)

private fun number(context: Context, key: String, default: Int) = transitionPrefs(context).getInt(key, default)

/** Zooms and fades the home screen back into place. */
fun animateHome(view: View, key: String) {
    val context = view.context
    val from = number(context, "${key}_scale", if (key == KEY_UNLOCK) 85 else 92) / 100f
    view.animate().cancel()
    view.scaleX = from
    view.scaleY = from
    view.alpha = 0f
    view.animate()
        .scaleX(1f)
        .scaleY(1f)
        .alpha(1f)
        .setDuration(number(context, "${key}_length", 350).toLong())
        .setInterpolator(PathInterpolator(0.05f, 0.7f, 0.1f, 1f))
        .start()
}

/**
 * Grows a colored card out of the tapped icon, then calls [launch].
 * Returns false if the Splash style is not selected.
 */
fun playSplash(source: View, root: ViewGroup, launch: () -> Unit): Boolean {
    val context = source.context
    if (currentStyle(context) != "Splash" || source !is BubbleTextView) return false
    val icon = source.icon ?: return false
    if (root.width == 0) return false

    val size = icon.bounds.width()
    val location = IntArray(2)
    val rootLocation = IntArray(2)
    source.getLocationInWindow(location)
    root.getLocationInWindow(rootLocation)
    val left = (location[0] - rootLocation[0] + (source.width - size) / 2).toFloat()
    val top = (location[1] - rootLocation[1] + source.paddingTop).toFloat()

    val color = when (transitionPrefs(context).getString("color", "Black")) {
        "White" -> Color.WHITE
        "App icon" -> iconColor(icon)
        else -> Color.BLACK
    }
    val background = GradientDrawable().apply { setColor(color) }
    val card = View(context).apply { this.background = background }
    val image = ImageView(context).apply { setImageDrawable(icon.constantState?.newDrawable()) }
    root.addView(card, ViewGroup.LayoutParams(root.width, root.height))
    root.addView(image, ViewGroup.LayoutParams(size, size))
    card.pivotX = 0f
    card.pivotY = 0f

    val bounce = number(context, "bounce", 0) / 100f
    val smooth = number(context, "smooth", 50) / 100f
    val handoff = maxOf(number(context, "handoff", 40) / 100f * root.width / size, 1f)
    val curve = PathInterpolator(0.2f + 0.2f * smooth, 0f, 0.2f * (1 - smooth), 1f)

    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = number(context, "open_length", 350).toLong()
        interpolator = LinearInterpolator()
        addUpdateListener {
            val time = it.animatedFraction
            val t = curve.getInterpolation(time)
            val swing = bounce * 0.15f * sin(time * Math.PI).toFloat() * t
            val startX = size.toFloat() / root.width
            val startY = size.toFloat() / root.height
            card.scaleX = startX + (1 - startX) * t
            card.scaleY = startY + (1 - startY) * t
            card.translationX = left * (1 - t) - left * swing
            card.translationY = top * (1 - t) + (root.height / 2 - top) * swing
            background.cornerRadius = size * (1 - t)
            val scale = 1 + (handoff - 1) * t
            image.scaleX = scale
            image.scaleY = scale
            image.translationX = left + (root.width / 2 - size / 2 - left) * t
            image.translationY = top + (root.height / 2 - size / 2 - top) * t
            image.alpha = 1 - t
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                launch()
                root.postDelayed({
                    root.removeView(card)
                    root.removeView(image)
                }, 600)
            }
        })
        start()
    }
    return true
}

private fun iconColor(icon: Drawable): Int {
    val copy = icon.constantState?.newDrawable() ?: return Color.BLACK
    val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    copy.setBounds(0, 0, 16, 16)
    copy.draw(Canvas(bitmap))
    val pixel = Bitmap.createScaledBitmap(bitmap, 1, 1, true).getPixel(0, 0)
    return Color.rgb(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
}

@Composable
private fun TransitionSwitch(label: String, key: String) {
    val context = LocalContext.current
    var checked by remember(key) { mutableStateOf(isTransitionOn(context, key)) }
    val toggle = {
        checked = !checked
        transitionPrefs(context).edit().putBoolean(key, checked).apply()
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = toggle).padding(vertical = 8.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { toggle() })
    }
}

@Composable
private fun TransitionSlider(label: String, key: String, default: Int, range: IntRange, unit: String) {
    val context = LocalContext.current
    var value by remember(key) { mutableStateOf(number(context, key, default).toFloat()) }
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row {
            Text(label, modifier = Modifier.weight(1f))
            Text("${value.toInt()}$unit")
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { transitionPrefs(context).edit().putInt(key, value.toInt()).apply() },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

/** A small phone that replays the saved settings of the selected tab when tapped. */
@Composable
private fun ColumnScope.TransitionPreview(tab: Int, style: String, color: String?) {
    val context = LocalContext.current
    val progress = remember { Animatable(1f) }
    var replay by remember { mutableIntStateOf(0) }
    val prefix = listOf("open", "close", "unlock")[tab]

    LaunchedEffect(tab, style, color, replay) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(number(context, if (tab == 0) "open_length" else "${prefix}_anim_length", 350), easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(8.dp)
            .size(width = 110.dp, height = 220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ComposeColor.DarkGray)
            .clickable { replay++ },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val time = progress.value
                    val smooth = number(context, "smooth", 50) / 100f
                    val easing = CubicBezierEasing(0.2f + 0.2f * smooth, 0f, 0.2f * (1 - smooth), 1f)
                    val t = easing.transform(time)
                    if (tab == 0) {
                        val swing = number(context, "bounce", 0) / 100f * 0.15f * sin(time * Math.PI).toFloat() * t
                        val plain = style == "Fade" || style == "Slide" || style == "Off"
                        val scale = if (plain) 1f else 0.15f + 0.85f * t
                        scaleX = scale
                        scaleY = scale
                        translationY = if (plain) 0f else size.height * (0.35f * (1 - t) - 0.35f * swing)
                        if (style == "Slide") translationX = -size.width * (1 - t)
                        if (style == "Fade") alpha = t
                    } else if (isTransitionOn(context, prefix + "_anim")) {
                        val from = number(context, "${prefix}_anim_scale", if (tab == 2) 85 else 92) / 100f
                        scaleX = from + (1 - from) * t
                        scaleY = from + (1 - from) * t
                        alpha = t
                    }
                }
                .background(
                    when {
                        tab != 0 -> ComposeColor.Gray
                        style == "Splash" && color == "Black" -> ComposeColor.Black
                        style == "Splash" && color == "White" -> ComposeColor.White
                        else -> ComposeColor.Gray
                    },
                ),
        )
        Text("Tap to play", color = ComposeColor.LightGray)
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
        var tab by remember { mutableIntStateOf(0) }
        var color by remember {
            mutableStateOf(transitionPrefs(context).getString("color", "Black"))
        }
        Dialog(
            onDismissRequest = { showDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.safeDrawingPadding()) {
                    TextButton(onClick = { showDialog = false }) { Text("Back") }
                    TabRow(selectedTabIndex = tab) {
                        listOf("Opening", "Closing", "Unlock").forEachIndexed { index, title ->
                            Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                        }
                    }
                    TransitionPreview(tab, selected, color)
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        when (tab) {
                            0 -> {
                                styles.forEach { style ->
                                    Choice(style, style == selected) {
                                        selected = style
                                        transitionPrefs(context).edit().putString(KEY_STYLE, style).apply()
                                    }
                                }
                                if (selected == "Splash") {
                                    Text("Color", modifier = Modifier.padding(top = 16.dp))
                                    listOf("Black", "White", "App icon").forEach { name ->
                                        Choice(name, name == color) {
                                            color = name
                                            transitionPrefs(context).edit().putString("color", name).apply()
                                        }
                                    }
                                    TransitionSlider("Length", "open_length", 350, 150..1500, " ms")
                                    TransitionSlider("Bounce", "bounce", 0, 0..100, "%")
                                    TransitionSlider("Smoothness", "smooth", 50, 0..100, "%")
                                    TransitionSlider("Icon handoff", "handoff", 40, 10..100, "%")
                                }
                            }

                            else -> {
                                val key = if (tab == 1) KEY_CLOSE else KEY_UNLOCK
                                TransitionSwitch("Animation", key)
                                TransitionSlider("Length", "${key}_length", 350, 150..1500, " ms")
                                TransitionSlider("Start size", "${key}_scale", if (tab == 1) 92 else 85, 50..100, "%")
                            }
                        }
                    }
                }
            }
        }
    }
}
