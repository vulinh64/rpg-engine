---
name: play-rpg-engine
description: Play the RPG Engine game through its MCP server "rpg-engine" (tools look, press, go_to, picture, close). Use when the user wants an agent to play, try out or test the game, fight a battle, finish a quest, or join the game they have open.
---

# Play RPG Engine

A tile-based role-playing game with turn-based battles on the map. You play it as a person would, with keys.

## Before you start

- The tools come from the MCP server `rpg-engine`. If they are missing, ask the user to open "MCP" in the game's main
  menu, choose "Copy the setup", add that to your MCP settings and restart you.
- Call `look` first. If it says `game: "the user's own, with their save"`, you are in the user's window:
  - Ask before you press F5 (it replaces their only save), load with F9, or start a new game.
  - Ask before you spend much money or many skill points, unless they let you play freely.
  - The user can press keys too. If something isn't where you left it, `look` again.
- Otherwise the game runs in a window of your own, with your own save. Do there what you like.
- If a call says that the game was closed or MCP was turned off, stop and ask. The next call would open a game of your
  own.

## Tools

| Tool | Use |
|---|---|
| `look` | Everything on the screen. Use it at the start and when you have lost track. |
| `press` | Keys in order, such as `["Down*2", "Enter"]`. Repeats end early if another screen comes up. |
| `go_to` | Walking: to a tile, or next to a person or thing. Battle: moves the cursor. |
| `picture` | An image. Only needed to judge how something looks. |
| `close` | Ends your own game; unsaved progress is lost. Leaves the user's game open. |

Answers are in TOON: `name[3]{a,b}:` starts a table of 3 rows with the columns a and b. `press` and `go_to` leave out
tables that haven't changed, so a missing table means "as before".

- `screen`: where you are, such as Title, World, Battle, Party.
- `text`: what is written on the screen, line by line. `*` marks what is chosen or stands out.
- `rows`: the map. `#` is blocked, `.` is free. x counts to the right (`a` is 10, `b` is 20 in the first row), y down.
- When walking, `N` is a person or thing, `E` enemies, `X` a way out. Tables list them with their places.
- In battle, `A`-`Z` are heroes, `a`-`z` enemies, and `+` tiles you can pick. Letters stay the same all battle.

## Walking

- `go_to` a person or chest, then Enter to talk or open. While `talking` is true, Enter goes on. Before you press Enter
  on a choice, check which answer has the `*`.
- `quest: true` marks people who matter for a quest. J lists the quests, M shows on the world map where they go on.
- I opens items and equipment, K skills, F1 all keys. Put on new equipment and spend skill points between battles.
- In menus, read the `*` after every step. Don't send a long chain of keys through a menu you haven't seen yet.
- `go_to` walks around enemies if it can. Touching a group starts the battle.
- Heal and save before a boss. After a defeat the game goes back to the last save.

## Battle

Your whole team acts, then the enemies. Each hero can walk and then act once per turn. `task` says what the game waits
for.

1. `go_to` a hero whose `ready` is true, then Enter.
2. `go_to` a `+` tile, then Enter. To stay, press Enter on the hero's own tile.
3. In the menu choose Attack, Spell or Item with Up and Down, then Enter. Spells and items open a list first.
4. The cursor starts where the action hits the most. `text` shows the expected damage and "(defeats)". Move the cursor
   with `go_to` if you want another target, then Enter. Escape goes back.
5. When all have acted, the turn ends by itself. Tab ends it early.

What wins battles:

- Hold a gap of one tile with your toughest hero and let the others fight from behind. Few enemies can then attack.
- Start with area spells while the enemies stand close together, then finish off the wounded ones. An enemy with 1 HP
  hits as hard as a healthy one.
- Spells never miss and ignore defence, so use them on armoured enemies. Normal attacks can miss, except from behind.
- Before you walk, check that the hero can reach a target from there, and who can reach the hero.
- Battle items let a hero help who can't reach anybody.
- Flee works everywhere except against some bosses and in special fights.

## When you are done

Tell the user what happened: quests, level, money, points you spent, and whether the game is saved. If it isn't, say
that F5 saves it and what it would replace.
