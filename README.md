# RPG Engine

A Java 25 engine for tile-based RPGs with turn-based battles on the map. Linux is the only packaged
platform for now.

| Module | What it does |
|---|---|
| `rpg-core` | Rules, battles, AI, maps, scripts and content loading. No graphics. |
| `rpg-desktop` | The libGDX client, and the demo content in `src/main/resources/demo/game.json`. |

## Build and run

```bash
./mvnw package                                # build and test
java -jar rpg-desktop/target/app/rpg-desktop.jar
./package-linux.sh                            # self-contained app in dist/, needs no Java
```

Scripted playthrough in a hidden window, which saves screenshots (needs a display):

```bash
java -cp rpg-desktop/target/app/rpg-desktop.jar:rpg-desktop/target/test-classes \
  dev.rpgengine.desktop.PlaythroughSmoke /absolute/output/folder
```

## Controls

Arrows or WASD to move, Enter or Space to confirm, Escape to cancel, Tab to end your battle turn.
While walking, F5 saves and F9 loads. There is one save, in `~/.local/share/rpg-engine/save.json`
(or under `$XDG_DATA_HOME`). After a defeat the game goes back to it.
I opens the party's items and equipment.

F2 opens the test arena: pick enemies, levels and a map, and fight without touching the current game.
Escape leaves an arena battle. Holding Enter speeds up the animations in any battle.

## Rules

- Teams alternate. A unit may reposition freely within its movement area until it acts, once. Escape
  from the menu picks another spot; Escape again takes the move back.
- Speed widens the movement area and adds to defence.
- Attacks from behind always hit. From the side they can miss. From the front they can also be evaded.
- Damage is attack minus defence, at least 1. Skills never miss; elemental resistance is flat.
- `DRAINING` heroes refill their resource by draining enemies with skills, `SLAYING` heroes from kills.
- All balance formulas are in `Stats`; everything else is data.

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
