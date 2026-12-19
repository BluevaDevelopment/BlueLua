--! api 1
-- Edit this file and run /bl reload welcome. No restart needed.

on("player.join", function(event)
    event.player:send("<gradient:#19c9ec:#023cff>Welcome, " .. event.player.name .. "!")
end)

command("hello", { description = "Says hello" }, function(ctx)
    ctx:reply("<green>Hello from Lua!")
end)
