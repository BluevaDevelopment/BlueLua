local settings = require("settings")
local wallet = require("wallet")

-- Placed blocks are marked so they cannot be mined for coins over and over.
on("block.place", { priority = "monitor" }, function(event)
  if settings.rewards[event.block.type] then
    event.block.data:set("placed", true)
  end
end)

on("block.break", { priority = "monitor" }, function(event)
  local coins = settings.rewards[event.block.type]
  if not coins then
    return
  end
  if event.block.data:get("placed") then
    event.block.data:delete("placed")
    return
  end
  if event.player.gamemode ~= "creative" then
    wallet.add(event.player, coins)
    event.player:actionbar("<gold>+" .. coins .. " coins")
  end
end)
