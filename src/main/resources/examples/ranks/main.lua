local coins = use("coinshop")
local settings = config.load()
local levels = store.map("levels")

local function level(player)
  return levels:get(player.uuid, 0)
end

command("rank", { description = "Shows your rank", players_only = true }, function(ctx)
  local current = settings.ranks[level(ctx.player)]
  local upcoming = settings.ranks[level(ctx.player) + 1]
  ctx:reply("<gray>Rank: " .. (current and current.name or "<white>none"))
  if upcoming then
    ctx:reply("<gray>Next: " .. upcoming.name .. " <gray>for <gold>" .. upcoming.price .. " coins<gray>, use /rankup")
  end
end)

command("rankup", { description = "Buys the next rank", players_only = true }, function(ctx)
  local upcoming = settings.ranks[level(ctx.player) + 1]
  if not upcoming then
    return ctx:fail("<red>You already have the highest rank.")
  end
  if not coins.take(ctx.player, upcoming.price) then
    return ctx:fail("<red>You need " .. upcoming.price .. " coins.")
  end
  levels:set(ctx.player.uuid, level(ctx.player) + 1)
  ctx:reply("<green>You are now " .. upcoming.name .. "<green>.")
end)

on("player.chat", function(event)
  local current = settings.ranks[level(event.player)]
  if current then
    event.format = "<dark_gray>[" .. current.name .. "<dark_gray>] <white>{name}<gray>: <white>{message}"
  end
end)
