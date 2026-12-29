package app.calm.launcher.data

import android.net.Uri
import app.calm.launcher.model.AppEntry
import app.calm.launcher.model.Background
import app.calm.launcher.model.HomeLayout
import app.calm.launcher.model.InstalledApps
import app.calm.launcher.model.OpensToday
import app.calm.launcher.model.Rules
import app.calm.launcher.model.Setup
import app.calm.launcher.model.Shortcut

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

interface BackgroundSource {
    fun load(): Background

    /** Returns false if the picture can't be read. */
    fun save(uri: Uri): Boolean
    fun clear()
}
