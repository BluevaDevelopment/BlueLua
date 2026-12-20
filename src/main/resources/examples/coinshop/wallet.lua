local balances = store.map("coins")
local names = store.map("names")

local wallet = {}

function wallet.balance(player)
  return balances:get(player.uuid, 0)
end

function wallet.add(player, amount)
  names:set(player.uuid, player.name)
  return balances:increment(player.uuid, amount)
end

function wallet.take(player, amount)
  if amount < 0 or wallet.balance(player) < amount then
    return false
  end
  wallet.add(player, -amount)
  return true
end

function wallet.top(limit)
  local result = {}
  for _, entry in ipairs(balances:top(limit)) do
    result[#result + 1] = { name = names:get(entry.key, "?"), coins = entry.value }
  end
  return result
end

return wallet
