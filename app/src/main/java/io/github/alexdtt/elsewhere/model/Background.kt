package io.github.alexdtt.elsewhere.model

import androidx.compose.ui.graphics.ImageBitmap

/** The picture behind the home screen, and a small blurred copy for frosted panels. */
class Background(val photo: ImageBitmap, val blurred: ImageBitmap, val isCustom: Boolean)
