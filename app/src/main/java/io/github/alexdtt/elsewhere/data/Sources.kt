package io.github.alexdtt.elsewhere.data

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.HomeLook
import io.github.alexdtt.elsewhere.model.HomeWidget
import io.github.alexdtt.elsewhere.model.InstalledApps
import io.github.alexdtt.elsewhere.model.OpensToday
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SavedSetup
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.Shortcut
import io.github.alexdtt.elsewhere.model.WidgetKind

// What the ViewModel needs from the phone. Tests replace these with simple fakes.

interface AppSource {
    fun load(): InstalledApps

    /** What [app] offers to do right away. Android only tells the current home app. */
    fun shortcuts(app: AppEntry): List<Shortcut>

    /** Calls [onChange] when an app is installed, removed or updated. Returns a function that stops it. */
    fun observe(onChange: () -> Unit): () -> Unit
}

interface LayoutSource {
    fun load(apps: List<AppEntry>): HomeLayout

    /** Known before the apps are, so the clock starts out in its place. */
    fun loadLook(): HomeLook
    fun save(layout: HomeLayout)
}

interface RulesSource {
    fun load(): Rules
    fun save(rules: Rules)
}

interface GroupsSource {
    fun load(): SearchGroups
    fun save(groups: SearchGroups)
}

interface PauseSource {
    fun loadIdeas(): List<String>
    fun saveIdeas(ideas: List<String>)
    fun loadOpens(): OpensToday
    fun saveOpens(opens: OpensToday)
}

interface SetupSource {
    /** Null once the setup is finished. */
    fun load(): Setup?
    fun save(setup: Setup?)
}

/** Widgets that apps offer, and the ones this launcher shows. */
interface WidgetSource {
    fun load(): List<WidgetKind>
    fun preview(kind: WidgetKind): ImageBitmap?

    /** Gets a number for a new widget. It stays empty until [bind]. */
    fun allocate(): Int

    /** Returns false while Android still has to ask the user. */
    fun bind(widget: HomeWidget): Boolean

    /** Whether Android fills it. After restoring a file on another phone, it doesn't yet. */
    fun isReady(widget: HomeWidget): Boolean

    /** Whether its app first asks what to show. */
    fun needsSetup(widget: HomeWidget): Boolean

    /** Every number in use. */
    fun numbers(): List<Int>
    fun delete(number: Int)
}

/** Files are given as the addresses Android uses for them. */
interface BackupSource {
    /** Returns false if the file can't be written. */
    fun write(file: String, saved: SavedSetup): Boolean

    /** Null if the file wasn't saved by this launcher. */
    fun read(file: String): SavedSetup?
}

interface BackgroundSource {
    fun load(): Background

    /** Returns false if the picture can't be read. */
    fun save(uri: Uri): Boolean
    fun clear()

    /** A copy of the background that Android's wallpaper screen can be given, or null if it can't be made. */
    fun shareable(): Uri?
}
