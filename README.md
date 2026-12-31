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

## Rules

- Teams alternate. Each unit may move once, then act once.
- Attacks from behind always hit. From the side they can miss. From the front they can also be evaded.
- Damage is attack minus defence, at least 1. Skills never miss; elemental resistance is flat.
- `FEEDING` heroes refill their resource by draining victims, `SLAYING` heroes from kills.
- Killing a villager raises the `notoriety` variable, which scripts can check.
- All balance formulas are in `Stats`; everything else is data.
