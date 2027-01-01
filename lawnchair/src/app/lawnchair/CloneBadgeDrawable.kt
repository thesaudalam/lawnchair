package app.lawnchair

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.annotation.Keep

/**
 * Profile badge made of two upright outlines, orange and yellow.
 * Tints are ignored so that both colors stay.
 */
@Keep
class CloneBadgeDrawable : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.7f
    }

    override fun draw(canvas: Canvas) {
        val save = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
        paint.color = Color.rgb(240, 90, 40)
        canvas.drawRoundRect(5.5f, 6.5f, 10.5f, 17.5f, 1f, 1f, paint)
        paint.color = Color.rgb(255, 170, 40)
        canvas.drawRoundRect(13.5f, 6.5f, 18.5f, 17.5f, 1f, 1f, paint)
        canvas.restoreToCount(save)
    }

    override fun setTintList(tint: ColorStateList?) = Unit

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
