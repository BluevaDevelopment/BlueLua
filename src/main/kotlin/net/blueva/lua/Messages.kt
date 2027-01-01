package net.blueva.lua

/** Everything a server owner or player reads from the plugin itself. */
object Messages {
    var noPermission = "<red>You do not have permission to do that."
    var playersOnly = "<red>Only players can use this command."
    var cooldown = "<red>Wait {remaining} before using this again."
    var commandError = "<red>Something went wrong while running this command."
    const val PREFIX = "<gradient:#19c9ec:#023cff><bold>BlueLua</bold></gradient> <dark_gray>»</dark_gray> "

    fun usage(usage: String) = "<red>Usage: <white>/" + usage
    fun badArgument(name: String, reason: String) = "<red>Invalid <white>$name</white>: $reason."

    const val helpDescription = "Shows this help"

    const val statusDescription = "Runtime overview"

    const val listDescription = "Lists scripts and projects"

    const val infoDescription = "Details of one script"

    const val reloadDescription = "Reloads scripts"

    const val enableDescription = "Enables a disabled script"

    const val disableDescription = "Unloads a script and keeps it off"

    const val checkDescription = "Finds errors without running"

    const val runDescription = "Runs a line of Lua"

    const val newDescription = "Creates a script from a template"

    const val errorsDescription = "Recent script errors"

    const val profileDescription = "Where script time goes"

    const val watchDescription = "Reloads files as you save them"

    const val commandList = "Commands"

    const val scriptList = "Scripts"

    const val recentErrors = "Recent errors"

    const val profileTitle = "Time by entry point since load"

    const val noScripts = "<gray>There are no scripts yet. Try <white>/bl new hello"

    const val unknownScript = "<red>There is no script with that name."

    const val configReloaded = "<green>Settings reloaded."

    const val noProblems = "<green>No problems found."

    const val problemsFound = "<red>Problems found"

    const val warningsFound = "<yellow>Worth a look"

    fun unknownGlobal(where: String, name: String) = "$where: unknown global '$name'"

    fun undeclaredUse(where: String, name: String) =
        "$where: '$name' is not in depends or optional of project.yml"

    const val badName = "<red>Names may only use a-z, 0-9, _ and -."

    const val nameTaken = "<red>That name is already taken."

    const val noErrors = "<green>No errors recorded."

    const val nothingMeasured = "<gray>Nothing measured yet."

    fun unknownSubcommand(label: String) = "<red>Unknown subcommand. Try <white>/$label help</white>."

    fun version(version: String, api: Int) = "Version <white>$version</white>, API level <white>$api"

    fun counts(loaded: Int, failed: Int, disabled: Int) =
        "<gray>Loaded: <white>$loaded</white>, failed: <white>$failed</white>, disabled: <white>$disabled"

    fun registrations(count: Int) = "<gray>Registrations: <white>$count"

    fun scriptTime(total: String, perTick: String) =
        "<gray>Time spent in scripts: <white>$total</white>, last 5s: <white>$perTick</white> per tick"

    fun memory(used: Long, max: Long) = "<gray>Server memory: <white>$used</white> of <white>$max</white> MB"

    fun watching(enabled: Boolean) = "<gray>File watching: <white>" + if (enabled) "on" else "off"

    const val stateDisabled = "<gray>disabled"

    const val stateFailed = "<red>failed"

    const val stateLoaded = "<green>loaded"

    const val projectTag = " <dark_gray>project"

    fun isDisabled(name: String) = "<white>$name</white> is disabled."

    fun failed(name: String, reason: String) = "<white>$name</white> failed: <red>$reason"

    fun kind(project: Boolean, api: Int) =
        "<gray>Kind: <white>${if (project) "project" else "script"}</white>, API <white>$api"

    fun usageOf(registrations: Int, time: String) = "<gray>Registrations: <white>$registrations</white>, time: <white>$time"

    fun needs(names: String) = "<gray>Needs: <white>$names"

    fun entry(title: String, value: String) = "<gray>$title: <white>$value"

    fun usedBy(names: String) = "<gray>Used by: <white>$names"

    fun lastReload(reason: String) = "<gray>Last reload failed: <red>$reason"

    fun reloadedAll(count: Int, time: String) = "<green>Reloaded $count in $time."

    fun reloaded(name: String) = "Reloaded $name."

    fun enabled(name: String) = "Enabled $name."

    fun disabled(name: String) = "Disabled $name."

    fun stillDepending(names: String) = "<yellow>Still loaded and depending on it: $names"

    fun created(name: String) = "Created and loaded $name."

    fun watchingNow(enabled: Boolean) = "<green>File watching is now ${if (enabled) "on" else "off"}."

    fun noScript(name: String) = "there is no script '$name'"

    const val removed = "removed, its files are gone"

    fun scriptDisabled(name: String) = "'$name' is disabled"

    fun keptPrevious(problem: String) = "$problem (the previous version is still running)"

    fun alreadyDisabled(name: String) = "'$name' is already disabled"

    fun notDisabled(name: String) = "'$name' is not disabled"

    fun loaded(count: Int) = "Loaded $count scripts"

    fun failedCount(count: Int) = ", $count failed (see /bl errors)"

    fun fileReloaded(name: String) = "Reloaded $name"

    fun unsupportedEvent(script: String, event: String) =
        "[$script] '$event' is not supported on this server and will never fire"

    fun commandTaken(script: String, name: String) = "[$script] /$name belongs to another plugin, use /bluelua:$name"

    fun updateAvailable(current: String, latest: String) =
        "There is a new plugin update available. Your version: $current, latest version: $latest"

    fun updateFailed(reason: String) = "Error checking for updates: $reason"
}
