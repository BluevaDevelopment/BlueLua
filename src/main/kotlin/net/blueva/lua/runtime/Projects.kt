package net.blueva.lua.runtime

import org.bukkit.configuration.file.YamlConfiguration
import java.io.File

class LoadError(message: String) : RuntimeException(message)

class Unit_(val name: String, val project: Boolean, val source: File, val meta: Meta)

object Projects {
    private val namePattern = Regex("[a-z0-9_-]{1,48}")
    private val keys = setOf("api", "version", "description", "main", "depends", "optional")
    private val apiLine = Regex("^--!\\s*api\\s+(\\d+)")
    const val API_LEVEL = 1

    fun validName(name: String): Boolean = namePattern.matches(name)

    fun meta(project: File): Meta {
        val file = File(project, "project.yml")
        if (!file.isFile) return Meta()
        val yaml = YamlConfiguration()
        try {
            yaml.load(file)
        } catch (error: Exception) {
            throw LoadError("project.yml is not valid YAML: ${error.message?.lineSequence()?.firstOrNull()}")
        }
        val unknown = yaml.getKeys(false) - keys
        if (unknown.isNotEmpty()) throw LoadError("unknown key in project.yml: ${unknown.joinToString()}")
        return Meta(
            api = yaml.getInt("api", 1),
            version = yaml.getString("version", "")!!,
            description = yaml.getString("description", "")!!,
            main = yaml.getString("main", "main.lua")!!,
            depends = yaml.getStringList("depends"),
            optional = yaml.getStringList("optional"),
        )
    }

    fun looseMeta(file: File): Meta {
        val first = file.useLines { it.firstOrNull() } ?: ""
        return Meta(api = apiLine.find(first)?.groupValues?.get(1)?.toInt() ?: 1)
    }

    /** Everything on disk, with the reason for those that cannot be loaded. */
    fun discover(scripts: File, projects: File): Pair<Map<String, Unit_>, Map<String, String>> {
        val found = sortedMapOf<String, Unit_>()
        val broken = sortedMapOf<String, String>()
        fun add(name: String, project: Boolean, source: File, meta: () -> Meta) {
            if (name.startsWith("-")) return
            when {
                !validName(name) -> broken[name] = "names may only use a-z, 0-9, _ and -"
                name in found || name in broken -> {
                    found.remove(name)
                    broken[name] = "a script and a project share this name"
                }
                else -> try {
                    val data = meta()
                    if (data.api != API_LEVEL) throw LoadError("API level ${data.api} is not supported by this version")
                    found[name] = Unit_(name, project, source, data)
                } catch (error: LoadError) {
                    broken[name] = error.message!!
                }
            }
        }
        projects.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }?.forEach { folder ->
            add(folder.name, true, folder) { meta(folder) }
        }
        scripts.listFiles()?.filter { it.isFile && it.name.endsWith(".lua") }?.sortedBy { it.name }?.forEach { file ->
            add(file.name.removeSuffix(".lua"), false, file) { looseMeta(file) }
        }
        return found to broken
    }

    /** Dependencies first, then alphabetical. Names in a cycle are reported instead. */
    fun order(units: Map<String, Unit_>): Pair<List<Unit_>, Map<String, String>> {
        val ordered = ArrayList<Unit_>()
        val failed = HashMap<String, String>()
        val visiting = LinkedHashSet<String>()
        val done = HashSet<String>()
        fun visit(name: String) {
            if (name in done) return
            val unit = units[name] ?: return
            if (name in visiting) {
                val cycle = visiting.dropWhile { it != name }
                for (member in cycle) failed[member] = "dependency cycle: ${(cycle + name).joinToString(" -> ")}"
                return
            }
            visiting.add(name)
            (unit.meta.depends + unit.meta.optional).forEach(::visit)
            visiting.remove(name)
            done.add(name)
            ordered.add(unit)
        }
        units.keys.sorted().forEach(::visit)
        return ordered.filter { it.name !in failed } to failed
    }

    fun luaFiles(unit: Unit_): List<File> = if (unit.project) {
        unit.source.walkTopDown().filter { it.isFile && it.name.endsWith(".lua") }.sortedBy { it.path }.toList()
    } else {
        listOf(unit.source)
    }
}
