local wallet = require("wallet")

command("coins", {
  description = "Shows your coins",
  sub = {
    top = {
      run = function(ctx)
        ctx:reply("<gold>Richest players")
        for place, entry in ipairs(wallet.top(5)) do
          ctx:reply("<gray>" .. place .. ". <white>" .. entry.name .. " <gold>" .. entry.coins)
        end
      end,
    },
    give = {
      permission = "coinshop.admin",
      args = { { "player", "player" }, { "amount", "integer", min = 1 } },
      run = function(ctx)
        wallet.add(ctx.args.player, ctx.args.amount)
        ctx:reply("<green>Gave " .. ctx.args.amount .. " coins to " .. ctx.args.player.name .. ".")
      end,
    },
  },
}, function(ctx)
  if not ctx.player then
    return ctx:fail("<red>The console has no coins. Try /coins top.")
  end
  ctx:reply("<gray>You have <gold>" .. wallet.balance(ctx.player) .. " coins<gray>.")
end)
