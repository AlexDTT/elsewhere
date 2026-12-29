package io.github.alexdtt.elsewhere.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.net.Uri
import android.util.Size
import android.view.WindowManager
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import io.github.alexdtt.elsewhere.model.Background
import java.io.File
import java.io.IOException
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

/** Keeps the launcher's own copy of the photo, so it needs no access to the gallery. */
class BackgroundStore(private val context: Context) : BackgroundSource {
    private val file = File(context.filesDir, "background.jpg")

    override fun load(): Background {
        // A hardware bitmap lives only in graphics memory. An ordinary one would be kept there and in the app.
        val custom = BitmapFactory.decodeFile(file.path, options { inPreferredConfig = Bitmap.Config.HARDWARE })
        val small = if (custom == null) null else BitmapFactory.decodeFile(file.path, options { inSampleSize = 8 })
        if (custom != null && small != null) return Background(custom.asImageBitmap(), small.blurredCopy().asImageBitmap(), true)
        val drawn = screen().let { builtInBackground(it.width(), it.height()) }
        val blurred = drawn.blurredCopy()
        val photo = drawn.copy(Bitmap.Config.HARDWARE, false)?.also { drawn.recycle() } ?: drawn
        return Background(photo.asImageBitmap(), blurred.asImageBitmap(), isCustom = false)
    }

    private fun options(set: BitmapFactory.Options.() -> Unit) = BitmapFactory.Options().apply(set)

    private fun screen() = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds

    override fun save(uri: Uri): Boolean = try {
        val screen = screen()
        val photo = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scaled = info.size.coveringScreen(screen.width(), screen.height())
            decoder.setTargetSize(scaled.width, scaled.height)
        }
        val cropped = Bitmap.createBitmap(
            photo, (photo.width - screen.width()) / 2, (photo.height - screen.height()) / 2, screen.width(), screen.height(),
        )
        val draft = File(context.filesDir, "background.tmp")
        draft.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) } && draft.renameTo(file)
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    override fun clear() {
        file.delete()
    }

    override fun shareable(): Uri? = try {
        val copy = File(context.cacheDir, "wallpaper/background.jpg")
        copy.parentFile?.mkdirs()
        if (file.exists()) file.copyTo(copy, overwrite = true)
        else copy.outputStream().use { out ->
            val drawn = screen().let { builtInBackground(it.width(), it.height()) }
            drawn.compress(Bitmap.CompressFormat.JPEG, 95, out)
            drawn.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
    } catch (_: IOException) {
        null
    }
}

/** Soft hills at dawn, drawn by the launcher and shown until a photo is chosen. */
private fun builtInBackground(width: Int, height: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    fun gradient(top: Float, bottom: Float, vararg colors: Long) = LinearGradient(
        0f, top * height, 0f, bottom * height, IntArray(colors.size) { colors[it].toInt() }, null, Shader.TileMode.CLAMP,
    )
    paint.shader = gradient(0f, 0.62f, 0xFF2B6CA3, 0xFF6FAFCB, 0xFFF6D3AE)
    canvas.drawPaint(paint)
    // Each hill: height on screen, wave size, wave length, shift, and its top and bottom colours.
    fun hill(level: Float, wave: Float, length: Float, shift: Float, top: Long, bottom: Long) {
        val path = Path().apply {
            moveTo(0f, height.toFloat())
            for (x in 0..width step 4) lineTo(x.toFloat(), height * (level + wave * sin(x / (width * length) + shift)))
            lineTo(width.toFloat(), height * (level + wave * sin(1 / length + shift)))
            lineTo(width.toFloat(), height.toFloat())
            close()
        }
        paint.shader = gradient(level - wave, level + 0.3f, top, bottom)
        canvas.drawPath(path, paint)
    }
    hill(0.52f, 0.035f, 0.24f, 0.4f, 0xFFB9C3C4, 0xFF7FA6B4)
    hill(0.61f, 0.045f, 0.31f, 2.6f, 0xFF7FA9B6, 0xFF3F7890)
    hill(0.72f, 0.040f, 0.27f, 5.0f, 0xFF4A8297, 0xFF1F5069)
    hill(0.84f, 0.045f, 0.36f, 1.2f, 0xFF29617A, 0xFF0F3247)
    return bitmap
}

private fun Size.coveringScreen(screenWidth: Int, screenHeight: Int): Size {
    val scale = max(screenWidth / width.toDouble(), screenHeight / height.toDouble())
    return Size(
        max(screenWidth, ceil(width * scale).toInt()),
        max(screenHeight, ceil(height * scale).toInt()),
    )
}

/** Shrinks the photo and averages neighbouring pixels. Works on every Android version, unlike the built-in blur. */
private fun Bitmap.blurredCopy(): Bitmap {
    val w = 90
    val h = max(1, height * w / width)
    val small = Bitmap.createScaledBitmap(this, w, h, true)
    var pixels = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
    repeat(3) {
        pixels = averaged(pixels, w, h, 1, 0)
        pixels = averaged(pixels, w, h, 0, 1)
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private fun averaged(source: IntArray, w: Int, h: Int, dx: Int, dy: Int, radius: Int = 4) = IntArray(source.size) { i ->
    var r = 0
    var g = 0
    var b = 0
    for (step in -radius..radius) {
        val x = (i % w + dx * step).coerceIn(0, w - 1)
        val y = (i / w + dy * step).coerceIn(0, h - 1)
        val color = source[y * w + x]
        r += color shr 16 and 0xFF
        g += color shr 8 and 0xFF
        b += color and 0xFF
    }
    val n = 2 * radius + 1
    (0xFF shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
}
