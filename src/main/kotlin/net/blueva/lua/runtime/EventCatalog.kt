package net.blueva.lua.runtime

/** What subscribing needs to know about a server event. */
class EventInfo(
    val cancellable: Boolean,
    val filters: Map<String, (Any) -> String?> = emptyMap(),
    val world: ((Any) -> String?)? = null,
    val permitted: ((Any, String) -> Boolean)? = null,
)

interface EventCatalog {
    fun info(name: String): EventInfo?

    /** Known names that this server cannot provide. */
    fun unsupported(name: String): Boolean

    /** Lets the catalogue reject filter values that can never match. */
    fun validate(filter: String, value: String): Boolean = true

    object Empty : EventCatalog {
        override fun info(name: String): EventInfo? = null
        override fun unsupported(name: String): Boolean = false
    }
}
