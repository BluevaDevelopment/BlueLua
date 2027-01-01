---@meta
-- BlueLua API level 1. Point the Lua language server at this folder for completion.

---@alias duration number|string seconds, or text such as "10t", "500ms", "5s", "2m"

---@class Block
---@field biome string
---@field data Data
---@field inventory Inventory?
---@field light integer
---@field location Location
---@field sign_lines string[]?
---@field solid boolean
---@field state table
---@field type string
---@field world World
---@field x integer
---@field y integer
---@field z integer
---@field break_naturally fun(self: Block, tool?: Item|string): boolean
---@field drops fun(self: Block, tool?: Item|string): Item[]
---@field relative fun(self: Block, face: string, distance?: integer): Block

---@class BossBar
---@field color string
---@field players Player[]
---@field progress number
---@field text string
---@field visible boolean
---@field add fun(self: BossBar, player: Player)
---@field clear fun(self: BossBar)
---@field remove fun(self: BossBar, player: Player)

---@class Command
---@field remove fun(self: Command)

---@class Console
---@field name string
---@field has_permission fun(self: Console, node: string): boolean
---@field send fun(self: Console, text: string)

---@class Context
---@field args table
---@field label string
---@field player Player?
---@field sender Player|Console
---@field fail fun(self: Context, text?: string)
---@field reply fun(self: Context, text: string)
---@field usage fun(self: Context)

---@class Data
---@field delete fun(self: Data, key: string): boolean
---@field get fun(self: Data, key: string, default?: any): any
---@field increment fun(self: Data, key: string, by?: number): number
---@field set fun(self: Data, key: string, value: any)

---@class Database
---@field close fun(self: Database)
---@field execute fun(self: Database, sql: string, ...: any): integer
---@field query fun(self: Database, sql: string, ...: any): table[]
---@field transaction fun(self: Database, statements: { [1]: string, [integer]: any }[]): integer

---@class Entity
---@field ai boolean
---@field data Data
---@field description string?
---@field equipment table?
---@field fire_ticks integer
---@field glowing boolean
---@field gravity boolean
---@field health number
---@field invisible boolean
---@field invulnerable boolean
---@field location Location
---@field max_health number
---@field name string
---@field name_visible boolean
---@field passengers Entity[]
---@field persistent boolean
---@field silent boolean
---@field skin string|table|nil
---@field target Entity?
---@field type string
---@field uuid string
---@field vehicle Entity?
---@field velocity Vector
---@field world World
---@field attribute fun(self: Entity, name: string, value?: number): number?
---@field clear_effects fun(self: Entity)
---@field damage fun(self: Entity, amount: number, source?: Entity)
---@field display fun(self: Entity, options: { block?: string, item?: Item|string, text?: string, scale?: number|Vector, translation?: Vector, rotation?: Vector, brightness?: integer|table, billboard?: string, interpolation?: duration, teleport_duration?: duration, view_range?: number, background?: string, line_width?: integer, shadowed?: boolean, see_through?: boolean })
---@field effect fun(self: Entity, key: string, duration: duration, options?: table)
---@field eject fun(self: Entity)
---@field equip fun(self: Entity, slot: string, item?: Item|string)
---@field mount fun(self: Entity, vehicle: Entity): boolean
---@field path_to fun(self: Entity, target: Location|Entity, speed?: number): boolean
---@field remove fun(self: Entity)
---@field reset_attribute fun(self: Entity, name: string)
---@field teleport fun(self: Entity, target: Location|Entity): boolean

---@class Hologram
---@field lines string[]
---@field location Location
---@field hide fun(self: Hologram, player: Player)
---@field remove fun(self: Hologram)
---@field show fun(self: Hologram, player: Player)

---@class Inventory
---@field size integer
---@field title string
---@field type string
---@field viewers Player[]
---@field add fun(self: Inventory, item: Item|string, amount?: integer): integer
---@field clear fun(self: Inventory)
---@field contains fun(self: Inventory, item: Item|string, amount?: integer): boolean
---@field count fun(self: Inventory, item: Item|string): integer
---@field first_empty fun(self: Inventory): integer?
---@field get fun(self: Inventory, slot: integer): Item?
---@field items fun(self: Inventory): table<integer, Item>
---@field remove fun(self: Inventory, item: Item|string, amount?: integer): boolean
---@field set fun(self: Inventory, slot: integer, item?: Item|string)

---@class Item
---@field amount integer
---@field damage integer
---@field data table?
---@field enchants table
---@field flags string[]
---@field glint boolean
---@field lore string[]
---@field max_amount integer
---@field max_damage integer
---@field model integer?
---@field name string?
---@field type string
---@field unbreakable boolean
---@field clone fun(self: Item): Item
---@field matches fun(self: Item, other: Item|string): boolean
---@field serialize fun(self: Item): string

---@class LoadedArea
---@field chunks integer
---@field remove fun(self: LoadedArea)

---@class Location
---@field block_x integer
---@field block_y integer
---@field block_z integer
---@field pitch number
---@field world World
---@field x number
---@field y number
---@field yaw number
---@field z number
---@field add fun(self: Location, x: number|Vector, y?: number, z?: number): Location
---@field block fun(self: Location): Block
---@field center fun(self: Location): Location
---@field clone fun(self: Location): Location
---@field direction fun(self: Location): Vector
---@field distance fun(self: Location, other: Location): number
---@field sub fun(self: Location, x: number|Vector, y?: number, z?: number): Location
---@field toward fun(self: Location, other: Location): Vector

---@class Map
---@field clear fun(self: Map)
---@field delete fun(self: Map, key: string): boolean
---@field get fun(self: Map, key: string, default?: any): any
---@field increment fun(self: Map, key: string, by?: number): number
---@field keys fun(self: Map): string[]
---@field set fun(self: Map, key: string, value: any)
---@field size fun(self: Map): integer
---@field top fun(self: Map, limit: integer, ascending?: boolean): { key: string, value: number }[]

---@class Menu
---@field page integer
---@field page_count integer
---@field size integer
---@field title string
---@field border fun(self: Menu, item: Item|string)
---@field button fun(self: Menu, slot: integer, item: Item|string, on_click: function)
---@field clear fun(self: Menu)
---@field close fun(self: Menu)
---@field fill fun(self: Menu, item: Item|string)
---@field item fun(self: Menu, slot: integer, item?: Item|string)
---@field next_page fun(self: Menu)
---@field on_close fun(self: Menu, handler: function)
---@field open fun(self: Menu, player: Player)
---@field paginate fun(self: Menu, slots: integer[], entries: any[], render: function, on_click?: function)
---@field previous_page fun(self: Menu)
---@field update_every fun(self: Menu, interval: duration, render: function)

---@class Npc
---@field glow string?
---@field location Location
---@field name string
---@field equip fun(self: Npc, item?: Item|string)
---@field hide fun(self: Npc, player: Player)
---@field look_at fun(self: Npc, player: Player)
---@field on_click fun(self: Npc, handler: function)
---@field remove fun(self: Npc)
---@field show fun(self: Npc, player: Player)
---@field skin fun(self: Npc, player_name: string|table)

---@class OfflinePlayer
---@field banned boolean
---@field data Data
---@field first_join number
---@field last_seen number
---@field name string?
---@field online boolean
---@field op boolean
---@field player Player?
---@field uuid string
---@field whitelisted boolean
---@field ban fun(self: OfflinePlayer, options?: table)
---@field unban fun(self: OfflinePlayer)

---@class PersistentData
---@field delete fun(self: PersistentData, key: string): boolean
---@field get fun(self: PersistentData, key: string, default?: any): any
---@field increment fun(self: PersistentData, key: string, by?: number): number
---@field set fun(self: PersistentData, key: string, value: any)

---@class Player: Entity
---@field allow_flight boolean
---@field bedrock boolean
---@field client string
---@field compass_target Location
---@field display_name string
---@field ender_chest Inventory
---@field first_join number
---@field fly_speed number
---@field flying boolean
---@field food integer
---@field gamemode string
---@field inventory PlayerInventory
---@field ip string
---@field last_seen number
---@field level integer
---@field locale string
---@field name string
---@field online boolean
---@field op boolean
---@field ping integer
---@field saturation number
---@field sneaking boolean
---@field sprinting boolean
---@field tab_name string
---@field target_block Block?
---@field target_entity Entity?
---@field time integer?
---@field walk_speed number
---@field xp number
---@field actionbar fun(self: Player, text: string)
---@field ban fun(self: Player, options?: { reason?: string, duration?: duration, kick?: boolean })
---@field chat fun(self: Player, message: string)
---@field clear_effect fun(self: Player, key: string)
---@field clear_title fun(self: Player)
---@field close fun(self: Player)
---@field connect fun(self: Player, server: string)
---@field cooldown fun(self: Player, key: string, duration: duration): boolean, number?
---@field dialog fun(self: Player, options: table): boolean
---@field feed fun(self: Player, amount?: integer)
---@field form fun(self: Player, options: table): boolean
---@field give fun(self: Player, item: Item|string, amount?: integer): integer
---@field has fun(self: Player, item: Item|string, amount?: integer): boolean
---@field has_effect fun(self: Player, key: string): boolean
---@field has_permission fun(self: Player, node: string): boolean
---@field heal fun(self: Player, amount?: number)
---@field hide fun(self: Player, player: Player, options?: { listed?: boolean })
---@field kick fun(self: Player, reason?: string)
---@field kill fun(self: Player)
---@field open fun(self: Player, target: Inventory|Menu)
---@field particle fun(self: Player, key: string, location: Location, options?: table)
---@field placeholder fun(self: Player, text: string): string
---@field replace_blocks fun(self: Player, blocks?: table)
---@field run fun(self: Player, command: string): boolean
---@field send fun(self: Player, text: string)
---@field show fun(self: Player, player: Player)
---@field sound fun(self: Player, key: string, options?: table)
---@field stop_sound fun(self: Player, key?: string)
---@field take fun(self: Player, item: Item|string, amount?: integer): boolean
---@field title fun(self: Player, title: string|table, subtitle?: string)

---@class PlayerInventory: Inventory
---@field boots Item?
---@field chestplate Item?
---@field held_slot integer
---@field helmet Item?
---@field leggings Item?
---@field main_hand Item?
---@field off_hand Item?

---@class Region
---@field max Location
---@field min Location
---@field volume integer
---@field world World
---@field contains fun(self: Region, location: Location|Player|Entity): boolean
---@field entities fun(self: Region): Entity[]
---@field fill fun(self: Region, type: string): integer
---@field on_enter fun(self: Region, handler: fun(player: Player))
---@field on_leave fun(self: Region, handler: fun(player: Player))
---@field players fun(self: Region): Player[]

---@class Server
---@field folia boolean
---@field max_players integer
---@field motd string
---@field mspt number
---@field name string
---@field tps number
---@field version string
---@field placeholder fun(self: Server, text: string): string
---@field plugin fun(self: Server, name: string): { name: string, version: string, enabled: boolean }?
---@field run fun(self: Server, command: string, options?: { silent?: boolean }): boolean
---@field shutdown fun(self: Server)
---@field supports fun(self: Server, feature: string): boolean

---@class Sidebar
---@field lines string[]|function
---@field title string
---@field hide fun(self: Sidebar, player: Player)
---@field show fun(self: Sidebar, player: Player)
---@field update fun(self: Sidebar)

---@class Subscription
---@field active boolean
---@field off fun(self: Subscription)

---@class Task
---@field active boolean
---@field runs integer
---@field cancel fun(self: Task)

---@class Vector
---@field x number
---@field y number
---@field z number
---@field clone fun(self: Vector): Vector
---@field cross fun(self: Vector, other: Vector): Vector
---@field dot fun(self: Vector, other: Vector): number
---@field length fun(self: Vector): number
---@field normalize fun(self: Vector): Vector

---@class World
---@field border_center Location
---@field border_size number
---@field difficulty string
---@field environment string
---@field max_height integer
---@field min_height integer
---@field name string
---@field players Player[]
---@field raining boolean
---@field seed integer
---@field spawn_location Location
---@field thundering boolean
---@field time integer
---@field block fun(self: World, x: integer, y: integer, z: integer): Block
---@field drop fun(self: World, item: Item|string, location: Location): Entity
---@field entities fun(self: World, type?: string): Entity[]
---@field explode fun(self: World, location: Location, power: number, options?: { fire?: boolean, blocks?: boolean })
---@field fill fun(self: World, a: Location, b: Location, type: string): integer
---@field keep_loaded fun(self: World, a: Location, b?: Location): LoadedArea
---@field lightning fun(self: World, location: Location, effect_only?: boolean)
---@field nearby fun(self: World, location: Location, radius: number, type?: string): Entity[]
---@field particle fun(self: World, key: string, location: Location, options?: table)
---@field raycast fun(self: World, from: Location, distance: number): { block?: Block, entity?: Entity, position: Location }?
---@field rule fun(self: World, name: string, value?: any): any
---@field save fun(self: World)
---@field sound fun(self: World, key: string, location: Location, options?: table)
---@field spawn fun(self: World, type: string, location: Location, options?: table): Entity

---@class bluelua.bossbars
---@field create fun(text: string, options?: { color?: string, style?: string, progress?: number }): BossBar
bossbars = {}

---@class bluelua.channels
---@field on fun(name: string, handler: fun(player: Player, data: string))
---@field send fun(player: Player, name: string, data: string)
channels = {}

---@class bluelua.config
---@field load fun(defaults?: table): table
---@field save fun(values: table)
config = {}

---@class bluelua.db
---@field open fun(options: { type: string, file?: string, host?: string, port?: integer, database?: string, user?: string, password?: string }): Database
db = {}

---@class bluelua.economy
---@field balance fun(player: Player|OfflinePlayer): number
---@field format fun(amount: number): string
---@field give fun(player: Player|OfflinePlayer, amount: number): boolean
---@field has fun(player: Player|OfflinePlayer, amount: number): boolean
---@field take fun(player: Player|OfflinePlayer, amount: number): boolean
economy = {}

---@class bluelua.events
---@field emit fun(name: string, data?: any): { cancelled: boolean, result: any }
events = {}

---@class bluelua.files
---@field append fun(path: string, content: string)
---@field delete fun(path: string): boolean
---@field exists fun(path: string): boolean
---@field list fun(path?: string): string[]
---@field read fun(path: string): string?
---@field write fun(path: string, content: string)
files = {}

---@class bluelua.holograms
---@field create fun(location: Location, lines: string[]): Hologram
holograms = {}

---@class bluelua.http
---@field get fun(url: string, options?: { headers?: table, timeout?: duration }): { status: integer, body: string, headers: table }
---@field post fun(url: string, options?: { body?: string, headers?: table, timeout?: duration }): { status: integer, body: string, headers: table }
---@field request fun(method: string, url: string, options?: table): { status: integer, body: string, headers: table }
http = {}

---@class bluelua.json
---@field decode fun(text: string): any
---@field encode fun(value: any, pretty?: boolean): string
json = {}

---@class bluelua.log
---@field error fun(message: any)
---@field info fun(message: any)
---@field warn fun(message: any)
log = {}

---@class bluelua.menus
---@field create fun(options: { title?: string, rows?: integer }): Menu
menus = {}

---@class bluelua.npcs
---@field create fun(location: Location, options?: { name?: string, skin?: string|table, look_at_players?: boolean, glow?: string, on_click?: function }): Npc
npcs = {}

---@class bluelua.permissions
---@field add fun(player: Player, node: string): boolean
---@field group_add fun(player: Player, group: string): boolean
---@field group_remove fun(player: Player, group: string): boolean
---@field groups fun(player: Player): string[]
---@field remove fun(player: Player, node: string): boolean
permissions = {}

---@class bluelua.placeholders
---@field register fun(id: string, handler: fun(player: Player?, params: string): string)
placeholders = {}

---@class bluelua.players
---@field all fun(): Player[]
---@field broadcast fun(text: string, permission?: string): integer
---@field by_uuid fun(uuid: string): Player?
---@field count fun(): integer
---@field get fun(name: string): Player?
---@field offline fun(name_or_uuid: string): OfflinePlayer?
---@field random fun(): Player?
players = {}

---@class bluelua.project
---@field loaded fun(name: string): boolean
project = {}

---@class bluelua.recipes
---@field remove fun(id: string): boolean
---@field shaped fun(id: string, options: { result: Item|string, shape: string[], ingredients: table })
---@field shapeless fun(id: string, options: { result: Item|string, ingredients: string[] })
---@field smelting fun(id: string, options: { result: Item|string, input: string, xp?: number, duration?: duration })
recipes = {}

---@class bluelua.sidebars
---@field create fun(options: { title?: string, lines: string[]|function, update_every?: duration }): Sidebar
sidebars = {}

---@class bluelua.store
---@field delete fun(key: string): boolean
---@field flush fun()
---@field get fun(key: string, default?: any): any
---@field increment fun(key: string, by?: number): number
---@field keys fun(): string[]
---@field map fun(name: string): Map
---@field set fun(key: string, value: any)
store = {}

---@class bluelua.tablist
---@field set fun(player: Player, options: { header?: string, footer?: string })
tablist = {}

---@class bluelua.task
---@field after fun(delay: duration, fn: function, ...: any): Task
---@field cron fun(expression: string, fn: function): Task
---@field every fun(interval: duration, options?: table, fn: function): Task
---@field next_tick fun(fn: function, ...: any): Task
---@field spawn fun(fn: function, ...: any): Task
---@field sync fun(subject?: Entity|Location|Block, fn: function, ...: any): Task
task = {}

---@class bluelua.text
---@field duration fun(seconds: duration): string
---@field escape fun(input: string): string
---@field legacy fun(input: string): string
---@field number fun(value: number, decimals?: integer): string
---@field plain fun(input: string): string
text = {}

---@class bluelua.time
---@field date fun(format: string, time?: number): string
---@field millis fun(): integer
---@field now fun(): number
---@field tick fun(): integer
time = {}

---@class bluelua.worlds
---@field all fun(): World[]
---@field create fun(name: string, options?: { environment?: string, type?: string, seed?: integer, generator?: string }): World
---@field get fun(name: string): World?
---@field unload fun(name: string, save?: boolean): boolean
worlds = {}

---@class bluelua.yaml
---@field decode fun(text: string): table
---@field encode fun(value: table): string
yaml = {}

---@type Server
server = nil

---@class bluelua.item
---@field deserialize fun(text: string): Item
---@field head fun(name_or_texture: string): Item
---@overload fun(key: string, options?: table): Item
item = {}

---@class bluelua.script
---@field name string
---@field version string
---@field api integer
script = {}

---@type fun(name: string, spec?: table, handler?: fun(ctx: Context)): Command
command = nil

---@type fun(members: table)
export = nil

---@type fun(rows_or_type: integer|string, title?: string): Inventory
inventory = nil

---@type fun(x: number, y: number, z: number, world?: World|string, yaw?: number, pitch?: number): Location
loc = nil

---@type fun(...: any)
print = nil

---@type fun(a: Location, b: Location): Region
region = nil

---@type fun(name: string): any
require = nil

---@type fun(name: string): table?
use = nil

---@type fun(x: number, y: number, z: number): Vector
vec = nil

---@type fun(duration: duration)
wait = nil

---@class Subscription
---@class Event
---@field name string
---@field cancelled boolean

---@class Event.anvil.prepare: Event
---@field cost integer
---@field inventory Inventory
---@field player Player
---@field result Item?

---@class Event.block.break: Event
---@field block Block
---@field drops Item[]
---@field item Item?
---@field player Player
---@field xp integer

---@class Event.block.burn: Event
---@field block Block
---@field source Block?

---@class Event.block.damage: Event
---@field block Block
---@field instant boolean
---@field player Player

---@class Event.block.dispense: Event
---@field block Block
---@field item Item?
---@field velocity Vector

---@class Event.block.explode: Event
---@field block Block
---@field blocks Block[]
---@field yield number

---@class Event.block.fade: Event
---@field block Block
---@field to string

---@class Event.block.flow: Event
---@field block Block
---@field to Block

---@class Event.block.form: Event
---@field block Block
---@field to string

---@class Event.block.grow: Event
---@field block Block
---@field to string

---@class Event.block.ignite: Event
---@field block Block
---@field cause string
---@field player Player?

---@class Event.block.physics: Event
---@field block Block
---@field source Block

---@class Event.block.piston: Event
---@field block Block
---@field blocks Block[]
---@field direction string
---@field extending boolean

---@class Event.block.place: Event
---@field against Block
---@field block Block
---@field hand string
---@field item Item?
---@field player Player

---@class Event.block.redstone: Event
---@field block Block
---@field current integer
---@field from integer

---@class Event.block.spread: Event
---@field block Block
---@field source Block
---@field to string

---@class Event.chunk.load: Event
---@field new boolean
---@field world World
---@field x integer
---@field z integer

---@class Event.chunk.unload: Event
---@field world World
---@field x integer
---@field z integer

---@class Event.craft.prepare: Event
---@field inventory Inventory
---@field player Player
---@field result Item?

---@class Event.entity.breed: Event
---@field breeder Entity?
---@field entity Entity
---@field father Entity
---@field mother Entity
---@field xp integer

---@class Event.entity.change_block: Event
---@field block Block
---@field entity Entity
---@field to string

---@class Event.entity.combust: Event
---@field duration number
---@field entity Entity

---@class Event.entity.damage: Event
---@field attacker Entity?
---@field cause string
---@field damage number
---@field entity Entity
---@field final_damage number

---@class Event.entity.death: Event
---@field drops Item[]
---@field entity Entity
---@field killer Entity?
---@field xp integer

---@class Event.entity.dismount: Event
---@field entity Entity
---@field vehicle Entity

---@class Event.entity.explode: Event
---@field blocks Block[]
---@field entity Entity
---@field location Location
---@field yield number

---@class Event.entity.mount: Event
---@field entity Entity
---@field vehicle Entity

---@class Event.entity.spawn: Event
---@field entity Entity
---@field location Location
---@field reason string

---@class Event.entity.tame: Event
---@field entity Entity
---@field player Player?

---@class Event.entity.target: Event
---@field entity Entity
---@field reason string
---@field target Entity?

---@class Event.furnace.smelt: Event
---@field block Block
---@field result Item?
---@field source Item?

---@class Event.inventory.click: Event
---@field action string
---@field click string
---@field cursor Item?
---@field inventory Inventory?
---@field item Item?
---@field player Player
---@field slot integer

---@class Event.inventory.close: Event
---@field inventory Inventory
---@field player Player
---@field reason string

---@class Event.inventory.drag: Event
---@field inventory Inventory
---@field items table
---@field player Player
---@field slots integer[]

---@class Event.inventory.move_item: Event
---@field destination Inventory
---@field item Item?
---@field source Inventory

---@class Event.inventory.open: Event
---@field inventory Inventory
---@field player Player

---@class Event.item.despawn: Event
---@field entity Entity
---@field item Item?

---@class Event.item.spawn: Event
---@field entity Entity
---@field item Item?

---@class Event.leaves.decay: Event
---@field block Block

---@class Event.player.advancement: Event
---@field advancement string
---@field player Player

---@class Event.player.attack: Event
---@field damage number
---@field entity Entity
---@field item Item?
---@field player Player

---@class Event.player.bed_enter: Event
---@field block Block
---@field player Player

---@class Event.player.bed_leave: Event
---@field block Block
---@field player Player

---@class Event.player.book_edit: Event
---@field pages string[]
---@field player Player
---@field signing boolean
---@field title string?

---@class Event.player.bucket_empty: Event
---@field block Block
---@field bucket string
---@field player Player
---@field result Item?

---@class Event.player.bucket_fill: Event
---@field block Block
---@field bucket string
---@field player Player
---@field result Item?

---@class Event.player.chat: Event
---@field format string
---@field message string
---@field player Player
---@field recipients Player[]

---@class Event.player.command: Event
---@field args string[]
---@field command string
---@field line string
---@field player Player

---@class Event.player.consume: Event
---@field hand string
---@field item Item?
---@field player Player

---@class Event.player.craft: Event
---@field inventory Inventory
---@field player Player
---@field recipe string
---@field result Item?
---@field shift boolean

---@class Event.player.damage: Event
---@field attacker Entity?
---@field cause string
---@field damage number
---@field final_damage number
---@field player Player

---@class Event.player.death: Event
---@field cause string
---@field drops Item[]
---@field keep_inventory boolean
---@field keep_level boolean
---@field killer Entity?
---@field message string?
---@field player Player
---@field xp integer

---@class Event.player.drop: Event
---@field entity Entity
---@field item Item?
---@field player Player

---@class Event.player.enchant: Event
---@field cost integer
---@field enchants table
---@field item Item?
---@field player Player

---@class Event.player.fish: Event
---@field entity Entity?
---@field player Player
---@field state string
---@field xp integer

---@class Event.player.fly: Event
---@field flying boolean
---@field player Player

---@class Event.player.food: Event
---@field item Item?
---@field level integer
---@field player Player

---@class Event.player.gamemode: Event
---@field gamemode string
---@field player Player

---@class Event.player.glide: Event
---@field gliding boolean
---@field player Player

---@class Event.player.heal: Event
---@field amount number
---@field player Player
---@field reason string

---@class Event.player.hotbar: Event
---@field from integer
---@field player Player
---@field to integer

---@class Event.player.interact: Event
---@field action string
---@field block Block?
---@field face string
---@field hand string
---@field item Item?
---@field player Player

---@class Event.player.interact_entity: Event
---@field entity Entity
---@field hand string
---@field item Item?
---@field player Player

---@class Event.player.item_damage: Event
---@field damage integer
---@field item Item?
---@field player Player

---@class Event.player.join: Event
---@field first boolean
---@field message string?
---@field player Player

---@class Event.player.jump: Event
---@field from Location
---@field player Player
---@field to Location

---@class Event.player.kick: Event
---@field message string?
---@field player Player
---@field reason string?

---@class Event.player.level: Event
---@field from integer
---@field player Player
---@field to integer

---@class Event.player.look: Event
---@field from Location
---@field player Player
---@field to Location

---@class Event.player.move: Event
---@field from Location
---@field player Player
---@field to Location

---@class Event.player.pickup: Event
---@field entity Entity
---@field item Item?
---@field player Player
---@field remaining integer

---@class Event.player.portal: Event
---@field cause string
---@field from Location
---@field player Player
---@field to Location

---@class Event.player.pre_login: Event
---@field ip string
---@field name string
---@field uuid string
---@field deny fun(self: Event.player.pre_login, reason: string)

---@class Event.player.quit: Event
---@field message string?
---@field player Player
---@field reason string

---@class Event.player.respawn: Event
---@field bed boolean
---@field location Location
---@field player Player

---@class Event.player.sign_edit: Event
---@field block Block
---@field lines string[]
---@field player Player

---@class Event.player.sneak: Event
---@field player Player
---@field sneaking boolean

---@class Event.player.sprint: Event
---@field player Player
---@field sprinting boolean

---@class Event.player.swap_hands: Event
---@field main Item?
---@field off Item?
---@field player Player

---@class Event.player.swim: Event
---@field player Player
---@field swimming boolean

---@class Event.player.teleport: Event
---@field cause string
---@field from Location
---@field player Player
---@field to Location

---@class Event.player.world_change: Event
---@field from World
---@field player Player
---@field to World

---@class Event.player.xp: Event
---@field amount integer
---@field player Player

---@class Event.portal.create: Event
---@field blocks Block[]
---@field entity Entity?
---@field reason string
---@field world World

---@class Event.projectile.hit: Event
---@field block Block?
---@field entity Entity
---@field shooter Entity?
---@field target Entity?

---@class Event.projectile.launch: Event
---@field entity Entity
---@field shooter Entity?

---@class Event.server.console_command: Event
---@field command string

---@class Event.server.list_ping: Event
---@field ip string
---@field max_players integer
---@field motd string
---@field online integer

---@class Event.server.tab_complete: Event
---@field buffer string
---@field completions string[]
---@field sender Player?

---@class Event.structure.grow: Event
---@field blocks Block[]
---@field location Location
---@field player Player?
---@field type string

---@class Event.vehicle.destroy: Event
---@field attacker Entity?
---@field entity Entity

---@class Event.world.lightning: Event
---@field cause string
---@field location Location
---@field world World

---@class Event.world.load: Event
---@field world World

---@class Event.world.save: Event
---@field world World

---@class Event.world.thunder: Event
---@field thundering boolean
---@field world World

---@class Event.world.time_skip: Event
---@field amount integer
---@field reason string
---@field world World

---@class Event.world.unload: Event
---@field world World

---@class Event.world.weather: Event
---@field raining boolean
---@field world World

---@overload fun(name: "anvil.prepare", options: table, handler: fun(event: Event.anvil.prepare)): Subscription
---@overload fun(name: "anvil.prepare", handler: fun(event: Event.anvil.prepare)): Subscription
---@overload fun(name: "block.break", options: table, handler: fun(event: Event.block.break)): Subscription
---@overload fun(name: "block.break", handler: fun(event: Event.block.break)): Subscription
---@overload fun(name: "block.burn", options: table, handler: fun(event: Event.block.burn)): Subscription
---@overload fun(name: "block.burn", handler: fun(event: Event.block.burn)): Subscription
---@overload fun(name: "block.damage", options: table, handler: fun(event: Event.block.damage)): Subscription
---@overload fun(name: "block.damage", handler: fun(event: Event.block.damage)): Subscription
---@overload fun(name: "block.dispense", options: table, handler: fun(event: Event.block.dispense)): Subscription
---@overload fun(name: "block.dispense", handler: fun(event: Event.block.dispense)): Subscription
---@overload fun(name: "block.explode", options: table, handler: fun(event: Event.block.explode)): Subscription
---@overload fun(name: "block.explode", handler: fun(event: Event.block.explode)): Subscription
---@overload fun(name: "block.fade", options: table, handler: fun(event: Event.block.fade)): Subscription
---@overload fun(name: "block.fade", handler: fun(event: Event.block.fade)): Subscription
---@overload fun(name: "block.flow", options: table, handler: fun(event: Event.block.flow)): Subscription
---@overload fun(name: "block.flow", handler: fun(event: Event.block.flow)): Subscription
---@overload fun(name: "block.form", options: table, handler: fun(event: Event.block.form)): Subscription
---@overload fun(name: "block.form", handler: fun(event: Event.block.form)): Subscription
---@overload fun(name: "block.grow", options: table, handler: fun(event: Event.block.grow)): Subscription
---@overload fun(name: "block.grow", handler: fun(event: Event.block.grow)): Subscription
---@overload fun(name: "block.ignite", options: table, handler: fun(event: Event.block.ignite)): Subscription
---@overload fun(name: "block.ignite", handler: fun(event: Event.block.ignite)): Subscription
---@overload fun(name: "block.physics", options: table, handler: fun(event: Event.block.physics)): Subscription
---@overload fun(name: "block.physics", handler: fun(event: Event.block.physics)): Subscription
---@overload fun(name: "block.piston", options: table, handler: fun(event: Event.block.piston)): Subscription
---@overload fun(name: "block.piston", handler: fun(event: Event.block.piston)): Subscription
---@overload fun(name: "block.place", options: table, handler: fun(event: Event.block.place)): Subscription
---@overload fun(name: "block.place", handler: fun(event: Event.block.place)): Subscription
---@overload fun(name: "block.redstone", options: table, handler: fun(event: Event.block.redstone)): Subscription
---@overload fun(name: "block.redstone", handler: fun(event: Event.block.redstone)): Subscription
---@overload fun(name: "block.spread", options: table, handler: fun(event: Event.block.spread)): Subscription
---@overload fun(name: "block.spread", handler: fun(event: Event.block.spread)): Subscription
---@overload fun(name: "chunk.load", options: table, handler: fun(event: Event.chunk.load)): Subscription
---@overload fun(name: "chunk.load", handler: fun(event: Event.chunk.load)): Subscription
---@overload fun(name: "chunk.unload", options: table, handler: fun(event: Event.chunk.unload)): Subscription
---@overload fun(name: "chunk.unload", handler: fun(event: Event.chunk.unload)): Subscription
---@overload fun(name: "craft.prepare", options: table, handler: fun(event: Event.craft.prepare)): Subscription
---@overload fun(name: "craft.prepare", handler: fun(event: Event.craft.prepare)): Subscription
---@overload fun(name: "entity.breed", options: table, handler: fun(event: Event.entity.breed)): Subscription
---@overload fun(name: "entity.breed", handler: fun(event: Event.entity.breed)): Subscription
---@overload fun(name: "entity.change_block", options: table, handler: fun(event: Event.entity.change_block)): Subscription
---@overload fun(name: "entity.change_block", handler: fun(event: Event.entity.change_block)): Subscription
---@overload fun(name: "entity.combust", options: table, handler: fun(event: Event.entity.combust)): Subscription
---@overload fun(name: "entity.combust", handler: fun(event: Event.entity.combust)): Subscription
---@overload fun(name: "entity.damage", options: table, handler: fun(event: Event.entity.damage)): Subscription
---@overload fun(name: "entity.damage", handler: fun(event: Event.entity.damage)): Subscription
---@overload fun(name: "entity.death", options: table, handler: fun(event: Event.entity.death)): Subscription
---@overload fun(name: "entity.death", handler: fun(event: Event.entity.death)): Subscription
---@overload fun(name: "entity.dismount", options: table, handler: fun(event: Event.entity.dismount)): Subscription
---@overload fun(name: "entity.dismount", handler: fun(event: Event.entity.dismount)): Subscription
---@overload fun(name: "entity.explode", options: table, handler: fun(event: Event.entity.explode)): Subscription
---@overload fun(name: "entity.explode", handler: fun(event: Event.entity.explode)): Subscription
---@overload fun(name: "entity.mount", options: table, handler: fun(event: Event.entity.mount)): Subscription
---@overload fun(name: "entity.mount", handler: fun(event: Event.entity.mount)): Subscription
---@overload fun(name: "entity.spawn", options: table, handler: fun(event: Event.entity.spawn)): Subscription
---@overload fun(name: "entity.spawn", handler: fun(event: Event.entity.spawn)): Subscription
---@overload fun(name: "entity.tame", options: table, handler: fun(event: Event.entity.tame)): Subscription
---@overload fun(name: "entity.tame", handler: fun(event: Event.entity.tame)): Subscription
---@overload fun(name: "entity.target", options: table, handler: fun(event: Event.entity.target)): Subscription
---@overload fun(name: "entity.target", handler: fun(event: Event.entity.target)): Subscription
---@overload fun(name: "furnace.smelt", options: table, handler: fun(event: Event.furnace.smelt)): Subscription
---@overload fun(name: "furnace.smelt", handler: fun(event: Event.furnace.smelt)): Subscription
---@overload fun(name: "inventory.click", options: table, handler: fun(event: Event.inventory.click)): Subscription
---@overload fun(name: "inventory.click", handler: fun(event: Event.inventory.click)): Subscription
---@overload fun(name: "inventory.close", options: table, handler: fun(event: Event.inventory.close)): Subscription
---@overload fun(name: "inventory.close", handler: fun(event: Event.inventory.close)): Subscription
---@overload fun(name: "inventory.drag", options: table, handler: fun(event: Event.inventory.drag)): Subscription
---@overload fun(name: "inventory.drag", handler: fun(event: Event.inventory.drag)): Subscription
---@overload fun(name: "inventory.move_item", options: table, handler: fun(event: Event.inventory.move_item)): Subscription
---@overload fun(name: "inventory.move_item", handler: fun(event: Event.inventory.move_item)): Subscription
---@overload fun(name: "inventory.open", options: table, handler: fun(event: Event.inventory.open)): Subscription
---@overload fun(name: "inventory.open", handler: fun(event: Event.inventory.open)): Subscription
---@overload fun(name: "item.despawn", options: table, handler: fun(event: Event.item.despawn)): Subscription
---@overload fun(name: "item.despawn", handler: fun(event: Event.item.despawn)): Subscription
---@overload fun(name: "item.spawn", options: table, handler: fun(event: Event.item.spawn)): Subscription
---@overload fun(name: "item.spawn", handler: fun(event: Event.item.spawn)): Subscription
---@overload fun(name: "leaves.decay", options: table, handler: fun(event: Event.leaves.decay)): Subscription
---@overload fun(name: "leaves.decay", handler: fun(event: Event.leaves.decay)): Subscription
---@overload fun(name: "player.advancement", options: table, handler: fun(event: Event.player.advancement)): Subscription
---@overload fun(name: "player.advancement", handler: fun(event: Event.player.advancement)): Subscription
---@overload fun(name: "player.attack", options: table, handler: fun(event: Event.player.attack)): Subscription
---@overload fun(name: "player.attack", handler: fun(event: Event.player.attack)): Subscription
---@overload fun(name: "player.bed_enter", options: table, handler: fun(event: Event.player.bed_enter)): Subscription
---@overload fun(name: "player.bed_enter", handler: fun(event: Event.player.bed_enter)): Subscription
---@overload fun(name: "player.bed_leave", options: table, handler: fun(event: Event.player.bed_leave)): Subscription
---@overload fun(name: "player.bed_leave", handler: fun(event: Event.player.bed_leave)): Subscription
---@overload fun(name: "player.book_edit", options: table, handler: fun(event: Event.player.book_edit)): Subscription
---@overload fun(name: "player.book_edit", handler: fun(event: Event.player.book_edit)): Subscription
---@overload fun(name: "player.bucket_empty", options: table, handler: fun(event: Event.player.bucket_empty)): Subscription
---@overload fun(name: "player.bucket_empty", handler: fun(event: Event.player.bucket_empty)): Subscription
---@overload fun(name: "player.bucket_fill", options: table, handler: fun(event: Event.player.bucket_fill)): Subscription
---@overload fun(name: "player.bucket_fill", handler: fun(event: Event.player.bucket_fill)): Subscription
---@overload fun(name: "player.chat", options: table, handler: fun(event: Event.player.chat)): Subscription
---@overload fun(name: "player.chat", handler: fun(event: Event.player.chat)): Subscription
---@overload fun(name: "player.command", options: table, handler: fun(event: Event.player.command)): Subscription
---@overload fun(name: "player.command", handler: fun(event: Event.player.command)): Subscription
---@overload fun(name: "player.consume", options: table, handler: fun(event: Event.player.consume)): Subscription
---@overload fun(name: "player.consume", handler: fun(event: Event.player.consume)): Subscription
---@overload fun(name: "player.craft", options: table, handler: fun(event: Event.player.craft)): Subscription
---@overload fun(name: "player.craft", handler: fun(event: Event.player.craft)): Subscription
---@overload fun(name: "player.damage", options: table, handler: fun(event: Event.player.damage)): Subscription
---@overload fun(name: "player.damage", handler: fun(event: Event.player.damage)): Subscription
---@overload fun(name: "player.death", options: table, handler: fun(event: Event.player.death)): Subscription
---@overload fun(name: "player.death", handler: fun(event: Event.player.death)): Subscription
---@overload fun(name: "player.drop", options: table, handler: fun(event: Event.player.drop)): Subscription
---@overload fun(name: "player.drop", handler: fun(event: Event.player.drop)): Subscription
---@overload fun(name: "player.enchant", options: table, handler: fun(event: Event.player.enchant)): Subscription
---@overload fun(name: "player.enchant", handler: fun(event: Event.player.enchant)): Subscription
---@overload fun(name: "player.fish", options: table, handler: fun(event: Event.player.fish)): Subscription
---@overload fun(name: "player.fish", handler: fun(event: Event.player.fish)): Subscription
---@overload fun(name: "player.fly", options: table, handler: fun(event: Event.player.fly)): Subscription
---@overload fun(name: "player.fly", handler: fun(event: Event.player.fly)): Subscription
---@overload fun(name: "player.food", options: table, handler: fun(event: Event.player.food)): Subscription
---@overload fun(name: "player.food", handler: fun(event: Event.player.food)): Subscription
---@overload fun(name: "player.gamemode", options: table, handler: fun(event: Event.player.gamemode)): Subscription
---@overload fun(name: "player.gamemode", handler: fun(event: Event.player.gamemode)): Subscription
---@overload fun(name: "player.glide", options: table, handler: fun(event: Event.player.glide)): Subscription
---@overload fun(name: "player.glide", handler: fun(event: Event.player.glide)): Subscription
---@overload fun(name: "player.heal", options: table, handler: fun(event: Event.player.heal)): Subscription
---@overload fun(name: "player.heal", handler: fun(event: Event.player.heal)): Subscription
---@overload fun(name: "player.hotbar", options: table, handler: fun(event: Event.player.hotbar)): Subscription
---@overload fun(name: "player.hotbar", handler: fun(event: Event.player.hotbar)): Subscription
---@overload fun(name: "player.interact", options: table, handler: fun(event: Event.player.interact)): Subscription
---@overload fun(name: "player.interact", handler: fun(event: Event.player.interact)): Subscription
---@overload fun(name: "player.interact_entity", options: table, handler: fun(event: Event.player.interact_entity)): Subscription
---@overload fun(name: "player.interact_entity", handler: fun(event: Event.player.interact_entity)): Subscription
---@overload fun(name: "player.item_damage", options: table, handler: fun(event: Event.player.item_damage)): Subscription
---@overload fun(name: "player.item_damage", handler: fun(event: Event.player.item_damage)): Subscription
---@overload fun(name: "player.join", options: table, handler: fun(event: Event.player.join)): Subscription
---@overload fun(name: "player.join", handler: fun(event: Event.player.join)): Subscription
---@overload fun(name: "player.jump", options: table, handler: fun(event: Event.player.jump)): Subscription
---@overload fun(name: "player.jump", handler: fun(event: Event.player.jump)): Subscription
---@overload fun(name: "player.kick", options: table, handler: fun(event: Event.player.kick)): Subscription
---@overload fun(name: "player.kick", handler: fun(event: Event.player.kick)): Subscription
---@overload fun(name: "player.level", options: table, handler: fun(event: Event.player.level)): Subscription
---@overload fun(name: "player.level", handler: fun(event: Event.player.level)): Subscription
---@overload fun(name: "player.look", options: table, handler: fun(event: Event.player.look)): Subscription
---@overload fun(name: "player.look", handler: fun(event: Event.player.look)): Subscription
---@overload fun(name: "player.move", options: table, handler: fun(event: Event.player.move)): Subscription
---@overload fun(name: "player.move", handler: fun(event: Event.player.move)): Subscription
---@overload fun(name: "player.pickup", options: table, handler: fun(event: Event.player.pickup)): Subscription
---@overload fun(name: "player.pickup", handler: fun(event: Event.player.pickup)): Subscription
---@overload fun(name: "player.portal", options: table, handler: fun(event: Event.player.portal)): Subscription
---@overload fun(name: "player.portal", handler: fun(event: Event.player.portal)): Subscription
---@overload fun(name: "player.pre_login", options: table, handler: fun(event: Event.player.pre_login)): Subscription
---@overload fun(name: "player.pre_login", handler: fun(event: Event.player.pre_login)): Subscription
---@overload fun(name: "player.quit", options: table, handler: fun(event: Event.player.quit)): Subscription
---@overload fun(name: "player.quit", handler: fun(event: Event.player.quit)): Subscription
---@overload fun(name: "player.respawn", options: table, handler: fun(event: Event.player.respawn)): Subscription
---@overload fun(name: "player.respawn", handler: fun(event: Event.player.respawn)): Subscription
---@overload fun(name: "player.sign_edit", options: table, handler: fun(event: Event.player.sign_edit)): Subscription
---@overload fun(name: "player.sign_edit", handler: fun(event: Event.player.sign_edit)): Subscription
---@overload fun(name: "player.sneak", options: table, handler: fun(event: Event.player.sneak)): Subscription
---@overload fun(name: "player.sneak", handler: fun(event: Event.player.sneak)): Subscription
---@overload fun(name: "player.sprint", options: table, handler: fun(event: Event.player.sprint)): Subscription
---@overload fun(name: "player.sprint", handler: fun(event: Event.player.sprint)): Subscription
---@overload fun(name: "player.swap_hands", options: table, handler: fun(event: Event.player.swap_hands)): Subscription
---@overload fun(name: "player.swap_hands", handler: fun(event: Event.player.swap_hands)): Subscription
---@overload fun(name: "player.swim", options: table, handler: fun(event: Event.player.swim)): Subscription
---@overload fun(name: "player.swim", handler: fun(event: Event.player.swim)): Subscription
---@overload fun(name: "player.teleport", options: table, handler: fun(event: Event.player.teleport)): Subscription
---@overload fun(name: "player.teleport", handler: fun(event: Event.player.teleport)): Subscription
---@overload fun(name: "player.world_change", options: table, handler: fun(event: Event.player.world_change)): Subscription
---@overload fun(name: "player.world_change", handler: fun(event: Event.player.world_change)): Subscription
---@overload fun(name: "player.xp", options: table, handler: fun(event: Event.player.xp)): Subscription
---@overload fun(name: "player.xp", handler: fun(event: Event.player.xp)): Subscription
---@overload fun(name: "portal.create", options: table, handler: fun(event: Event.portal.create)): Subscription
---@overload fun(name: "portal.create", handler: fun(event: Event.portal.create)): Subscription
---@overload fun(name: "projectile.hit", options: table, handler: fun(event: Event.projectile.hit)): Subscription
---@overload fun(name: "projectile.hit", handler: fun(event: Event.projectile.hit)): Subscription
---@overload fun(name: "projectile.launch", options: table, handler: fun(event: Event.projectile.launch)): Subscription
---@overload fun(name: "projectile.launch", handler: fun(event: Event.projectile.launch)): Subscription
---@overload fun(name: "server.console_command", options: table, handler: fun(event: Event.server.console_command)): Subscription
---@overload fun(name: "server.console_command", handler: fun(event: Event.server.console_command)): Subscription
---@overload fun(name: "server.list_ping", options: table, handler: fun(event: Event.server.list_ping)): Subscription
---@overload fun(name: "server.list_ping", handler: fun(event: Event.server.list_ping)): Subscription
---@overload fun(name: "server.tab_complete", options: table, handler: fun(event: Event.server.tab_complete)): Subscription
---@overload fun(name: "server.tab_complete", handler: fun(event: Event.server.tab_complete)): Subscription
---@overload fun(name: "structure.grow", options: table, handler: fun(event: Event.structure.grow)): Subscription
---@overload fun(name: "structure.grow", handler: fun(event: Event.structure.grow)): Subscription
---@overload fun(name: "vehicle.destroy", options: table, handler: fun(event: Event.vehicle.destroy)): Subscription
---@overload fun(name: "vehicle.destroy", handler: fun(event: Event.vehicle.destroy)): Subscription
---@overload fun(name: "world.lightning", options: table, handler: fun(event: Event.world.lightning)): Subscription
---@overload fun(name: "world.lightning", handler: fun(event: Event.world.lightning)): Subscription
---@overload fun(name: "world.load", options: table, handler: fun(event: Event.world.load)): Subscription
---@overload fun(name: "world.load", handler: fun(event: Event.world.load)): Subscription
---@overload fun(name: "world.save", options: table, handler: fun(event: Event.world.save)): Subscription
---@overload fun(name: "world.save", handler: fun(event: Event.world.save)): Subscription
---@overload fun(name: "world.thunder", options: table, handler: fun(event: Event.world.thunder)): Subscription
---@overload fun(name: "world.thunder", handler: fun(event: Event.world.thunder)): Subscription
---@overload fun(name: "world.time_skip", options: table, handler: fun(event: Event.world.time_skip)): Subscription
---@overload fun(name: "world.time_skip", handler: fun(event: Event.world.time_skip)): Subscription
---@overload fun(name: "world.unload", options: table, handler: fun(event: Event.world.unload)): Subscription
---@overload fun(name: "world.unload", handler: fun(event: Event.world.unload)): Subscription
---@overload fun(name: "world.weather", options: table, handler: fun(event: Event.world.weather)): Subscription
---@overload fun(name: "world.weather", handler: fun(event: Event.world.weather)): Subscription
---@param name string
---@param options? table|function
---@param handler? function
---@return Subscription
function on(name, options, handler) end

---@overload fun(name: "anvil.prepare", options: table, handler: fun(event: Event.anvil.prepare)): Subscription
---@overload fun(name: "anvil.prepare", handler: fun(event: Event.anvil.prepare)): Subscription
---@overload fun(name: "block.break", options: table, handler: fun(event: Event.block.break)): Subscription
---@overload fun(name: "block.break", handler: fun(event: Event.block.break)): Subscription
---@overload fun(name: "block.burn", options: table, handler: fun(event: Event.block.burn)): Subscription
---@overload fun(name: "block.burn", handler: fun(event: Event.block.burn)): Subscription
---@overload fun(name: "block.damage", options: table, handler: fun(event: Event.block.damage)): Subscription
---@overload fun(name: "block.damage", handler: fun(event: Event.block.damage)): Subscription
---@overload fun(name: "block.dispense", options: table, handler: fun(event: Event.block.dispense)): Subscription
---@overload fun(name: "block.dispense", handler: fun(event: Event.block.dispense)): Subscription
---@overload fun(name: "block.explode", options: table, handler: fun(event: Event.block.explode)): Subscription
---@overload fun(name: "block.explode", handler: fun(event: Event.block.explode)): Subscription
---@overload fun(name: "block.fade", options: table, handler: fun(event: Event.block.fade)): Subscription
---@overload fun(name: "block.fade", handler: fun(event: Event.block.fade)): Subscription
---@overload fun(name: "block.flow", options: table, handler: fun(event: Event.block.flow)): Subscription
---@overload fun(name: "block.flow", handler: fun(event: Event.block.flow)): Subscription
---@overload fun(name: "block.form", options: table, handler: fun(event: Event.block.form)): Subscription
---@overload fun(name: "block.form", handler: fun(event: Event.block.form)): Subscription
---@overload fun(name: "block.grow", options: table, handler: fun(event: Event.block.grow)): Subscription
---@overload fun(name: "block.grow", handler: fun(event: Event.block.grow)): Subscription
---@overload fun(name: "block.ignite", options: table, handler: fun(event: Event.block.ignite)): Subscription
---@overload fun(name: "block.ignite", handler: fun(event: Event.block.ignite)): Subscription
---@overload fun(name: "block.physics", options: table, handler: fun(event: Event.block.physics)): Subscription
---@overload fun(name: "block.physics", handler: fun(event: Event.block.physics)): Subscription
---@overload fun(name: "block.piston", options: table, handler: fun(event: Event.block.piston)): Subscription
---@overload fun(name: "block.piston", handler: fun(event: Event.block.piston)): Subscription
---@overload fun(name: "block.place", options: table, handler: fun(event: Event.block.place)): Subscription
---@overload fun(name: "block.place", handler: fun(event: Event.block.place)): Subscription
---@overload fun(name: "block.redstone", options: table, handler: fun(event: Event.block.redstone)): Subscription
---@overload fun(name: "block.redstone", handler: fun(event: Event.block.redstone)): Subscription
---@overload fun(name: "block.spread", options: table, handler: fun(event: Event.block.spread)): Subscription
---@overload fun(name: "block.spread", handler: fun(event: Event.block.spread)): Subscription
---@overload fun(name: "chunk.load", options: table, handler: fun(event: Event.chunk.load)): Subscription
---@overload fun(name: "chunk.load", handler: fun(event: Event.chunk.load)): Subscription
---@overload fun(name: "chunk.unload", options: table, handler: fun(event: Event.chunk.unload)): Subscription
---@overload fun(name: "chunk.unload", handler: fun(event: Event.chunk.unload)): Subscription
---@overload fun(name: "craft.prepare", options: table, handler: fun(event: Event.craft.prepare)): Subscription
---@overload fun(name: "craft.prepare", handler: fun(event: Event.craft.prepare)): Subscription
---@overload fun(name: "entity.breed", options: table, handler: fun(event: Event.entity.breed)): Subscription
---@overload fun(name: "entity.breed", handler: fun(event: Event.entity.breed)): Subscription
---@overload fun(name: "entity.change_block", options: table, handler: fun(event: Event.entity.change_block)): Subscription
---@overload fun(name: "entity.change_block", handler: fun(event: Event.entity.change_block)): Subscription
---@overload fun(name: "entity.combust", options: table, handler: fun(event: Event.entity.combust)): Subscription
---@overload fun(name: "entity.combust", handler: fun(event: Event.entity.combust)): Subscription
---@overload fun(name: "entity.damage", options: table, handler: fun(event: Event.entity.damage)): Subscription
---@overload fun(name: "entity.damage", handler: fun(event: Event.entity.damage)): Subscription
---@overload fun(name: "entity.death", options: table, handler: fun(event: Event.entity.death)): Subscription
---@overload fun(name: "entity.death", handler: fun(event: Event.entity.death)): Subscription
---@overload fun(name: "entity.dismount", options: table, handler: fun(event: Event.entity.dismount)): Subscription
---@overload fun(name: "entity.dismount", handler: fun(event: Event.entity.dismount)): Subscription
---@overload fun(name: "entity.explode", options: table, handler: fun(event: Event.entity.explode)): Subscription
---@overload fun(name: "entity.explode", handler: fun(event: Event.entity.explode)): Subscription
---@overload fun(name: "entity.mount", options: table, handler: fun(event: Event.entity.mount)): Subscription
---@overload fun(name: "entity.mount", handler: fun(event: Event.entity.mount)): Subscription
---@overload fun(name: "entity.spawn", options: table, handler: fun(event: Event.entity.spawn)): Subscription
---@overload fun(name: "entity.spawn", handler: fun(event: Event.entity.spawn)): Subscription
---@overload fun(name: "entity.tame", options: table, handler: fun(event: Event.entity.tame)): Subscription
---@overload fun(name: "entity.tame", handler: fun(event: Event.entity.tame)): Subscription
---@overload fun(name: "entity.target", options: table, handler: fun(event: Event.entity.target)): Subscription
---@overload fun(name: "entity.target", handler: fun(event: Event.entity.target)): Subscription
---@overload fun(name: "furnace.smelt", options: table, handler: fun(event: Event.furnace.smelt)): Subscription
---@overload fun(name: "furnace.smelt", handler: fun(event: Event.furnace.smelt)): Subscription
---@overload fun(name: "inventory.click", options: table, handler: fun(event: Event.inventory.click)): Subscription
---@overload fun(name: "inventory.click", handler: fun(event: Event.inventory.click)): Subscription
---@overload fun(name: "inventory.close", options: table, handler: fun(event: Event.inventory.close)): Subscription
---@overload fun(name: "inventory.close", handler: fun(event: Event.inventory.close)): Subscription
---@overload fun(name: "inventory.drag", options: table, handler: fun(event: Event.inventory.drag)): Subscription
---@overload fun(name: "inventory.drag", handler: fun(event: Event.inventory.drag)): Subscription
---@overload fun(name: "inventory.move_item", options: table, handler: fun(event: Event.inventory.move_item)): Subscription
---@overload fun(name: "inventory.move_item", handler: fun(event: Event.inventory.move_item)): Subscription
---@overload fun(name: "inventory.open", options: table, handler: fun(event: Event.inventory.open)): Subscription
---@overload fun(name: "inventory.open", handler: fun(event: Event.inventory.open)): Subscription
---@overload fun(name: "item.despawn", options: table, handler: fun(event: Event.item.despawn)): Subscription
---@overload fun(name: "item.despawn", handler: fun(event: Event.item.despawn)): Subscription
---@overload fun(name: "item.spawn", options: table, handler: fun(event: Event.item.spawn)): Subscription
---@overload fun(name: "item.spawn", handler: fun(event: Event.item.spawn)): Subscription
---@overload fun(name: "leaves.decay", options: table, handler: fun(event: Event.leaves.decay)): Subscription
---@overload fun(name: "leaves.decay", handler: fun(event: Event.leaves.decay)): Subscription
---@overload fun(name: "player.advancement", options: table, handler: fun(event: Event.player.advancement)): Subscription
---@overload fun(name: "player.advancement", handler: fun(event: Event.player.advancement)): Subscription
---@overload fun(name: "player.attack", options: table, handler: fun(event: Event.player.attack)): Subscription
---@overload fun(name: "player.attack", handler: fun(event: Event.player.attack)): Subscription
---@overload fun(name: "player.bed_enter", options: table, handler: fun(event: Event.player.bed_enter)): Subscription
---@overload fun(name: "player.bed_enter", handler: fun(event: Event.player.bed_enter)): Subscription
---@overload fun(name: "player.bed_leave", options: table, handler: fun(event: Event.player.bed_leave)): Subscription
---@overload fun(name: "player.bed_leave", handler: fun(event: Event.player.bed_leave)): Subscription
---@overload fun(name: "player.book_edit", options: table, handler: fun(event: Event.player.book_edit)): Subscription
---@overload fun(name: "player.book_edit", handler: fun(event: Event.player.book_edit)): Subscription
---@overload fun(name: "player.bucket_empty", options: table, handler: fun(event: Event.player.bucket_empty)): Subscription
---@overload fun(name: "player.bucket_empty", handler: fun(event: Event.player.bucket_empty)): Subscription
---@overload fun(name: "player.bucket_fill", options: table, handler: fun(event: Event.player.bucket_fill)): Subscription
---@overload fun(name: "player.bucket_fill", handler: fun(event: Event.player.bucket_fill)): Subscription
---@overload fun(name: "player.chat", options: table, handler: fun(event: Event.player.chat)): Subscription
---@overload fun(name: "player.chat", handler: fun(event: Event.player.chat)): Subscription
---@overload fun(name: "player.command", options: table, handler: fun(event: Event.player.command)): Subscription
---@overload fun(name: "player.command", handler: fun(event: Event.player.command)): Subscription
---@overload fun(name: "player.consume", options: table, handler: fun(event: Event.player.consume)): Subscription
---@overload fun(name: "player.consume", handler: fun(event: Event.player.consume)): Subscription
---@overload fun(name: "player.craft", options: table, handler: fun(event: Event.player.craft)): Subscription
---@overload fun(name: "player.craft", handler: fun(event: Event.player.craft)): Subscription
---@overload fun(name: "player.damage", options: table, handler: fun(event: Event.player.damage)): Subscription
---@overload fun(name: "player.damage", handler: fun(event: Event.player.damage)): Subscription
---@overload fun(name: "player.death", options: table, handler: fun(event: Event.player.death)): Subscription
---@overload fun(name: "player.death", handler: fun(event: Event.player.death)): Subscription
---@overload fun(name: "player.drop", options: table, handler: fun(event: Event.player.drop)): Subscription
---@overload fun(name: "player.drop", handler: fun(event: Event.player.drop)): Subscription
---@overload fun(name: "player.enchant", options: table, handler: fun(event: Event.player.enchant)): Subscription
---@overload fun(name: "player.enchant", handler: fun(event: Event.player.enchant)): Subscription
---@overload fun(name: "player.fish", options: table, handler: fun(event: Event.player.fish)): Subscription
---@overload fun(name: "player.fish", handler: fun(event: Event.player.fish)): Subscription
---@overload fun(name: "player.fly", options: table, handler: fun(event: Event.player.fly)): Subscription
---@overload fun(name: "player.fly", handler: fun(event: Event.player.fly)): Subscription
---@overload fun(name: "player.food", options: table, handler: fun(event: Event.player.food)): Subscription
---@overload fun(name: "player.food", handler: fun(event: Event.player.food)): Subscription
---@overload fun(name: "player.gamemode", options: table, handler: fun(event: Event.player.gamemode)): Subscription
---@overload fun(name: "player.gamemode", handler: fun(event: Event.player.gamemode)): Subscription
---@overload fun(name: "player.glide", options: table, handler: fun(event: Event.player.glide)): Subscription
---@overload fun(name: "player.glide", handler: fun(event: Event.player.glide)): Subscription
---@overload fun(name: "player.heal", options: table, handler: fun(event: Event.player.heal)): Subscription
---@overload fun(name: "player.heal", handler: fun(event: Event.player.heal)): Subscription
---@overload fun(name: "player.hotbar", options: table, handler: fun(event: Event.player.hotbar)): Subscription
---@overload fun(name: "player.hotbar", handler: fun(event: Event.player.hotbar)): Subscription
---@overload fun(name: "player.interact", options: table, handler: fun(event: Event.player.interact)): Subscription
---@overload fun(name: "player.interact", handler: fun(event: Event.player.interact)): Subscription
---@overload fun(name: "player.interact_entity", options: table, handler: fun(event: Event.player.interact_entity)): Subscription
---@overload fun(name: "player.interact_entity", handler: fun(event: Event.player.interact_entity)): Subscription
---@overload fun(name: "player.item_damage", options: table, handler: fun(event: Event.player.item_damage)): Subscription
---@overload fun(name: "player.item_damage", handler: fun(event: Event.player.item_damage)): Subscription
---@overload fun(name: "player.join", options: table, handler: fun(event: Event.player.join)): Subscription
---@overload fun(name: "player.join", handler: fun(event: Event.player.join)): Subscription
---@overload fun(name: "player.jump", options: table, handler: fun(event: Event.player.jump)): Subscription
---@overload fun(name: "player.jump", handler: fun(event: Event.player.jump)): Subscription
---@overload fun(name: "player.kick", options: table, handler: fun(event: Event.player.kick)): Subscription
---@overload fun(name: "player.kick", handler: fun(event: Event.player.kick)): Subscription
---@overload fun(name: "player.level", options: table, handler: fun(event: Event.player.level)): Subscription
---@overload fun(name: "player.level", handler: fun(event: Event.player.level)): Subscription
---@overload fun(name: "player.look", options: table, handler: fun(event: Event.player.look)): Subscription
---@overload fun(name: "player.look", handler: fun(event: Event.player.look)): Subscription
---@overload fun(name: "player.move", options: table, handler: fun(event: Event.player.move)): Subscription
---@overload fun(name: "player.move", handler: fun(event: Event.player.move)): Subscription
---@overload fun(name: "player.pickup", options: table, handler: fun(event: Event.player.pickup)): Subscription
---@overload fun(name: "player.pickup", handler: fun(event: Event.player.pickup)): Subscription
---@overload fun(name: "player.portal", options: table, handler: fun(event: Event.player.portal)): Subscription
---@overload fun(name: "player.portal", handler: fun(event: Event.player.portal)): Subscription
---@overload fun(name: "player.pre_login", options: table, handler: fun(event: Event.player.pre_login)): Subscription
---@overload fun(name: "player.pre_login", handler: fun(event: Event.player.pre_login)): Subscription
---@overload fun(name: "player.quit", options: table, handler: fun(event: Event.player.quit)): Subscription
---@overload fun(name: "player.quit", handler: fun(event: Event.player.quit)): Subscription
---@overload fun(name: "player.respawn", options: table, handler: fun(event: Event.player.respawn)): Subscription
---@overload fun(name: "player.respawn", handler: fun(event: Event.player.respawn)): Subscription
---@overload fun(name: "player.sign_edit", options: table, handler: fun(event: Event.player.sign_edit)): Subscription
---@overload fun(name: "player.sign_edit", handler: fun(event: Event.player.sign_edit)): Subscription
---@overload fun(name: "player.sneak", options: table, handler: fun(event: Event.player.sneak)): Subscription
---@overload fun(name: "player.sneak", handler: fun(event: Event.player.sneak)): Subscription
---@overload fun(name: "player.sprint", options: table, handler: fun(event: Event.player.sprint)): Subscription
---@overload fun(name: "player.sprint", handler: fun(event: Event.player.sprint)): Subscription
---@overload fun(name: "player.swap_hands", options: table, handler: fun(event: Event.player.swap_hands)): Subscription
---@overload fun(name: "player.swap_hands", handler: fun(event: Event.player.swap_hands)): Subscription
---@overload fun(name: "player.swim", options: table, handler: fun(event: Event.player.swim)): Subscription
---@overload fun(name: "player.swim", handler: fun(event: Event.player.swim)): Subscription
---@overload fun(name: "player.teleport", options: table, handler: fun(event: Event.player.teleport)): Subscription
---@overload fun(name: "player.teleport", handler: fun(event: Event.player.teleport)): Subscription
---@overload fun(name: "player.world_change", options: table, handler: fun(event: Event.player.world_change)): Subscription
---@overload fun(name: "player.world_change", handler: fun(event: Event.player.world_change)): Subscription
---@overload fun(name: "player.xp", options: table, handler: fun(event: Event.player.xp)): Subscription
---@overload fun(name: "player.xp", handler: fun(event: Event.player.xp)): Subscription
---@overload fun(name: "portal.create", options: table, handler: fun(event: Event.portal.create)): Subscription
---@overload fun(name: "portal.create", handler: fun(event: Event.portal.create)): Subscription
---@overload fun(name: "projectile.hit", options: table, handler: fun(event: Event.projectile.hit)): Subscription
---@overload fun(name: "projectile.hit", handler: fun(event: Event.projectile.hit)): Subscription
---@overload fun(name: "projectile.launch", options: table, handler: fun(event: Event.projectile.launch)): Subscription
---@overload fun(name: "projectile.launch", handler: fun(event: Event.projectile.launch)): Subscription
---@overload fun(name: "server.console_command", options: table, handler: fun(event: Event.server.console_command)): Subscription
---@overload fun(name: "server.console_command", handler: fun(event: Event.server.console_command)): Subscription
---@overload fun(name: "server.list_ping", options: table, handler: fun(event: Event.server.list_ping)): Subscription
---@overload fun(name: "server.list_ping", handler: fun(event: Event.server.list_ping)): Subscription
---@overload fun(name: "server.tab_complete", options: table, handler: fun(event: Event.server.tab_complete)): Subscription
---@overload fun(name: "server.tab_complete", handler: fun(event: Event.server.tab_complete)): Subscription
---@overload fun(name: "structure.grow", options: table, handler: fun(event: Event.structure.grow)): Subscription
---@overload fun(name: "structure.grow", handler: fun(event: Event.structure.grow)): Subscription
---@overload fun(name: "vehicle.destroy", options: table, handler: fun(event: Event.vehicle.destroy)): Subscription
---@overload fun(name: "vehicle.destroy", handler: fun(event: Event.vehicle.destroy)): Subscription
---@overload fun(name: "world.lightning", options: table, handler: fun(event: Event.world.lightning)): Subscription
---@overload fun(name: "world.lightning", handler: fun(event: Event.world.lightning)): Subscription
---@overload fun(name: "world.load", options: table, handler: fun(event: Event.world.load)): Subscription
---@overload fun(name: "world.load", handler: fun(event: Event.world.load)): Subscription
---@overload fun(name: "world.save", options: table, handler: fun(event: Event.world.save)): Subscription
---@overload fun(name: "world.save", handler: fun(event: Event.world.save)): Subscription
---@overload fun(name: "world.thunder", options: table, handler: fun(event: Event.world.thunder)): Subscription
---@overload fun(name: "world.thunder", handler: fun(event: Event.world.thunder)): Subscription
---@overload fun(name: "world.time_skip", options: table, handler: fun(event: Event.world.time_skip)): Subscription
---@overload fun(name: "world.time_skip", handler: fun(event: Event.world.time_skip)): Subscription
---@overload fun(name: "world.unload", options: table, handler: fun(event: Event.world.unload)): Subscription
---@overload fun(name: "world.unload", handler: fun(event: Event.world.unload)): Subscription
---@overload fun(name: "world.weather", options: table, handler: fun(event: Event.world.weather)): Subscription
---@overload fun(name: "world.weather", handler: fun(event: Event.world.weather)): Subscription
---@param name string
---@param options? table|function
---@param handler? function
---@return Subscription
function once(name, options, handler) end

