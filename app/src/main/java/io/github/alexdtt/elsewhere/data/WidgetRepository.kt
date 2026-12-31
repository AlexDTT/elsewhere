package io.github.alexdtt.elsewhere.data

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.SizeF
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ScrollView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.children
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.TileSize
import io.github.alexdtt.elsewhere.model.WidgetKind
import kotlin.math.min

/** Shows widgets through Android's own widget system. Their apps fill them, and this launcher only gives them a place. */
class WidgetRepository(private val context: Context) : WidgetSource {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = Host(context)
    private val views = HashMap<Int, View>()
    private val density = context.resources.displayMetrics.density

    /** Only the user's own apps, because a rule for a work app can't be told apart from the one for its widget. */
    override fun load(): List<WidgetKind> = works {
        manager.getInstalledProvidersForProfile(Process.myUserHandle())
            .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
            .filter { it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0 }
            .map { WidgetKind(it.provider.flattenToString(), it.loadLabel(context.packageManager).orEmpty(), it.suggestedSize()) }
    }.orEmpty()

    private fun AppWidgetProviderInfo.suggestedSize() = when {
        minWidth > SQUARE_DP * density -> TileSize.WIDE
        minHeight > SQUARE_DP * density -> TileSize.TALL
        else -> TileSize.SMALL
    }

    override fun preview(kind: WidgetKind): ImageBitmap? = works {
        val picture = manager.getInstalledProvidersForPackage(kind.packageName, Process.myUserHandle())
            .find { it.provider.flattenToString() == kind.provider }
            ?.loadPreviewImage(context, 0)?.takeIf { it.intrinsicWidth > 0 && it.intrinsicHeight > 0 } ?: return@works null
        val scale = min(1f, PREVIEW_DP * density / maxOf(picture.intrinsicWidth, picture.intrinsicHeight))
        picture.toBitmap((picture.intrinsicWidth * scale).toInt().coerceAtLeast(1), (picture.intrinsicHeight * scale).toInt().coerceAtLeast(1))
            .asImageBitmap()
    }

    override fun allocate() = host.allocateAppWidgetId()

    override fun bind(widget: HomeWidget) = works {
        manager.bindAppWidgetIdIfAllowed(widget.number, ComponentName.unflattenFromString(widget.provider))
    } == true

    override fun isReady(widget: HomeWidget) =
        works { manager.getAppWidgetInfo(widget.number) }?.provider?.flattenToString() == widget.provider

    override fun needsSetup(widget: HomeWidget): Boolean {
        val info = works { manager.getAppWidgetInfo(widget.number) } ?: return false
        val isOptional = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        return info.configure != null && !isOptional
    }

    override fun numbers() = works { host.appWidgetIds.toList() }.orEmpty()

    override fun delete(number: Int) {
        views -= number
        host.deleteAppWidgetId(number)
    }

    /** Android's own question, whether this launcher may show the widget. */
    fun question(widget: HomeWidget): Intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget.number)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, ComponentName.unflattenFromString(widget.provider))

    /** Opens the screen where the widget's app asks what to show. Its answer goes to [activity]. */
    fun openSetup(activity: Activity, widget: HomeWidget, request: Int) =
        works { host.startAppWidgetConfigureActivityForResult(activity, widget.number, 0, request, null) } != null

    /** Widgets only update while the launcher is on screen. */
    fun listen(on: Boolean) {
        works { if (on) host.startListening() else host.stopListening() }
    }

    /** Each widget is only drawn from nothing once. Search comes and goes too often for that. */
    fun view(context: Context, number: Int): View {
        val known = views[number]?.also { (it.parent as? ViewGroup)?.removeView(it) }
        return known ?: works { host.createView(context, number, manager.getAppWidgetInfo(number)) }?.also { views[number] = it } ?: View(context)
    }

    /** The views belong to one activity, so they go with it. */
    fun forgetViews() = views.clear()

    /** The widget system runs in other apps, so anything can fail at any time. */
    private fun <T> works(action: () -> T?): T? = try {
        action()
    } catch (_: RuntimeException) {
        null
    }

    private class Host(context: Context) : AppWidgetHost(context, HOST) {
        override fun onCreateView(context: Context, number: Int, info: AppWidgetProviderInfo?): AppWidgetHostView = WidgetView(context)
    }

    private companion object {
        const val HOST = 1
        const val PREVIEW_DP = 120

        /** Anything larger needs two squares. */
        const val SQUARE_DP = 200
    }
}

/** Tells the widget how large it is, and lets the lists in it scroll. */
private class WidgetView(context: Context) : AppWidgetHostView(context) {
    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO // Its place on the home screen already says its name.
    }

    override fun setAppWidget(number: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(number, info)
        setPadding(0, 0, 0, 0) // The home screen has its own.
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width == 0 || height == 0 || appWidgetInfo == null) return
        val density = resources.displayMetrics.density
        val size = SizeF(width / density, height / density)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) updateAppWidgetSize(Bundle(), listOf(size))
        else {
            @Suppress("DEPRECATION")
            updateAppWidgetSize(null, size.width.toInt(), size.height.toInt(), size.width.toInt(), size.height.toInt())
        }
    }

    /** Otherwise swiping through a list would open search. */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && scrollsAt(event.rawX.toInt(), event.rawY.toInt())) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        return super.onInterceptTouchEvent(event)
    }

    private fun View.scrollsAt(x: Int, y: Int): Boolean {
        val place = IntArray(2).also(::getLocationOnScreen)
        if (!isShown || !Rect(place[0], place[1], place[0] + width, place[1] + height).contains(x, y)) return false
        val scrolls = (this is AbsListView || this is ScrollView) && (canScrollVertically(1) || canScrollVertically(-1))
        return scrolls || this is ViewGroup && children.any { it.scrollsAt(x, y) }
    }
}
