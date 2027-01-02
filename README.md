# RPG Engine

A Java 25 engine for tile-based RPGs with turn-based battles on the map. It runs on Linux and 64-bit Windows.

| Module | What it does |
|---|---|
| `rpg-core` | Rules, battles, AI, maps, scripts and content loading. No graphics. |
| `rpg-desktop` | The libGDX client, and the demo content in `src/main/resources/demo`. |
| `rpg-editor` | The JavaFX editor for the content. Uses the core, but not the client. |
| `rpg-mcp` | An MCP server with which AI agents can play the client. |

## Build and run

Both systems need a JDK 25.

On Linux:

```bash
./mvnw package                                # build and test
java -jar rpg-desktop/target/app/rpg-desktop.jar
./package-linux.sh                            # self-contained app in dist/, needs no Java
./editor.sh                                   # editor for the demo content; takes another folder too
```

On Windows, in PowerShell:

```powershell
.\mvnw.cmd package
java -jar rpg-desktop\target\app\rpg-desktop.jar
.\package-windows.ps1
.\editor.ps1
```

If Windows refuses to run scripts, allow them for the open window first:
`Set-ExecutionPolicy -Scope Process Bypass`.

`./package-windows.sh` makes the Windows app on Linux.

Scripted playthrough in a hidden window, which saves screenshots (needs a display; on Windows, `;` separates the
two paths instead of `:`):

```bash
java -cp rpg-desktop/target/app/rpg-desktop.jar:rpg-desktop/target/test-classes \
  dev.rpgengine.desktop.PlaythroughSmoke /absolute/output/folder
```

A `1`, `2` or `3` after the folder plays only that part; with separate folders they can run at the same time.

## Let an AI agent play

Any agent that can use MCP servers on your computer can play.

**Setup, once:** open "MCP" in the game's main menu and choose "Copy the setup". It copies this, with the right paths for
your computer:

```json
{
  "mcpServers": {
    "rpg-engine": {
      "command": "java",
      "args": ["-jar", "/path/to/rpg-engine/rpg-mcp/target/app/rpg-mcp.jar"]
    }
  }
}
```

Add it to your agent's MCP settings and restart the agent. Many agents read exactly this form; if there are servers
already, add only the part from `"rpg-engine"`. If yours wants another form, give it the same command and arguments: its
manual says where. The packaged game brings the server and Java along. This folder has the setup in `.mcp.json` for
agents that read that file; it needs `./mvnw package` first.

**A guide for the agent:** "Save SKILL.md" on the same page writes `~/.my-rpg/skills/play-rpg-engine/SKILL.md`, over an
older one. It explains the tools, the battles and how to treat your save. Copy the folder `play-rpg-engine` to where your
agent looks for skills, or give the agent the file to read. It isn't required: the server sends a short version itself.
The original is in `rpg-desktop/src/main/resources/skills`.

There are two ways to play:

- **In your game:** start the game and turn MCP on under "MCP" in the main menu. The agent then plays in your window, with
  your save. The window's title says "MCP on". It is off again whenever the game starts.
- **In its own:** otherwise a second window opens when the agent first needs it, with a save, mods and a copy of the game
  data of its own in `~/.my-rpg-agent`.

Your keys work in both windows, and turning MCP off in the main menu stops the agent at once. Your game lets programs in
through the file `~/.my-rpg/mcp.sock`, only while MCP is on and only those of your own user. It opens nothing on the
network.

| Tool | What it does |
|---|---|
| `look` | Everything on the screen: map, people, enemies, party, text |
| `press` | Presses keys, such as `["Down*2", "Enter"]` |
| `go_to` | Walks to a tile, person or thing; in battle, moves the cursor |
| `picture` | A picture of the screen |
| `close` | Closes the window |

The answers are in [TOON](https://toonformat.dev), which takes fewer tokens than JSON, and leave out tables that haven't
changed. After `-jar rpg-mcp/target/app/rpg-mcp.jar`, `--hidden` plays without showing the window (it still needs a
display), and a folder is used instead of `~/.my-rpg-agent`. Build again after changing the code or the demo content.

## Controls

| Key | Where | What it does |
|---|---|---|
| Arrows or WASD | Everywhere | Walk, move the cursor, choose in menus |
| Enter or Space | Everywhere | Talk, open chests, confirm |
| Escape or Backspace | Menus and battle | Go back; in battle, pick another spot or take the move back |
| F1 | Everywhere | Show the keys |
| I | Walking | Items and equipment |
| K | Walking | Skills: spend skill points |
| J | Walking | Quests |
| M | Walking | Map of the world |
| F5 / F9 | Walking | Save / load |
| F2 | Walking | Test arena |
| Escape | Walking | Main menu; Escape again goes back to the game |
| Tab | Battle | End your turn |
| Left / Right | A hero's battle menu | Turn the hero |
| Enter on empty ground | Battle | Go to the next hero who can act, or flee; a hero's menu has both too |
| Hold Enter or Space | Battle | Speed up the animations |
| Left / Right | Shop, arena | Switch between buying and selling; change a setting |

There is one save, in `~/.my-rpg/save.json` (on Windows `C:\Users\<name>\.my-rpg`). After a defeat
the game goes back to it. Arena battles don't touch the current game; Escape leaves them.

The game opens with a main menu: start the game, debug mode, exit. Debug mode starts a game with the level, money,
skills, equipment, map and items you set. It can't be saved, so your save stays as it is; after a defeat it goes back
to its settings.

## Rules

- Teams alternate. A unit may reposition freely within its movement area until it acts, once. Escape
  from the menu picks another spot; Escape again takes the move back.
- Speed widens the movement area and adds to defence.
- Attacks from behind always hit. From the side they can miss. From the front they can also be evaded.
- Damage is attack minus defence, at least 1. Skills never miss.
- Intelligence is added to the damage and healing of a hero's or monster's spells, not to battle items. A spell can name
  other attributes in its `scaling`, in percent: Hammerblow adds all of the strength and half of the vitality.
- `DRAINING` heroes refill their resource by draining enemies with skills, `SLAYING` heroes from kills.
  Draining `BLANK` units gives nothing.
- A critical hit adds `critBonus` percent to the attack before the defence is taken off. Heroes and bosses start
  with a chance of 10%, other monsters with none.
- From the front, the target's evasion is taken off the attacker's accuracy, which can be above 100.
- Regeneration works every turn, and every 10 tiles of walking up to 75% of the health.
- All balance formulas are in `Stats` and `Battle`; everything else is data.
- Escaping always works, except from groups marked `inescapable`. The party steps back and keeps its
  condition; the enemies recover, but don't get back what was stolen.
- Beaten groups are back when the party returns from another map, except those marked `once`.
- `experience` and `money` are for level 1. Each further level of the group adds 10% experience. Money is multiplied by
  (9 + level²) / 10: 11 times as much at level 10, 91 times at level 30.

## Items

| Kind | What it does |
|---|---|
| `CONSUMABLE` | Heals, restores or cures one ally within 2 tiles, or any hero between battles |
| `BATTLE` | Sets off a skill for free, in battle only |
| `BOOST` | Makes one hero stronger for good, between battles only |
| `EQUIPMENT` | Worn as `WEAPON`, `OFF_HAND`, `HEAD`, `BODY` or `BOOTS`; `users` limits who can wear it, `level` from when |

- Bonuses from all equipment and boosts add up.
- Shops hide equipment with a `level` until a hero who can use it has reached that level.
- `HEAL_RANDOM` heals up to `most` more HP than the item's `HEAL`. A consumable can also have `CURE_ALL`, and cause a
  `STATUS`. `REGEN_RANDOM` makes a regeneration random in the same way.
- A status with `outlastsBattle` goes on after the battle. A buff lasts ten tiles of walking for each turn and heals
  with every tile. An ailment such as poison stays until an item or the inn cures it; if it costs health in battle, it
  costs 1 HP with every tile, but never the last one.
- A `twoHanded` weapon does 150% damage while the other hand is empty.
- A second weapon marked `eitherHand` can go into the other hand. The first then strikes for 75%, the second for
  50%. Each has its own chance to hit, critical hits and `onHit`. All these shares count after the target's defence.
- `BLOCK` is the chance to stop basic attacks from the front and the side. `PENETRATION` takes a percentage of the
  attacker's strength off the target's defence. `STEADY_AIM` is the share of misses that hit after all; blind units
  miss anyway.
- A hero's `equipment` is what it wears when the game starts.
- Using an item or stealing takes the hero's action. Items run out for good, even in a battle.
- A unit with `canSteal` can take what an adjacent enemy `carries`, once. The chance is 15 points better
  from the side and 35 from behind.
- `drops` are rolled when the battle is won. A script gives items with the `give` command; a chest is a
  character whose second page has another `look`.

## Money and shops

- Enemies are worth `money`. An item's `price` is what shops ask; they pay half of it. Items without a
  price can't be traded. The party carries 999,999 at most.
- `shops.json` lists the shops, each with an `id` and its `stock`. The command `{"do": "shop", "shop": "<id>"}` opens
  one, so what is for sale depends on the character and the page. A page can wait for a won battle with
  `"switchOn": "defeated:<enemy group>"`.

## Game data and the editor

| File | What is in it |
|---|---|
| `game.json` | Start, rules and the list of maps. Edited by hand; may have comments. |
| `maps/<id>.json` | One map each, with its characters, scripts and monsters. Edited by hand; may have comments. |
| `quests.json`, `shops.json` | The quests, and what shops sell. Edited by hand; may have comments. |
| `spells.json`, `items.json`, `heroes.json`, `monsters.json`, `statuses.json` | Edited with the editor or by hand |

The editor shows mistakes while you type and saves only without any. Ctrl+S
saves, Ctrl+Z and Ctrl+Y undo and redo. It writes only files whose content changed, never one that something
else changed in the meantime, and drops comments from those it writes. What is still in use can't be deleted.
An id stays the same when the name changes. Run `./package-linux.sh` to get the changes into the packaged game.

A new map needs a file in `maps` and its id in the `maps` of `game.json`. A hero or monster
without a picture in `demo/figures/figures.json` looks like the `fallback` there.

"Test fight" lets the computer fight a battle up to 1000 times with the data as it is on the screen, saved or
not, and shows how often the party wins. The same data always gives the same result. The heroes wear nothing
and, unless told otherwise, have spent their level's skill points on the spells listed first.

## Game data

The first start copies the game data to `~/.my-rpg/data`, and the game reads it from there. A newer build updates the
copy as long as nobody has edited it; delete the folder to get the original back. If an edited copy has mistakes, the
game says so and uses the data it comes with. `./editor.sh ~/.my-rpg/data` edits the copy. Pictures stay in the game.

## Mods

Mods change the game or add to it without touching its data. Each has a folder of its own in `~/.my-rpg/mods` (on
Windows `C:\Users\<name>\.my-rpg\mods`), which the game creates when it starts. They are only data and can't run programs.
A complete example is in [example-mods/new-crypt](example-mods/new-crypt): copy the folder, and switch it on.

"Mods" in the main menu lists them all, switches them on and off, and changes the order they are loaded in.

```
mods/
  mods.json               which mods to load
  new-crypt/
    mod-info.json         required
    items.json            any of the game's data files
    maps/field.json       changes a map
    maps/crypt.json       adds a map
```

`mod-info.json` needs an `id` (letters, digits, `-` and `_`) and a `description`:

```json
{"id": "new-crypt", "description": "An old crypt below the field."}
```

`mods.json` lists the ids of the mods to load, from first to last; the last one wins. What isn't listed isn't loaded, so
nothing is as long as the list is empty:

```json
["hard-mode", "new-crypt"]
```

The files of a mod look like the game's own, but hold only what is different:

| Entry in the mod | What happens |
|---|---|
| With an `id` the game knows | The fields in it change, the others keep their values |
| With a new `id` | It is added |
| With `"replace": true` | It takes the place of the whole old entry |
| With `"remove": true` | The old entry is removed |

- The same goes for the `npcs` and `enemies` of a map. The `stock` of a shop is added to what the shop sells already.
- Other lists are replaced as a whole, such as the `rows` and `exits` of a map or the `pages` of a character. To get to a
  new map, add a character that warps there, as the example does, or repeat the map's exits with one more.
- `null` takes a field away.
- A map's `theme` is one of those in `demo/tiles/tiles.json`. New units and characters look like the `fallback` in
  `demo/figures/figures.json`, unless a page of the character has a `look`.

A mod with a mistake is left out as a whole, and "Mods" in the main menu says why. What changes in the folder while the
game runs counts from the next start, or the next change on that page. A save remembers the mods it was made with. If one
isn't in use, the game says so before loading, since the save may not work without it.

An installer adds its mod to the list like this. Running it twice does no harm.

```bash
cd ~/.my-rpg/mods
[ -s mods.json ] || echo '[]' > mods.json
jq 'if index("new-crypt") then . else . + ["new-crypt"] end' mods.json > mods.json.new && mv mods.json.new mods.json
```

```powershell
$file = "$HOME\.my-rpg\mods\mods.json"
$mods = @()
if ((Test-Path $file) -and (Get-Item $file).Length) { $mods = @(Get-Content $file -Raw | ConvertFrom-Json | ForEach-Object { $_ }) }
if ($mods -notcontains 'new-crypt') { $mods += 'new-crypt' }
ConvertTo-Json -InputObject $mods | Set-Content $file
```

## Abilities

Monsters get harder with their level mostly through `health` in their `growth`, which is extra HP without the
defence that vitality brings, and by coming in bigger groups. Nobody has more than 1000 HP, bosses included.

Spells and items are lists of `abilities`. Each has a `type` and a value per level, such as
`"amount": [16, 26, 38, 52]`; a single number is the same at every level. The types are explained in
`Ability`, and the data is refused if one is used where it can't work:

| Used by | Types |
|---|---|
| Spells | `DAMAGE`, `HEAL`, `RESTORE`, `STATUS`, `CURE`, `CURE_ALL`, `DRAIN` (RP), `LEECH` (HP), `DISPEL`, `DEATH` |
| Consumables | `HEAL`, `RESTORE`, `CURE` |
| Battle items | `CAST` a spell at a fixed level |
| Equipment, boosts, passive skills, statuses | `BONUS`, `RESISTANCE`, `STATUS_RESISTANCE`, `STATUS_RELIEF` (less HP lost to a status), `STATUS_TURNS` (it ends sooner), `WEAKNESS` |
| `onHit` of equipment and units | `DAMAGE`, `STATUS` |

Heroes get skill points for levelling up (`skillPoints`): 1 each, but 10 for reaching level 10, 20 and 30.
A spell's `points` say what each level costs, 1 if left out. A hero's spell at level 0 has to be learned.

The `ultimateSkill` is only for heroes. Points can't buy it: the script command `teach` gives it to them.
To try it before that, set "Skills" in the test arena to everything. "Weapons" there picks what the heroes hold: a
shield or a second dagger, or nothing in the other hand.

A skill with the target `PASSIVE` isn't cast: it always works once learned, for monsters too. `fromLevel` on a
hero's skill says which level the hero needs before points can buy it. A monster has the skill only from that
level on.

In the demo each hero has a role, set by the spells they can learn. All passive skills are open to everyone, so the
skill points decide:

| Hero | Role | Spells |
|---|---|---|
| Fighter | Protects: stuns, strengthens and heals | Hammerblow, Heal, Might, Troll, Rally, holy spells |
| Mage | Destroys: every element, large areas | Fire, thunder and ice, wards |
| Thief | Takes life and keeps the group going | Life Drain, Siphon, Curse, Death, Healing Mist, Recovery, Mirage |
| Archer | Precise hits that slow enemies | Thunder and ice, without the largest areas |

If a hero's list changes, a save gives back the points spent on skills that are no longer on it.

### Shapes

A spell's `shape` says which tiles it covers, its `size` per level how many. Every shape covers the aimed
tile. It doesn't matter whether there are walls in between.

| Shape | Size | Tiles |
|---|---|---|
| `SINGLE` | none | The aimed tile |
| `BOX` | 1 to 4 | 3 is centred on the aimed tile; 2 and 4 reach one tile further away from the caster |
| `CROSS` | 0 to 4 | Everything within that many steps, so 2 is a diamond five tiles wide |
| `LINE` | 1 to 5 | From the aimed tile straight on away from the caster |
| `ROW` | 1 to 5 | Side by side, centred on the aimed tile and across the caster's view |

A spell for enemies with range 0 is centred on the caster.

### Elements

`PHYSICAL`, `FIRE`, `THUNDER`, `ICE` and `HOLY` damage is reduced by the target's flat resistance. A unit with
the element among its `weaknesses` takes half of the unreduced damage on top. Two are special:

- `LIFE` ignores resistance and defence, but does nothing to `BLANK` units.
- `OMNI` belongs to the `ultimateSkill`. A weakness to any element counts as a weakness to it.

### Properties

A unit's `properties` say what kind of being it is. It can have several, and `weaknesses` of its own besides.

| Property | Effect |
|---|---|
| `UNDEAD` | Weak to fire. Healing spells harm it by as much as they would heal; they can be aimed at undead enemies |
| `REGEN` | Weak to fire. Goes with `regenPercent`, the share of its health a unit regains each turn |
| `STEEL` | Weak to thunder |
| `FIERY` | Weak to ice |
| `BLANK` | Spells of the element `LIFE` do nothing to it |
| `HERO` | Only for heroes: spells do 10% less damage, except `LIFE` |

A spell counts as the element of its damage; one without damage can name its `element`, as Curse does.

### Statuses

A status can change health every turn, prevent acting, moving or casting, make attacks from the front and
side miss (`missesUnlessBehind`), and carry `BONUS` and resistance abilities, negative ones included. It can
also be a ward: `nullifies` names an element that does no damage, `prevents` the statuses it ends and keeps
away. `buff` marks the good ones. All of them end with the battle.

A spell causes a status with a `chance` per level; 0 means not yet at that level. A status can have `levels` of
its own, with one value each in its abilities; the spell's `strength` picks one. With `mostTurns`, a status lasts
a random number of turns from `turns` to that; with `longerWithIntelligence`, plus 1 for every 10 intelligence of
who causes it. `DEATH` kills
at once, except
units that are `BLANK` or `deathless`.

A unit with a `tramplePercent` also hurts everyone on the eight tiles around the target of its basic attack, except
its own side. They take that share of its attack as it is before any defence. Nothing reduces, blocks or evades it,
and it happens even if the target itself isn't hit.

## Maps, doors and gates

- A map's `exits` lead to another map as soon as the party stands on them. `to` is where it arrives, and
  must not be an exit itself.
- `counters` are the solid characters the party can talk across, like the one in the shop.
- The `world` in `game.json` is the map of the world: a `theme` and `rows`, like any map, but only to look at. A map's
  `landmark` is where it is on there, such as `{"pos": {"x": 4, "y": 3}, "kind": "TOWN"}`; the other kinds are `DUNGEON`
  and `OUTDOORS`. A house says `"within": "town"` instead. Places nobody has been to are shown as a question mark.
- When a map is removed or renamed, `movedMaps` says where saves made there continue.
- A colosseum is a script command too: `{"do": "colosseum", "ticket": 10000, "extraPercent": 50, "mostUnits": 12,
  "pos": {"x": 7, "y": 3}}`. The party picks up to `mostUnits` opponents of at most its own level and fights them at
  `pos` on the same map. The ticket includes a full rest. A victory brings `extraPercent` more experience and money, but
  no items, and nothing can be stolen. After a defeat the game goes on; only the ticket is lost.
- `inn` offers a night that restores everyone. The price is `base`, plus `perLevel` for each level of the highest hero,
  `perHealth` and `perResource` for each point the party is missing, and `ailment` once if anyone has a lasting status
  that isn't a buff. Missing points are free until the highest hero has the level `freeUntil`. `{price}` in its `text`
  shows the sum, and a bill next to it lists each part; `then` and `otherwise` say what follows.

## Quests

`quests.json` lists the quests: `title`, `main` or not, `level`, the `giver` (a character), `steps` and `reward` (`money`,
`experience`, `items`). A step has a `text` and one goal: `defeat` an enemy group, a `switchOn`, or in the last step an
`item` and its `count`, which is handed over at the end. A last step without a goal is to report back. How far a quest
is follows from what the party has done, also before it accepted.

The map of the world marks where each open quest goes on: gold for the main story, blue for the others. An enemy group
and whoever takes the quest back are found by themselves; a step with another goal can name its `map`.

Scripts use `quest-offer` (asks, and shows the reward), `quest-start` (doesn't ask) and `quest-finish` (gives the reward
if the quest is ready). Conditions can ask for a `quest` that `questIs` `NEW`, `ACTIVE`, `READY` or `DONE`, and an answer
in a `choice` can have such a `when`. The name of a character is gold while there is a quest to get or to hand in.
The editor doesn't show quests yet.

## Terrain

`demo/tiles/tiles.json` says how each map character is drawn, per theme. The kinds of tile are explained in
`TileSet`. A map names its `theme`, which needs a style for every character the map uses. The `landmarks` in the same file
are the symbols on the map of the world. Where the pictures come
from, and their licences, is in [ASSETS.md](ASSETS.md).

## Figures

`demo/figures/figures.json` gives every unit and character on a map its picture, by id. The layout of a
sheet is explained in `FigureSet`.

## Balance

An encounter's level is the party level it is made for. `DemoContentTest` lets the computer play every
encounter 300 times at that level and fails when normal fights are won less than 83% or more than 97%
of the time, or the boss less than 50% or more than 70%. A new encounter needs a target there too.
The computer fights without items. Beginners wear what they start the game with, trained heroes the latest weapons
and shields of their level.
