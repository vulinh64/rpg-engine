# Plan: JSON mods

Status: **planned, nothing built yet** (31 December 2026). Written so that a new session can start from this file alone.
Delete it, or move what is still open to the README, once the steps are done.

## Goal

Players change or extend the game by dropping JSON files into a folder, without touching the game's own data. The idea
came from the owner of the project: a prefix, then `_`, then the name of the original file, to replace things or add to
the vanilla game. The details below are a proposal; the ones under "Open questions" were not discussed.

Mods are data only. They can't run programs.

## What a mod looks like

```
~/.my-rpg/mods/
  hardmode_monsters.json
  hardmode_items.json
  hardmode_game.json          changes general settings
  maps/hardmode_town.json     changes the town
  maps/hardmode_crypt.json    adds a map called "crypt"
```

- The mod's name is everything before the **first** `_`: letters, digits and `-`. Files with the same prefix are one mod.
  Map ids may contain `_` themselves, so only the first one counts.
- After the prefix comes the name of a data file: `game.json` or one of `ContentFile`. In `maps/` it's a map's id.
- A file that fits neither is a mistake of that mod, so that a typo doesn't go unnoticed.
- The folder is next to `data`, not inside it: an edited `data` folder no longer gets updates (`InstalledContent`).

## How it is merged

| In the mod | Result |
|---|---|
| An entry with a known `id` | Only the fields it names change |
| An entry with a new `id` | Added at the end |
| `"replace": true` | The whole entry is replaced |
| `"remove": true` | The entry is removed; a mistake if there is none |

```json
[
  {"id": "tonic", "price": 40},
  {"id": "healing-vial", "remove": true}
]
```

(The second line only shows the form. The party starts with healing vials, so removing them alone would be refused.)

Rules, the same at every depth:

1. Object onto object: field by field.
2. List onto list, if every entry on both sides is an object with an `id`: entry by entry, as in the table. This covers
   the characters (`npcs`) and monster groups (`enemies`) of a map. An empty list in the game counts as such a list.
3. Everything else replaces the old value: numbers, texts, map `rows`, `exits`, `pages`, `abilities`, a hero's `skills`.
4. An explicit `null` removes the field, which gives it its default.

Special cases:

- `replace` and `remove` are taken out before the data is read, because unknown fields are mistakes (`Json.builder()`).
  No record has fields with these names; check that again before building.
- A map file whose id isn't in the `maps` of `game.json` adds that map to the list. Mods don't edit the list itself:
  `maps` in a `<prefix>_game.json` is a mistake.
- A changed map needs an `id` neither inside the file nor anywhere else: it's called like its file.
- `"remove": true` at the top of a map file removes the map.

## Order and mistakes

- Mods apply in alphabetical order of their names, ignoring case; the last one wins. Names like `10-hardmode` set the order.
- For each mod: merge all its files into a copy, read it, and run `ContentLoader.problems`. Without problems the copy
  is the base for the next mod. With problems the whole mod is skipped and the previous state stays.
  All files of a mod are merged before the check, since they may refer to each other.
- So a mod that builds on another must come after it, and is skipped if the other one is.
- A mod never stops the game from starting. The base is the player's `data`, or the built-in data if that is broken.
- The title screen says how many mods were skipped; the Mods page says which and why; the log has every problem.

## Saves

Saves refer to maps, items and heroes by id. `Snapshot.restore` refuses a save with an unknown map, item or hero, and
the player only sees "Loading failed". Unknown effects and ailments are dropped.

- `SaveGame` gets `List<String> mods`: the names of the mods in use, in order. Null (older saves) becomes empty, so
  `FORMAT` stays 1.
- Before loading, compare it with the mods in use. If any is missing, name it and ask for a second Enter, as
  `TitleScreen` does for unsaved progress. Extra mods need no warning.
- If loading then fails, show the reason from the `SaveException`. The save file isn't changed by trying.

## Steps

### 1. Loading, merging, checking

- `core/content/ModMerge`: the merge rules on Jackson trees, without files. Must not change its inputs.
- `core/content/Mods`: finds the files in a folder, groups them into mods, applies them one after the other.
  Result: the `GameContent`, the names of the mods in use, and the skipped ones with their problems.
- `ContentLoader.read` builds one tree and then turns it into `GameContent`. Split it there, so that mods work on the
  tree in between.
- `RpgGame.create`: after choosing the base data, apply the mods in `home.resolve("mods")`. A missing folder means none.
- An example mod in the README's section about mods, and the same one as a test, so that the example stays correct.

Tests: every row and rule above; a new map with an exit leading to it from a changed map; two mods changing the same
field; a broken mod between two good ones; files that aren't valid JSON; a wrong file name; no folder; all fields and
comments the game's own files may use.

### 2. The Mods page and saves

- "Mods" in the main menu, between "Debug mode" and "Exit". The panel in `TitleScreen.draw` has a fixed height for
  three entries, and `PlaythroughSmoke` and `confirm()` count on their order.
- The page lists all mods: on, off, or skipped with the reason. Enter switches one on or off.
- What is off is kept in `~/.my-rpg/mods.json`. New mods are on.
- Switching reloads the content. A game in progress holds the old content, so either ask first and end it, as the menu
  already does, or only allow switching when none is in progress.
- The save changes from above.

Tests: `mods.json` survives a restart; a deleted mod in it does no harm; saves with and without `mods`; the warning.
Add the page and a skipped mod to `PlaythroughSmoke`.

### 3. Later, not planned in detail

- Pictures and tiles in mods. Until then a new monster or hero looks like the `fallback` of
  `demo/figures/figures.json`, and new maps can only use tiles that exist.
- The editor saves changes as a mod instead of into the data.
- Mods as folders or zip files with a name, author and version.

## Open questions

- Is changing only the named fields the right default? The first idea was "replace or add"; replacing whole entries by
  default would be simpler, but every mod would undo the changes of the mods before it.
- Should the lists without ids (`pages`, `exits`, shop `stock`) get a way to add to them? Common for shops: without it,
  a mod that sells one new item has to repeat the shopkeeper's `pages`, and two such mods can't be combined.
- One save for everything, or one for each set of mods?

## Working on this project

- Java 25, Maven: `./mvnw -o verify` builds and tests; `./package-linux.sh` also makes the game in `dist/`.
- Modules: `rpg-core` (rules and data, no graphics), `rpg-desktop` (the game), `rpg-editor` (JavaFX).
- Start on a new branch from `main`. Commit, merge and push only when asked.
- Nothing from the original game (Vampires Dawn: Deceit of Heretics): no texts, names, maps, art, music or numbers.
- Relevant code: `ContentLoader`, `ContentFile`, `ContentValidator`, `InstalledContent` in `core/content`; `SaveGame` in
  `core/save`; `Snapshot` in `core/world`; `RpgGame`, `TitleScreen` in the desktop module.
- `README.md` has the format of the data files.
