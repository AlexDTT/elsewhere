package io.github.alexdtt.elsewhere.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Draws an app icon in the launcher's own shape, instead of the phone's. */
fun renderIcon(icon: Drawable, size: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    fun Drawable.drawInset(inset: Int) {
        setBounds(inset, inset, size - inset, size - inset)
        draw(canvas)
    }
    if (icon is AdaptiveIconDrawable) {
        // Adaptive layers are 1.5 times the visible size, so they overflow by a quarter on each side.
        val overflow = -(size * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
        icon.background?.drawInset(overflow)
        icon.foreground?.drawInset(overflow)
    } else {
        icon.drawInset(0)
        val edge = size / 14
        val sides = listOf(size / 2 to edge, size / 2 to size - 1 - edge, edge to size / 2, size - 1 - edge to size / 2)
            .map { (x, y) -> bitmap.getPixel(x, y) }
        if (sides.all { Color.alpha(it) == 255 }) {
            // An old square icon: fill its missing corners with its own edge colour and let it reach the sides.
            canvas.drawColor(sides[0])
            icon.drawInset(-size / 20)
        } else {
            canvas.drawColor(Color.WHITE)
            icon.drawInset(size / 7)
        }
    }
    // Cutting the shape out here gives smooth edges, which clipping on screen does not.
    canvas.drawPath(iconShape(size), Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
    return bitmap.asImageBitmap()
}

/**
 * Everything outside a superellipse, whose sides curve smoothly into the corners. Being inverted,
 * it can be used to erase the corners.
 */
private fun iconShape(size: Int) = Path().apply {
    fun axis(value: Double) = (size / 2.0 * (1 + sign(value) * abs(value).pow(2.0 / 5))).toFloat()
    val steps = 180
    for (step in 0 until steps) {
        val angle = 2 * PI * step / steps
        if (step == 0) moveTo(axis(cos(angle)), axis(sin(angle))) else lineTo(axis(cos(angle)), axis(sin(angle)))
    }
    close()
    fillType = Path.FillType.INVERSE_WINDING
}
