# Plan: JSON mods

Status: **steps 1 and 2 are built, step 3 is open** (2 January 2027). Written so that a new session can start from this
file alone.
Delete it, or move what is still open to the README, once the steps are done.

## Goal

Players change or extend the game by dropping a folder with JSON files into `mods`, without touching the game's own
data.

Decided by the owner of the project: JSON only for now; a mod replaces things or adds to the vanilla game; each mod has
a folder of its own with a `mod-info.json`, in which `id` and `description` are required; `mods/mods.json` decides the
load order, so that modders' scripts can edit it; it starts blank, and as long as it is, no mod loads. The rest is a
proposal. The first idea, a prefix in file names (`hardmode_items.json`), is replaced by the folders.

Mods are data only. They can't run programs.

## What a mod looks like

```
~/.my-rpg/mods/
  mods.json                   which mods are on, in load order
  hardmode/
    mod-info.json             required: what the mod is
    monsters.json
    items.json
    game.json                 changes general settings
    maps/town.json            changes the town
    maps/crypt.json           adds a map called "crypt"
  newitems/
    mod-info.json
    items.json
```

- The folder can have any name. What counts is the `id` in `mod-info.json`.
- Inside, files are called like the game's own: `game.json`, one of `ContentFile`, or `maps/<id>.json`. All are
  optional.
- Any other `.json` file is a mistake of that mod, so that a typo doesn't go unnoticed. Other files, such as a readme or
  an install script, are ignored.
- `mods` is next to `data`, not inside it: an edited `data` folder no longer gets updates (`InstalledContent`).

## `mod-info.json`: what a mod is

```json
{
  "id": "hardmode",
  "description": "Stronger monsters and dearer potions."
}
```

- Both fields are required and can't be blank. A folder without a valid `mod-info.json` is never loaded; the Mods page
  shows it by its folder's name, with the reason.
- `id`: letters, digits, `-` and `_`. `mods.json` and saves refer to it, so it has to stay the same in new versions.
- `description`: one or two sentences for the Mods page.
- If two folders have the same `id`, neither is loaded, and both are named. Picking one would be a guess.
- Other fields are ignored, unlike in the game's data, so that `author`, `version` and so on can come later without
  breaking older versions of the game.

## `mods.json`: which mods, in which order

```json
["hardmode", "newitems"]
```

- It lists the `id`s of the mods. Only those are loaded, from first to last; the last one wins. A mod that isn't listed
  is off, so without content in this file nothing loads, however many folders there are.
- The game creates the folder and the file at start if they are missing, with `[]`: the vanilla game. A file without
  any content means the same and isn't a mistake.
- It's a plain list so that a script can add its mod at the end in one step.

Scripts must not be able to break the game:

| In `mods.json` | What happens |
|---|---|
| An `id` that no mod has | Skipped and reported; the others load |
| An `id` twice | The first one counts |
| An entry that isn't a valid `id`, such as a number or `../data` | Skipped and reported |
| Not a JSON list | No mods are loaded, the player is told, and the file is left as it is |

The game itself writes the file only when the player changes something on the Mods page. It then reads it again first,
so that it doesn't undo what a script did meanwhile, keeps `id`s whose mod is missing, and replaces the file in one step
like `SaveFile.write`. It writes no comments, since many tools can't read them. Changes by scripts count from the next
start of the game.

An install script, to go into the README. Running it twice is harmless:

```sh
cd ~/.my-rpg/mods
[ -s mods.json ] || echo '[]' > mods.json
jq 'if index("hardmode") then . else . + ["hardmode"] end' mods.json > mods.json.new && mv mods.json.new mods.json
```

## How it is merged

| In the mod | Result |
|---|---|
| An entry with a known `id` | Only the fields it names change; the others keep the value they had |
| An entry with a new `id` | Added at the end; fields left out get the engine's default, as in the game's own files |
| `"replace": true` | The whole entry is replaced |
| `"remove": true` | The entry is removed; a mistake if there is none |

```json
[
  {"id": "tonic", "price": 40},
  {"id": "healing-vial", "remove": true}
]
```

(The second line only shows the form. The party starts with healing vials, so removing them alone would be refused.)

"The value they had" is that of the vanilla game or of a mod loaded before. It is not the engine's default: the first
line above must not leave the Tonic without its name and effect.

Rules, the same at every depth:

1. Object onto object: field by field.
2. List onto list, if every entry on both sides is an object with an `id`: entry by entry, as in the table. This covers
   the characters (`npcs`) and monster groups (`enemies`) of a map. An empty list in the game counts as such a list.
3. The `stock` of a shop: items that aren't in it yet are added at the end, the others stay as they are. A mod that wants
   to sell less uses `"replace": true` on the shop.
4. Everything else replaces the old value: numbers, texts, map `rows`, `exits`, `pages`, `abilities`, a hero's `skills`.
5. An explicit `null` removes the field, which gives it its default.

Special cases:

- `replace` and `remove` are taken out before the data is read, because unknown fields are mistakes (`Json.builder()`).
  No record has fields with these names; check that again before building.
- A map file whose id isn't in the `maps` of `game.json` adds that map to the list. Mods don't edit the list itself:
  `maps` in a mod's `game.json` is a mistake.
- A map file has no `id` inside: the map is called like its file.
- `"remove": true` at the top of a map file removes the map.

### Shops

Today the goods are part of the shopkeeper's conversation, `{"do": "shop", "stock": [...]}` in a map file, where a mod
can't reach them without repeating the conversation. So shops get a file of their own first, `shops.json`:

```json
[
  {"id": "merchant", "stock": ["healing-vial", "healing-potion", "tonic"]}
]
```

The script then says `{"do": "shop", "shop": "merchant"}`. A mod that sells one more item needs only this in its
`shops.json`, and several such mods can be combined:

```json
[
  {"id": "merchant", "stock": ["crypt-key"]}
]
```

The demo needs three shops: the merchant before and after the road is free (two different stocks), and the trader in
the cave.

## Mistakes in a mod

- For each mod: merge all its files into a copy, read it, and run `ContentLoader.problems`. Without problems the copy
  is the base for the next mod. With problems the whole mod is skipped and the previous state stays.
  All files of a mod are merged before the check, since they may refer to each other.
- So a mod that builds on another must be listed after it, and is skipped if the other one is.
- A mod never stops the game from starting. The base is the player's `data`, or the built-in data if that is broken.
- The title screen says how many mods were skipped; the Mods page says which and why; the log has every problem.

## Saves

Saves refer to maps, items and heroes by id. `Snapshot.restore` refuses a save with an unknown map, item or hero, and
the player only sees "Loading failed". Unknown effects and ailments are dropped.

- `SaveGame` gets `List<String> mods`: the `id`s of the mods in use, in order. Null (older saves) becomes empty, so
  `FORMAT` stays 1.
- There is one save for everything, and it warns (decided by the owner): before loading, compare it with the mods in use.
  If any is missing, name it and ask for a second Enter, as `TitleScreen` does for unsaved progress. Extra mods need no warning.
- If loading then fails, show the reason from the `SaveException`. The save file isn't changed by trying.

## Steps

### 1. Loading, merging, checking

Done. What differs from the text below and above: `core/content/ModFiles` reads a mod's folder; a map names its `theme` in
its own file, because `tiles.json` listed the maps and a mod's map would have crashed the game; `Mods` takes a check from
the client, which refuses maps it can't draw; an object with a `type` or `do` is replaced as a whole, since its fields
depend on it; hidden files in a mod are ignored. The example is in `example-mods/new-crypt`, and part 3 of
`PlaythroughSmoke` plays it.

- First, without any mods: `shops.json` as a new `ContentFile`, the `shop` command with a shop's `id`, checks for both in
  `ContentValidator`, and the demo's three shops moved there. Nothing may change for the player.
- `core/content/ModMerge`: the merge rules on Jackson trees, without files. Must not change its inputs.
- `core/content/ModList`: reads and writes `mods.json`, with the rules above.
- `core/content/ModInfo`: a record with `id` and `description`, read from `mod-info.json`.
- `core/content/Mods`: finds the folders with their `ModInfo`, and applies the listed mods one after the other.
  Result: the `GameContent`, the `id`s of the mods in use, and the skipped ones with their problems.
- `ContentLoader.read` builds one tree and then turns it into `GameContent`. Split it there, so that mods work on the
  tree in between.
- `RpgGame.create`: after choosing the base data, apply the mods in `home.resolve("mods")`, which it creates if needed.
- An example mod in the README's section about mods, and the same one as a test, so that the example stays correct.

Tests: every row and rule above; a new map with an exit leading to it from a changed map; two mods changing the same
field; a broken mod between two good ones; files that aren't valid JSON; a wrong file name; no `mods` folder; a mod that
isn't listed; the listed order, also when it isn't alphabetical; every row of the `mods.json` table; an empty
`mods.json` with mods in the folder; `mod-info.json` missing, without `id` or `description`, with a blank one, with
extra fields; two mods with the same `id`; a folder called differently from its `id`; all fields and comments the game's
own files may use.

### 2. The Mods page and saves

Done, in `ModsScreen`. Left and right change the order. The page can be opened during a game; the first change warns that
it ends the game. A save with missing mods, or one that can't be loaded, leads to the main menu, which says why; F9 there
tries again. The page refuses to write a `mods.json` it couldn't read.

- "Mods" in the main menu, between "Debug mode" and "Exit". The panel in `TitleScreen.draw` has a fixed height for three
  entries, and `PlaythroughSmoke` and `confirm()` count on their order.
- The page lists all mods with `id` and `description`: on, off, or skipped with the reason. Enter switches one on or
  off, which adds it at the end of `mods.json` or takes it out. Two more keys move it up or down.
- A new folder is off until it's switched on here or listed by a script.
- Switching reloads the content. A game in progress holds the old content, so either ask first and end it, as the menu
  already does, or only allow switching when none is in progress.
- The save changes from above.

Tests: switching and moving is still there after a restart; what a script added meanwhile isn't lost; saves with
and without `mods`; the warning. Add the page and a skipped mod to `PlaythroughSmoke`.

### 3. Later, not planned in detail

- Pictures and tiles in mods. Until then a new monster or hero looks like the `fallback` of
  `demo/figures/figures.json`, and new maps can only use tiles that exist.
- The editor saves changes as a mod instead of into the data.
- Mods as zip files; more fields in `mod-info.json`: title, author, version, the mods it needs.

## Open questions

- Should `exits` and `pages` get a way to add to them too? For now they are replaced as a whole.

## Working on this project

- Java 25, Maven: `./mvnw -o verify` builds and tests; `./package-linux.sh` also makes the game in `dist/`.
- Modules: `rpg-core` (rules and data, no graphics), `rpg-desktop` (the game), `rpg-editor` (JavaFX).
- Start on a new branch from `main`. Commit, merge and push only when asked.
- Nothing from the original game (Vampires Dawn: Deceit of Heretics): no texts, names, maps, art, music or numbers.
- Relevant code: `ContentLoader`, `ContentFile`, `ContentValidator`, `InstalledContent` in `core/content`; `SaveGame` in
  `core/save`; `Snapshot` in `core/world`; `RpgGame`, `TitleScreen` in the desktop module.
- `README.md` has the format of the data files.
