package net.blueva.lua.api.ui

import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Keys
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.strings
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Registration
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.inventory.FurnaceRecipe
import org.bukkit.inventory.Recipe
import org.bukkit.inventory.ShapedRecipe
import org.bukkit.inventory.ShapelessRecipe

class RecipesApi : ApiModule {
    private val namespace = Namespace("recipes").apply {
        function("shaped", "(id: string, options: { result: Item|string, shape: string[], ingredients: table })") { shaped(it) }
        function("shapeless", "(id: string, options: { result: Item|string, ingredients: string[] })") { shapeless(it) }
        function("smelting", "(id: string, options: { result: Item|string, input: string, xp?: number, duration?: duration })") {
            smelting(it)
        }
        function("remove", "(id: string): boolean") { args ->
            val registration = Script.current().attachments.remove("recipe:" + args.string(1)) as? Registration
            registration?.remove()
            registration != null
        }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("recipes", namespace.table())
    }

    private fun key(args: Args): Pair<String, NamespacedKey> {
        val id = args.string(1)
        if (!id.matches(Regex("[a-z0-9_-]{1,48}"))) args.invalid(1, "use a-z, 0-9, _ and -")
        return id to NamespacedKey("bluelua", "${Script.current().name}/$id")
    }

    private fun result(value: LuaValue) = Items.item(Args(value, "recipe result"), 1)

    private fun add(id: String, key: NamespacedKey, recipe: Recipe) {
        val script = Script.current()
        (script.attachments.remove("recipe:$id") as? Registration)?.remove()
        script.attachments["recipe:$id"] = script.register(
            {
                Bukkit.removeRecipe(key)
                Bukkit.addRecipe(recipe)
            },
            { Bukkit.removeRecipe(key) },
        )
    }

    private fun shaped(args: Args) {
        val (id, key) = key(args)
        val options = Options(args.table(2), "recipes.shaped", setOf("result", "shape", "ingredients"))
        val recipe = ShapedRecipe(key, result(options.value("result")))
        val shape = options.strings("shape") ?: fail("a shaped recipe needs a shape")
        if (shape.isEmpty() || shape.size > 3 || shape.any { it.isEmpty() || it.length > 3 }) fail("a shape is up to 3 rows of up to 3")
        recipe.shape(*shape.toTypedArray())
        val ingredients = options.table("ingredients") ?: fail("a shaped recipe needs ingredients")
        for ((symbol, material) in ingredients.entries()) {
            val char = symbol.tojstring().singleOrNull() ?: fail("ingredient keys are single characters")
            recipe.setIngredient(char, Keys.material(material.tojstring()))
        }
        add(id, key, recipe)
    }

    private fun shapeless(args: Args) {
        val (id, key) = key(args)
        val options = Options(args.table(2), "recipes.shapeless", setOf("result", "ingredients"))
        val recipe = ShapelessRecipe(key, result(options.value("result")))
        val ingredients = options.strings("ingredients") ?: fail("a shapeless recipe needs ingredients")
        if (ingredients.isEmpty() || ingredients.size > 9) fail("a recipe takes 1 to 9 ingredients")
        ingredients.forEach { recipe.addIngredient(Keys.material(it)) }
        add(id, key, recipe)
    }

    private fun smelting(args: Args) {
        val (id, key) = key(args)
        val options = Options(args.table(2), "recipes.smelting", setOf("result", "input", "xp", "duration"))
        val recipe = FurnaceRecipe(
            key,
            result(options.value("result")),
            Keys.material(options.string("input") ?: fail("a smelting recipe needs an input")),
            options.number("xp", 0.0).toFloat(),
            (options.duration("duration", 10.0) * 20).toInt().coerceAtLeast(1),
        )
        add(id, key, recipe)
    }
}
