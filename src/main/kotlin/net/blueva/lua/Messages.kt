package net.blueva.lua

/** Everything a server owner or player reads from the plugin itself. */
object Messages {
    fun noScript(name: String) = "there is no script '$name'"

    const val removed = "removed, its files are gone"

    fun scriptDisabled(name: String) = "'$name' is disabled"

    fun keptPrevious(problem: String) = "$problem (the previous version is still running)"

    fun alreadyDisabled(name: String) = "'$name' is already disabled"

    fun notDisabled(name: String) = "'$name' is not disabled"

    fun unsupportedEvent(script: String, event: String) =
        "[$script] '$event' is not supported on this server and will never fire"
}
