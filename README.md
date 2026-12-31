# RPG Engine

A Java 25 engine for tile-based RPGs with turn-based battles on the map. Linux is the only packaged
platform for now.

| Module | What it does |
|---|---|
| `rpg-core` | Rules, battles, AI, maps, scripts and content loading. No graphics. |
| `rpg-desktop` | The libGDX client, and the demo content in `src/main/resources/demo`. |
| `rpg-editor` | The JavaFX editor for the content. Uses the core, but not the client. |

## Build and run

```bash
./mvnw package                                # build and test
java -jar rpg-desktop/target/app/rpg-desktop.jar
./package-linux.sh                            # self-contained app in dist/, needs no Java
./editor.sh                                   # editor for the demo content; takes another folder too
```

Scripted playthrough in a hidden window, which saves screenshots (needs a display):

```bash
java -cp rpg-desktop/target/app/rpg-desktop.jar:rpg-desktop/target/test-classes \
  dev.rpgengine.desktop.PlaythroughSmoke /absolute/output/folder
```

## Controls

| Key | Where | What it does |
|---|---|---|
| Arrows or WASD | Everywhere | Walk, move the cursor, choose in menus |
| Enter or Space | Everywhere | Talk, open chests, confirm |
| Escape or Backspace | Menus and battle | Go back; in battle, pick another spot or take the move back |
| F1 | Everywhere | Show the keys |
| I | Walking | Items and equipment |
| K | Walking | Skills: spend skill points |
| F5 / F9 | Walking | Save / load |
| F2 | Walking | Test arena |
| Tab | Battle | End your turn |
| Enter on empty ground | Battle | Go to the next hero who can act, or escape the battle |
| Hold Enter or Space | Battle | Speed up the animations |
| Left / Right | Shop, arena | Switch between buying and selling; change a setting |

There is one save, in `~/.local/share/rpg-engine/save.json` (or under `$XDG_DATA_HOME`). After a defeat
the game goes back to it. Arena battles don't touch the current game; Escape leaves them.

## Rules

- Teams alternate. A unit may reposition freely within its movement area until it acts, once. Escape
  from the menu picks another spot; Escape again takes the move back.
- Speed widens the movement area and adds to defence.
- Attacks from behind always hit. From the side they can miss. From the front they can also be evaded.
- Damage is attack minus defence, at least 1. Skills never miss.
- Intelligence is added to the damage and healing of a hero's or monster's spells, not to battle items.
- `DRAINING` heroes refill their resource by draining enemies with skills, `SLAYING` heroes from kills.
  Draining `blank` units gives nothing.
- All balance formulas are in `Stats`; everything else is data.
- Escaping always works, except from groups marked `inescapable`. The party steps back and keeps its
  condition; the enemies recover, but don't get back what was stolen.
- Beaten groups are back when the party returns from another map, except those marked `once`.
- `experience` and `money` are for level 1; each further level of the group adds 10%.

## Items

| Kind | What it does |
|---|---|
| `CONSUMABLE` | Heals, restores or cures one ally within 2 tiles, or any hero between battles |
| `BATTLE` | Sets off a skill for free, in battle only |
| `BOOST` | Makes one hero stronger for good, between battles only |
| `EQUIPMENT` | Worn as `WEAPON`, `HEAD`, `BODY` or `BOOTS`; `users` limits who can wear it |

- Bonuses from all equipment and boosts add up.
- Using an item or stealing takes the hero's action. Items run out for good, even in a battle.
- A unit with `canSteal` can take what an adjacent enemy `carries`, once. The chance is 15 points better
  from the side and 35 from behind.
- `drops` are rolled when the battle is won. A script gives items with the `give` command; a chest is a
  character whose second page has another `look`.

## Money and shops

- Enemies are worth `money`. An item's `price` is what shops ask; they pay half of it. Items without a
  price can't be traded.
- The `shop` command opens a shop with the listed `stock`, so what is for sale depends on the character and
  the page. A page can wait for a won battle with `"switchOn": "defeated:<enemy group>"`.

## Game data and the editor

| File | What is in it |
|---|---|
| `game.json` | Start, rules, maps, characters and scripts. Edited by hand; may have comments. |
| `spells.json`, `items.json`, `heroes.json`, `monsters.json`, `statuses.json` | Edited with the editor or by hand |

The editor shows mistakes while you type and saves only without any. Ctrl+S
saves, Ctrl+Z and Ctrl+Y undo and redo. It writes only files whose content changed, never one that something
else changed in the meantime, and drops comments from those it writes. What is still in use can't be deleted.
An id stays the same when the name changes. Run `./package-linux.sh` to get the changes into the packaged game.

Who is in the party at the start and which monsters stand where is still in `game.json`. A hero or monster
without a picture in `demo/figures/figures.json` looks like the `fallback` there.

"Test fight" lets the computer fight a battle up to 1000 times with the data as it is on the screen, saved or
not, and shows how often the party wins. The same data always gives the same result. The heroes wear nothing
and, unless told otherwise, have spent their level's skill points on the spells listed first.

## Abilities

Monsters get harder with their level mostly through `health` in their `growth`, which is extra HP without the
defence that vitality brings, and by coming in bigger groups.

Spells and items are lists of `abilities`. Each has a `type` and a value per level, such as
`"amount": [16, 26, 38, 52]`; a single number is the same at every level. The types are explained in
`Ability`, and the data is refused if one is used where it can't work:

| Used by | Types |
|---|---|
| Spells | `DAMAGE`, `HEAL`, `RESTORE`, `STATUS`, `CURE`, `DRAIN` (RP), `LEECH` (HP), `DISPEL`, `DEATH` |
| Consumables | `HEAL`, `RESTORE`, `CURE` |
| Battle items | `CAST` a spell at a fixed level |
| Equipment, boosts | `BONUS`, `RESISTANCE`, `STATUS_RESISTANCE` |
| `onHit` of equipment and units | `DAMAGE`, `STATUS` |

Heroes get skill points for levelling up (`skillPoints`): 1 each, but 10 for reaching level 10, 20 and 30.
A spell's `points` say what each level costs, 1 if left out. A hero's spell at level 0 has to be learned.

The `ultimateSkill` is only for heroes. Points can't buy it: the script command `teach` gives it to them.
To try it before that, set "Skills" in the test arena to everything.

### Shapes

A spell's `shape` says which tiles it covers, its `size` per level how many. Every shape covers the aimed
tile. It doesn't matter whether there are walls in between.

| Shape | Size | Tiles |
|---|---|---|
| `SINGLE` | none | The aimed tile |
| `BOX` | 1 to 3 | 3 is centred on the aimed tile; 2 has it as the corner nearest to the caster |
| `CROSS` | 0 to 4 | Everything within that many steps, so 2 is a diamond five tiles wide |
| `LINE` | 1 to 5 | From the aimed tile straight on away from the caster |
| `ROW` | 1 to 5 | Side by side, centred on the aimed tile and across the caster's view |

A spell for enemies with range 0 is centred on the caster.

### Elements

`PHYSICAL`, `FIRE`, `THUNDER`, `ICE` and `HOLY` damage is reduced by the target's flat resistance. A unit with
the element among its `weaknesses` takes half of the unreduced damage on top. Two are special:

- `LIFE` ignores resistance and defence, but does nothing to units marked `blank`.
- `OMNI` belongs to the `ultimateSkill`. A weakness to any element counts as a weakness to it.

### Statuses

A status can change health every turn, prevent acting, moving or casting, make attacks from the front and
side miss (`missesUnlessBehind`), and carry `BONUS` and resistance abilities, negative ones included. It can
also be a ward: `nullifies` names an element that does no damage, `prevents` the statuses it ends and keeps
away. `buff` marks the good ones. All of them end with the battle.

A spell causes a status with a `chance` per level; 0 means not yet at that level. A status can have `levels` of
its own, with one value each in its abilities; the spell's `strength` picks one. `DEATH` kills at once, except
units that are `blank` or `deathless`.

## Maps, doors and gates

- A map's `exits` lead to another map as soon as the party stands on them. `to` is where it arrives, and
  must not be an exit itself.
- `counters` are the solid characters the party can talk across, like the one in the shop.
- When a map is removed or renamed, `movedMaps` says where saves made there continue.
- An inn is a script: an `if` with `"when": {"moneyAtLeast": 20}`, then `pay` and `heal`.

## Terrain

`demo/tiles/tiles.json` says how each map character is drawn, per theme. The kinds of tile are explained in
`TileSet`. A map needs a theme there, with a style for every character it uses. Where the pictures come
from, and their licences, is in [ASSETS.md](ASSETS.md).

## Figures

`demo/figures/figures.json` gives every unit and character on a map its picture, by id. The layout of a
sheet is explained in `FigureSet`.

## Balance

An encounter's level is the party level it is made for. `DemoContentTest` lets the computer play every
encounter 300 times at that level and fails when normal fights are won less than 83% or more than 97%
of the time, or the boss less than 50% or more than 70%. A new encounter needs a target there too.
The computer fights without items or equipment.
