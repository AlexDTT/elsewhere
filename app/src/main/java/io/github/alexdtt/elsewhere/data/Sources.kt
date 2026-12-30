package io.github.alexdtt.elsewhere.data

import android.net.Uri
import io.github.alexdtt.elsewhere.model.AppEntry
import io.github.alexdtt.elsewhere.model.Background
import io.github.alexdtt.elsewhere.model.HomeLayout
import io.github.alexdtt.elsewhere.model.InstalledApps
import io.github.alexdtt.elsewhere.model.OpensToday
import io.github.alexdtt.elsewhere.model.Rules
import io.github.alexdtt.elsewhere.model.SavedSetup
import io.github.alexdtt.elsewhere.model.SearchGroups
import io.github.alexdtt.elsewhere.model.Setup
import io.github.alexdtt.elsewhere.model.Shortcut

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
