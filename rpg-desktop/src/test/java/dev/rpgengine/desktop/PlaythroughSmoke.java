package dev.rpgengine.desktop;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import dev.rpgengine.core.grid.GridPos;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Plays the real client in a hidden window with scripted key presses and saves screenshots. Needs a
 * display, so it is run by hand and not as a unit test. Arguments: the output folder, and 1, 2 or 3
 * to play only that part, so they can run at the same time in folders of their own. The third plays
 * the example mods and has to be started from the project's folder.
 *
 * <p>Steps: a key name presses that key for one frame, {@code NAME*n} holds it for n frames, {@code
 * wait*n} waits, {@code shot:name} saves a picture, {@code expect:Name} fails unless that screen is
 * showing, {@code at:x,y} and {@code map:id} fail unless the party is there, {@code money:n} fails
 * unless it has that much, {@code experience:n} gives everyone experience, {@code coins:n} gives
 * the party money, {@code poison} poisons everyone in the save, {@code switch:name} turns a switch
 * on, {@code item:id} gives one item, {@code goto:map,x,y} puts the party somewhere, {@code
 * mods:a,b} fails unless these are in use.
 */
public final class PlaythroughSmoke extends ApplicationAdapter {

  /** Enough turns for the enemies to defeat heroes who do nothing. */
  private static final int IDLE_TURNS = 40;

  private static final List<String> FIRST_HALF =
      Stream.of(
              talkAndSave(),
              partyMenu(),
              shop(),
              inn(),
              skills(),
              arenaBattle(),
              shapes(),
              storyBattle(),
              idleTurns(),
              reload())
          .flatMap(List::stream)
          .toList();

  private static final List<String> SECOND_HALF =
      Stream.of(
              // Where the first half ends: next to the villager, with a save.
              List.of(
                  "wait*2", "Enter", "wait*2", "Right*2", "wait*15", "at:12,8", "F5", "wait*2"),
              quests(),
              colosseum(),
              debugMode(),
              poisoned())
          .flatMap(List::stream)
          .toList();

  /** Goes down into the crypt of the example mod, and sees what it adds to the shop. */
  private static final List<String> MODDED =
      Stream.of(modsPage(), crypt(), saveWithoutItsMod()).flatMap(List::stream).toList();

  /** Switches the mod off and on, which puts it behind the missing one, and moves it back. */
  private static List<String> modsPage() {
    return List.of(
        "wait*2", "expect:TitleScreen", "shot:20-left-out", "Down", "wait*1", "Down", "wait*1",
        "Enter", "wait*2", "expect:ModsScreen", "mods:new-crypt", "shot:21-mods",
        "Down", "wait*1", "shot:21a-missing", "Down", "wait*1", "shot:21b-broken",
        "Up*1", "wait*1", "Up*1", "wait*1", "Enter", "wait*2", "mods:", "shot:21c-off",
        "Enter", "wait*2", "mods:new-crypt", "shot:21d-last", "Left", "wait*2", "shot:21e-first",
        "Escape", "wait*2", "expect:TitleScreen");
  }

  /** Loads a save from the crypt without the mod, then with it again. */
  private static List<String> saveWithoutItsMod() {
    return List.of(
        "Escape", "wait*2", "Down", "wait*1", "Down", "wait*1", "Enter", "wait*2",
        "Enter", "wait*2", "mods:new-crypt", "shot:22-ends-game", "Enter", "wait*2", "mods:",
        "Escape", "wait*2", "expect:TitleScreen", "F9", "wait*2", "expect:TitleScreen",
        "shot:22a-other-mods", "F9", "wait*2", "expect:TitleScreen", "shot:22b-cannot-load",
        "Down", "wait*1", "Down", "wait*1", "Enter", "wait*2", "Down", "wait*1",
        "Enter", "wait*2", "mods:new-crypt", "Escape", "wait*2", "F9", "wait*2",
        "expect:WorldScreen", "map:crypt", "at:5,5", "Up*40", "wait*12", "Right*40", "wait*30",
        "expect:BattleScreen", "shot:22c-guards");
  }

  /** Goes down into the crypt of the example mod, and sees what it adds to the shop. */
  private static List<String> crypt() {
    return List.of(
          "Enter", "wait*2",
          "switch:defeated:beasts", "goto:shop,4,5", "wait*2", "Up", "wait*2",
          "Enter", "wait*2", "Enter", "wait*2", "expect:ShopScreen", "Up", "wait*1",
          "shot:20a-more-goods", "Escape", "wait*3", "Enter", "wait*2",
          "goto:field,6,7", "wait*2", "Up", "wait*12", "at:6,7", "Enter", "wait*2",
          "shot:20b-stairs", "Enter", "wait*12", "map:crypt", "at:5,5", "F5", "wait*2",
          "shot:20c-crypt", "goto:cave,2,2", "wait*1", "goto:tunnels,2,2", "wait*1", "M", "wait*2",
          "shot:20e-world", "Escape", "wait*2", "F9", "wait*2", "at:5,5", "M", "wait*2",
          "expect:WorldMapScreen", "shot:20f-in-the-crypt", "M", "wait*2");
  }

  private static List<String> talkAndSave() {
    return List.of(
          "wait*2", "expect:TitleScreen", "shot:0-title", "Escape", "wait*2", "expect:TitleScreen",
          // Let programs play, and take it back.
          "Down", "wait*1", "Down", "wait*1", "Down", "wait*1", "Enter", "wait*2",
          "expect:McpScreen", "Enter", "wait*2", "shot:0a-mcp-on", "Enter", "wait*2",
          "shot:0b-mcp-off", "Down", "wait*1", "Down", "wait*1", "Enter", "wait*2",
          "shot:0c-mcp-skill", "Escape", "wait*2",
          "expect:TitleScreen",
          "Down", "wait*1", "Down", "wait*1",
          "Enter", "wait*2", "expect:WorldScreen",
          "wait*5", "shot:1-town", "M", "wait*2", "expect:WorldMapScreen", "shot:1b-world",
          "M", "wait*2", "expect:WorldScreen", "F1", "wait*2", "expect:HelpScreen", "shot:1a-help",
          "F1", "wait*2", "expect:WorldScreen",
          "Right*2", "wait*15", "Enter", "wait*2", "shot:2-dialogue",
          "Enter", "wait*2", "Down", "wait*2", "shot:3-choice",
          "Enter", "wait*2", "shot:4-answer", "Enter", "wait*5",
          // Loading brings the party back from the step it takes after saving.
          "at:12,8", "F5", "wait*2", "shot:5-saved",
          "Down*2", "wait*12", "at:12,9", "F9", "wait*2", "at:12,8", "shot:6-loaded");
  }

  /** Puts the starting cap on the first hero. */
  private static List<String> partyMenu() {
    return List.of(
        "I", "wait*2", "expect:PartyScreen", "Enter", "wait*2", "shot:6a-items",
        "Escape", "wait*1", "Down", "wait*1", "Enter", "wait*1", "shot:6a-weapon",
        "Down*1", "wait*1", "Down*1", "wait*1",
        "Enter", "wait*2", "shot:6b-choose-gear", "Enter", "wait*2", "shot:6c-equipped",
        "Escape", "wait*1", "Escape", "wait*2", "expect:WorldScreen");
  }

  /**
   * Walks through the shop's door, buys two things across the counter, sells one again, leaves by
   * the door and loads the game from before.
   */
  private static List<String> shop() {
    return List.of(
        "Up*20", "wait*12", "shot:6c-shop-front", "Up*70", "wait*12", "map:shop", "at:4,5",
        "Enter", "wait*2", "shot:6d-merchant",
        "Enter", "wait*2", "expect:ShopScreen", "Enter", "wait*1", "Down", "wait*1",
        "Enter", "wait*1", "shot:6e-buying", "Right", "wait*1", "Enter", "wait*1", "shot:6f-selling",
        "Escape", "wait*3", "expect:WorldScreen", "Down*40", "wait*12", "map:town",
        "shot:6g-outside", "F9", "wait*2", "at:12,8");
  }

  /** Spends two skill points, looks at a skill to learn and loads the game from before. */
  private static List<String> skills() {
    return List.of(
        "experience:280", "K", "wait*2", "expect:SkillScreen", "points:4", "shot:6k-skills",
        "Up", "wait*1", "shot:6k-last-skill", "Up*1", "wait*1", "Up*1", "wait*1", "Up*1", "wait*1",
        "shot:6k-passive", "Down*1", "wait*1", "Down*1", "wait*1", "Down*1", "wait*1",
        "Down", "wait*1",
        "Down", "wait*1", "Down", "wait*1", "Enter", "wait*1", "Enter", "wait*1", "points:1",
        "shot:6l-raised",
        "Down*1", "wait*1", "Down*1", "wait*1", "Down*1", "wait*1", "Down*1", "wait*1",
        "Down*1", "wait*1", "shot:6l-support",
        "Left", "wait*1", "Down*1", "wait*1", "Down*1", "wait*1", "shot:6m-learnable",
        "K", "wait*2", "expect:WorldScreen", "F9", "wait*2", "points:0");
  }

  /** Pays for a night at the inn and loads the game from before. */
  private static List<String> inn() {
    return List.of(
        "Up*2", "wait*12", "Right*85", "wait*12", "at:21,7", "shot:6h-inn-front",
        "Up*25", "wait*12", "map:inn", "at:4,7", "Up*12", "wait*12", "Right*12", "wait*12",
        "Up*2", "wait*3", "at:6,5", "money:60", "Enter", "wait*2", "shot:6i-greeting",
        "Enter", "wait*2", "shot:6i-innkeeper",
        "Enter", "wait*2", "money:10", "shot:6j-rested", "Enter", "wait*2", "Enter", "wait*2",
        "Down*2", "wait*12", "at:6,6", "F9", "wait*2", "map:town", "at:12,8", "money:60");
  }

  private static List<String> arenaBattle() {
    return List.of(
          "F2", "wait*2", "expect:ArenaScreen", "Right", "wait*1", "Right", "wait*1",
          "Right", "wait*1", "Down", "wait*1", "Right", "wait*1", "shot:7-arena",
          "Enter", "wait*3", "expect:BattleScreen", "shot:8-arena-battle",
          // Walk somewhere, change our mind twice, take the move back and leave.
          "Enter", "wait*2", "Left", "wait*1", "Down", "wait*1", "Enter", "wait*40",
          "Escape", "wait*2", "shot:8a-choose-again",
          "Down", "wait*1", "Enter", "wait*40", "shot:8b-repositioned",
          "Escape", "wait*2", "Escape", "wait*60", "shot:8c-taken-back",
          // Look at the items, then go back to choosing a spot.
          "Enter", "wait*2", "Up", "wait*1", "Up", "wait*1", "Up", "wait*1", "Enter", "wait*2",
          "shot:8d-items", "Escape", "wait*1", "Escape", "wait*2",
          "Escape", "wait*2", "expect:BattleScreen",
          // Turn the hero, go on to the next one and flee from its menu.
          "Enter", "wait*2", "Enter", "wait*2", "Right", "wait*1", "shot:8d-turned",
          "Up", "wait*1", "Up", "wait*1", "Enter", "wait*2", "shot:8d-next-hero",
          "Enter", "wait*2", "Up", "wait*1", "Enter", "wait*2",
          "expect:ArenaScreen", "Escape", "wait*2", "expect:WorldScreen",
          "at:12,8");
  }

  /** Aims a line and a cross in an arena battle where the heroes have mastered everything. */
  private static List<String> shapes() {
    return List.of(
        "F2", "wait*2", "expect:ArenaScreen", "Down", "wait*1", "Down", "wait*1", "Down", "wait*1",
        "Left", "wait*1", "shot:8h-all-skills", "Up", "wait*1", "Up", "wait*1", "Up", "wait*1",
        // The last encounter, the biggest map, and back to the boss for the rest.
        "Up", "wait*1", "Right", "wait*1", "Right", "wait*1", "Right", "wait*1", "Right", "wait*1",
        "Right", "wait*1", "Right", "wait*1", "Right", "wait*1", "Right", "wait*1", "Right", "wait*1",
        "Enter", "wait*3", "expect:BattleScreen", "shot:8h-late-game", "Escape", "wait*2",
        "Left", "wait*1", "Left", "wait*1", "Left", "wait*1", "Left", "wait*1",
        "Left", "wait*1", "Left", "wait*1", "Left", "wait*1", "Left", "wait*1", "Left", "wait*1",
        "Enter", "wait*3", "expect:BattleScreen", "Enter", "wait*2", "Enter", "wait*2",
        "shot:8i-menu", "Down", "wait*1", "Enter", "wait*2", "shot:8i-spells",
        "Down", "wait*1", "Down", "wait*1", "Down", "wait*1",
        "Down", "wait*1", "Down", "wait*1", "Down", "wait*1",
        "Enter", "wait*2", "shot:8k-cross", "Escape", "wait*2", "shot:8k-back-in-spells",
        // The mage stands below the fighter.
        "Escape", "wait*2", "Escape", "wait*2", "Escape", "wait*2", "Down", "wait*1",
        "Enter", "wait*2", "Enter", "wait*2", "Down", "wait*1", "Down", "wait*1",
        "Up", "wait*1", "Enter", "wait*2",
        "Down", "wait*1", "Down", "wait*1", "Down", "wait*1", "Enter", "wait*2", "shot:8j-line",
        "Escape", "wait*2", "Escape", "wait*2", "Escape", "wait*2", "Escape", "wait*2",
        "Escape", "wait*2",
        "expect:ArenaScreen", "Escape", "wait*2", "expect:WorldScreen", "at:12,8");
  }

  private static List<String> storyBattle() {
    return List.of(
          // Down the road, out through the gate and on to the beasts.
          "Down*80", "wait*12", "shot:8d-gate", "Down*50", "wait*12", "map:field",
          "shot:8d-field", "Down*150", "wait*12", "expect:BattleScreen",
          // Run away, then walk back into the same fight.
          "Left", "wait*1", "Enter", "wait*2", "shot:8e-ground-menu", "Down", "wait*1",
          "Enter", "wait*2", "expect:WorldScreen", "shot:8f-escaped", "wait*10",
          "expect:WorldScreen", "Down*2", "wait*12", "expect:BattleScreen",
          // The ground menu picks the first hero; Escape lets it go again.
          "Left", "wait*1", "Enter", "wait*2", "Enter", "wait*2", "shot:8g-next-hero",
          "Escape", "wait*2",
          // The mage, behind the fighter, reaches the beasts.
          "Up", "wait*1",
          "Enter", "wait*2", "shot:9-move",
          "Enter", "wait*2", "shot:10-menu",
          // Help in the middle of a turn changes nothing.
          "F1", "wait*2", "expect:HelpScreen", "Escape", "wait*2", "expect:BattleScreen",
          "Down", "wait*1", "Enter", "wait*2", "shot:10a-spells", "Enter", "wait*2", "shot:11-aim",
          "Enter", "wait*30", "shot:12-hit", "wait*90", "Tab", "wait*30", "shot:13-enemies-move",
          "wait*15", "shot:13a", "wait*15", "shot:13b", "wait*15", "shot:13c", "wait*15",
          "shot:13d", "wait*15", "shot:13e", "wait*15", "shot:13f");
  }

  private static List<String> idleTurns() {
    return Collections.nCopies(IDLE_TURNS, List.of("Tab", "wait*300")).stream()
        .flatMap(List::stream)
        .toList();
  }

  /** The heroes stand still until they have lost, which has to lead back to the save. */
  private static List<String> reload() {
    return List.of(
          "expect:BattleScreen", "shot:14-defeat", "Enter", "wait*2", "expect:WorldScreen",
          "map:town", "at:12,8", "shot:15-after-defeat");
  }

  /** Buys a ticket for a hopeless fight, loses it, and is back in the ring with the game going on. */
  private static List<String> colosseum() {
    List<String> enter =
        List.of(
            "experience:20000", "coins:20000", "Down*75", "wait*12", "at:12,16",
            "Right*85", "wait*12", "at:21,16", "shot:16-colosseum-front",
            "Up*10", "wait*14", "map:colosseum", "at:7,10", "Right*12", "wait*12", "at:9,10",
            "Up*2", "wait*3", "shot:16a-ring", "Enter", "wait*2", "Enter", "wait*2",
            "expect:ColosseumScreen", "Right", "wait*1", "Right", "wait*1", "Right", "wait*1",
            "Down*1", "wait*1", "Down*1", "wait*1", "Right", "wait*1", "Right", "wait*1",
            "Right", "wait*1", "Right", "wait*1", "Right", "wait*1", "Right", "wait*1",
            "Right", "wait*1", "Right", "wait*1", "Right", "wait*1", "shot:16b-choose",
            "Right", "wait*1", "Up", "wait*1", "Up", "wait*1", "Up", "wait*1",
            "shot:16c-ready", "Enter", "wait*3", "expect:BattleScreen", "money:10060",
            "shot:16d-fight", "Enter", "wait*2", "Enter", "wait*2", "Up", "wait*1",
            "Enter", "wait*2", "expect:BattleScreen", "shot:16d-no-flee",
            "Escape", "wait*2", "Escape", "wait*2", "Escape", "wait*2");
    List<String> lose =
        List.of(
            "shot:16e-lost", "Enter", "wait*3", "expect:WorldScreen", "map:colosseum",
            "money:10060", "shot:16f-after");
    return Stream.of(enter, idleTurns(), lose).flatMap(List::stream).toList();
  }

  /**
   * Sets up a rich party of the highest level from the main menu, drinks an elixir, can't replace
   * the save, and starts once more from another map.
   */
  private static List<String> debugMode() {
    return List.of(
        "Escape", "wait*2", "expect:TitleScreen", "Escape", "wait*2", "map:colosseum",
        "expect:WorldScreen", "Escape", "wait*2", "Down", "wait*1", "Enter", "wait*2",
        "expect:TitleScreen", "shot:17-warned", "Enter", "wait*2", "expect:DebugScreen",
        "shot:17a-as-new", "Left", "wait*1", "Down", "wait*1", "Left", "wait*1", "Left", "wait*1",
        "Down", "wait*1", "Left", "wait*1", "Down", "wait*1", "Left", "wait*1",
        "Down", "wait*1", "Down", "wait*1", "Right", "wait*1", "Right", "wait*1", "Up", "wait*1",
        "shot:17b-settings", "Up", "wait*1", "Up", "wait*1", "Up", "wait*1", "Up", "wait*1",
        "Up", "wait*1", "Right", "wait*1", "shot:17c-last-item",
        "Enter", "wait*2", "expect:WorldScreen", "map:town", "money:999999",
        "F5", "wait*2", "shot:17d-not-saved",
        "I", "wait*2", "Enter", "wait*1", "Down*1", "wait*1", "Down*1", "wait*1", "Down*1",
        "wait*1", "shot:17e-elixir", "Enter", "wait*1", "Enter", "wait*1", "Escape", "wait*1",
        "Escape", "wait*1", "Down", "wait*2", "shot:17f-refreshed", "Escape", "wait*2",
        "Escape", "wait*2", "Down", "wait*1", "Enter", "wait*2", "expect:DebugScreen",
        "Down", "wait*1", "Down", "wait*1", "Down", "wait*1", "Down", "wait*1", "Down", "wait*1",
        "Right", "wait*1", "Enter", "wait*2", "expect:WorldScreen", "map:shop",
        "shot:17g-other-map", "F9", "wait*2", "map:town", "money:60");
  }

  /** Walks a poisoned party to the inn, which asks for more than it has. */
  private static List<String> poisoned() {
    return List.of(
        "poison", "F9", "wait*2", "at:12,8", "Up*2", "wait*12", "Right*85", "wait*12", "at:21,7",
        "shot:18-poisoned", "I", "wait*2", "Down", "wait*1", "shot:18a-hero", "Escape", "wait*2",
        "Up*25", "wait*12", "map:inn", "Up*12", "wait*12", "Right*12", "wait*12", "Up*2",
        "wait*3", "at:6,5", "Enter", "wait*2", "Enter", "wait*2", "shot:18b-price",
        "Enter", "wait*2", "money:60",
        "shot:18c-too-poor");
  }

  /** Takes the farmer's and the innkeeper's quest, hands both in and loads the game from before. */
  private static List<String> quests() {
    List<String> farmer =
        List.of(
            "J", "wait*2", "expect:QuestScreen", "shot:15a-no-quests", "J", "wait*2",
            "expect:WorldScreen", "Enter", "wait*2", "Enter", "wait*2", "shot:15b-offer",
            "Enter", "wait*2", "Enter", "wait*2", "shot:15c-accepted",
            "M", "wait*2", "shot:15c-mark", "M", "wait*2",
            "J", "wait*2", "shot:15d-open", "switch:quest:road-south", "switch:defeated:beasts",
            "switch:ferryman-asked", "Escape", "wait*2",
            "M", "wait*2", "shot:15d-two-marks", "M", "wait*2",
            "J", "wait*2", "switch:defeated:nest", "Escape", "wait*2",
            "shot:15e-report-back", "J", "wait*2", "shot:15f-ready", "J", "wait*2",
            "Enter", "wait*2", "Enter", "wait*2", "shot:15g-finished", "money:140",
            "Enter", "wait*2");
    List<String> innkeeper =
        List.of(
            "Up*2", "wait*12", "Right*85", "wait*12", "at:21,7", "Up*25", "wait*12", "map:inn",
            "Up*12", "wait*12", "Right*12", "wait*12", "Up*2", "wait*3", "at:6,5",
            "Enter", "wait*2", "Down", "wait*1", "Enter", "wait*2", "shot:15h-tonics",
            "Enter", "wait*2", "Enter", "wait*2", "item:tonic", "item:tonic",
            "J", "wait*2", "shot:15i-counting", "item:tonic", "J", "wait*2",
            "Enter", "wait*2", "Down", "wait*1", "shot:15j-hand-in", "Enter", "wait*2",
            "money:260", "shot:15k-paid", "Enter", "wait*2", "Enter", "wait*2",
            "J", "wait*2", "shot:15l-both-done", "J", "wait*2", "F9", "wait*2", "at:12,8",
            "money:60");
    return Stream.of(farmer, innkeeper).flatMap(List::stream).toList();
  }

  private final RpgGame game;
  private final String folder;
  private final List<String> steps;

  private int step;
  private int framesLeft;
  private int key = -1;
  private boolean justPressed;

  private PlaythroughSmoke(String folder, List<String> steps) {
    this.folder = folder;
    this.steps = steps;
    this.game = new RpgGame(Path.of(folder));
  }

  public static void main(String[] args) throws IOException {
    Lwjgl3ApplicationConfiguration config = DesktopLauncher.configuration();
    config.setInitialVisible(false);
    config.disableAudio(true);
    // The time step is fixed, so running flat out changes nothing but the duration.
    config.useVsync(false);
    config.setForegroundFPS(0);
    if (args.length < 2 || args[1].equals("1")) {
      new Lwjgl3Application(new PlaythroughSmoke(args[0], FIRST_HALF), config);
    }
    if (args.length < 2 || args[1].equals("2")) {
      new Lwjgl3Application(new PlaythroughSmoke(args[0], SECOND_HALF), config);
    }
    if (args.length < 2 || args[1].equals("3")) {
      Path home = Path.of(args[0], "modded");
      DemoContent.installMods(Path.of("").toAbsolutePath(), home.resolve("mods"));
      Files.writeString(home.resolve("mods/mods.json"), "[\"new-crypt\", \"missing\"]");
      Files.createDirectories(home.resolve("mods/not-a-mod"));
      new Lwjgl3Application(new PlaythroughSmoke(home.toString(), MODDED), config);
    }
  }

  @Override
  public void create() {
    Input real = Gdx.input;
    Gdx.input =
        (Input)
            Proxy.newProxyInstance(
                Input.class.getClassLoader(),
                new Class<?>[] {Input.class},
                (_, method, args) -> {
                  if (method.getName().equals("isKeyPressed")) {
                    return args[0].equals(key);
                  }
                  if (method.getName().equals("isKeyJustPressed")) {
                    return justPressed && args[0].equals(key);
                  }
                  try {
                    return method.invoke(real, args);
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    game.create();
  }

  @Override
  public void resize(int width, int height) {
    game.resize(width, height);
  }

  @Override
  public void render() {
    justPressed = false;
    if (framesLeft == 0) {
      key = -1;
      if (step == steps.size()) {
        Gdx.app.exit();
        return;
      }
      begin(steps.get(step++));
    }
    framesLeft = Math.max(0, framesLeft - 1);
    // A fixed time step keeps the walk the same on every machine.
    game.frame(1 / 60f);
  }

  @Override
  public void dispose() {
    game.dispose();
  }

  private void begin(String action) {
    if (action.startsWith("shot:")) {
      game.getScreen().render(0);
      Pixmap picture =
          Pixmap.createFromFrameBuffer(
              0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
      FileHandle file = Gdx.files.absolute(new File(folder, action.substring(5) + ".png").getPath());
      PixmapIO.writePNG(file, picture, 6, true);
      picture.dispose();
      return;
    }
    if (action.startsWith("expect:")) {
      check(action, "expect:" + game.getScreen().getClass().getSimpleName());
      return;
    }
    if (action.startsWith("at:")) {
      GridPos pos = game.getWorld().getState().getPosition();
      check(action, "at:" + pos.x() + "," + pos.y());
      return;
    }
    if (action.startsWith("map:")) {
      check(action, "map:" + game.getWorld().map().id());
      return;
    }
    if (action.startsWith("mods:")) {
      check(action, "mods:" + String.join(",", game.getLoaded().active()));
      return;
    }
    if (action.startsWith("experience:")) {
      int amount = Integer.parseInt(action.substring(11));
      game.getWorld()
          .getState()
          .getParty()
          .forEach(
              hero ->
                  hero.gainExperience(amount, game.getWorld().getContent().experience()));
      return;
    }
    if (action.startsWith("points:")) {
      check(
          action,
          "points:" + game.getWorld().getState().getParty().getFirst().getSkillPoints());
      return;
    }
    if (action.startsWith("money:")) {
      check(action, "money:" + game.getWorld().getState().getMoney());
      return;
    }
    if (action.startsWith("coins:")) {
      game.getWorld().getState().addMoney(Integer.parseInt(action.substring(6)));
      return;
    }
    if (action.startsWith("switch:")) {
      game.getWorld().getState().setSwitch(action.substring(7), true);
      return;
    }
    if (action.startsWith("item:")) {
      game.getWorld().getState().getInventory().add(action.substring(5), 1);
      return;
    }
    if (action.startsWith("goto:")) {
      String[] place = action.substring(5).split(",");
      game.getWorld()
          .warp(place[0], GridPos.of(Integer.parseInt(place[1]), Integer.parseInt(place[2])));
      game.explore();
      return;
    }
    if (action.equals("poison")) {
      FileHandle save = Gdx.files.absolute(new File(folder, "save.json").getPath());
      String healthy = save.readString();
      String ailing =
          healthy.replaceAll("\"ailments\" : \\[ *]", "\"ailments\" : [ \"poisoned\" ]");
      if (healthy.equals(ailing)) {
        throw new IllegalStateException("Nobody to poison in " + healthy);
      }
      save.writeString(ailing, false);
      return;
    }
    String[] parts = action.split("\\*");
    framesLeft = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
    if (!parts[0].equals("wait")) {
      key = Input.Keys.valueOf(parts[0]);
      justPressed = true;
    }
  }

  private void check(String expected, String actual) {
    if (!expected.equals(actual)) {
      throw new IllegalStateException(
          "Step %d: expected %s but was %s".formatted(step, expected, actual));
    }
  }
}
