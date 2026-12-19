package net.blueva.lua.api.service

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.list
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import java.io.File

class FilesApi(private val dataFolder: (Script) -> File) : ApiModule {
    private val files = Namespace("files").apply {
        function("read", "(path: string): string?") { file(it.string(1)).takeIf(File::isFile)?.readText() }
        function("write", "(path: string, content: string)") { write(it, false) }
        function("append", "(path: string, content: string)") { write(it, true) }
        function("exists", "(path: string): boolean") { file(it.string(1)).exists() }
        function("delete", "(path: string): boolean") { file(it.string(1)).delete() }
        function("list", "(path?: string): string[]") { args ->
            val folder = file(args.optString(1) ?: ".")
            folder.listFiles()?.map { if (it.isDirectory) it.name + "/" else it.name }?.sorted().orEmpty()
        }
    }

    private fun root(): File = File(dataFolder(Script.current()), "files")

    /** Paths stay inside the script's own folder. */
    private fun file(path: String): File {
        val root = root().canonicalFile
        val target = File(root, path).canonicalFile
        if (target != root && !target.path.startsWith(root.path + File.separator)) fail("'$path' is outside the script's folder")
        return target
    }

    private fun write(args: Args, append: Boolean) {
        val target = file(args.string(1))
        val content = args.string(2)
        if (content.length > 8_000_000) fail("file is too large")
        target.parentFile.mkdirs()
        if (append) target.appendText(content) else target.writeText(content)
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("files", files.table())
    }
}
