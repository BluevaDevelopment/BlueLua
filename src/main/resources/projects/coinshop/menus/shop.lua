local settings = require("settings")
local wallet = require("wallet")

local function buy(player, entry)
  if not wallet.take(player, entry.price) then
    player:send("<red>You need " .. entry.price .. " coins.")
    return
  end
  local left = player:give(entry.item, entry.amount)
  if left > 0 then
    if left < entry.amount then
      player:take(entry.item, entry.amount - left)
    end
    wallet.add(player, entry.price)
    player:send("<red>Your inventory is full.")
    return
  end
  player:send("<green>Bought for " .. entry.price .. " coins.")
end

local menu = menus.create({ title = "Coin shop", rows = 3 })

for index, entry in ipairs(settings.shop) do
  if index > 7 then
    break
  end
  local icon = item(entry.item, { amount = entry.amount, lore = { "<gray>Price: <gold>" .. entry.price .. " coins" } })
  menu:button(10 + index, icon, function(click)
    buy(click.player, entry)
  end)
end

menu:fill(item("gray_stained_glass_pane", { name = " " }))

command("shop", { description = "Opens the coin shop", players_only = true }, function(ctx)
  ctx.player:open(menu)
end)
