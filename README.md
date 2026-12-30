<p align="center">
  <img src=".github/assets/bluelua-logo.png" alt="BlueLua" width="520">
</p>

<p align="center">
  <strong>Lua scripting for Minecraft servers: write, reload, play. No restarts.</strong>
</p>

<p align="center">
  <img alt="Status" src="https://img.shields.io/badge/status-beta-yellow">
  <img alt="Lua" src="https://img.shields.io/badge/Lua-5.5.1-000080?logo=lua&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Java" src="https://img.shields.io/badge/Java-17+-ED8B00?logo=openjdk&logoColor=white">
  <img alt="License" src="https://img.shields.io/badge/license-GPL--3.0-blue">
</p>

## Overview

BlueLua is a free and open source plugin that turns Lua into your server's scripting system. Use single
script files for quick ideas, or project folders that connect to each other for bigger ones.

```lua
on("player.join", function(event)
  event.player:send("<aqua>Welcome, " .. event.player.name .. "!")
end)

command("heal", function(ctx)
  ctx.player:heal()
  ctx:reply("<green>Healed!")
end)
```

It runs on [Luak](https://github.com/BluevaDevelopment/Luak) and
[BlueFoundation](https://github.com/BluevaDevelopment/BlueFoundation).

> BlueLua is in beta. The script API is stable: updates only add to it, so your scripts keep working.

## Commands

`/bluelua`, also available as `/bl` and `/lua`.

## Links

- Download: [blueva.net/store/blue-lua](https://blueva.net/store/blue-lua)
- Documentation: [blueva.net/docs/blue-lua](https://blueva.net/docs/blue-lua)
- Community: [Discord](https://discord.gg/CRFJ32NdcK)

## License

GPL-3.0. See [LICENSE](LICENSE).
