package dev.rpgengine.desktop;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import dev.rpgengine.core.content.ContentException;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.content.InstalledContent;
import dev.rpgengine.core.content.Mods;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.save.SaveFile;
import dev.rpgengine.core.save.SaveGame;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.world.Arena;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.QuestLog;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.Getter;

/** Owns the game data and switches between exploring and fighting. */
public final class RpgGame extends Game {

  private static final String CONTENT_PATH = "demo/";
  private static final String TILES_PATH = "demo/tiles/tiles.json";
  private static final String FIGURES_PATH = "demo/figures/figures.json";

  private final SaveFile saveFile;
  private final InstalledContent installed;

  /** The folder of everything that belongs to the player. */
  @Getter private final Path home;

  @Getter private final Path modFolder;

  /** Whether programs may play this game. */
  @Getter private final RemoteSwitch remote = new RemoteSwitch();

  @Getter private Canvas canvas;
  @Getter private TileSheet tiles;
  @Getter private FigureSheets figures;
  @Getter private World world;
  private Mods mods;

  /** Which mods are in use, and what is wrong with the others. */
  @Getter private Mods.Result loaded;

  private GameContent content;
  private ArenaScreen arena;
  private TitleScreen title;
  private DebugScreen debug;

  /** Whether the current game is only for trying things out, which must not replace the save. */
  @Getter private boolean debugging;

  /** The opponents picked last in the colosseum. */
  private final Map<String, Integer> opponents = new HashMap<>();

  /** How far the open quests were when the player was last told. */
  private List<QuestLog.Stage> knownQuests = List.of();

  /**
   * @param home the folder for the save and for the player's copy of the game data
   */
  public RpgGame(Path home) {
    this.home = home;
    this.saveFile = new SaveFile(home.resolve("save.json"));
    this.installed = new InstalledContent(home.resolve("data"), RpgGame::bundled);
    this.modFolder = home.resolve("mods");
  }

  @Override
  public void create() {
    TileSet tileSet;
    FigureSet figureSet;
    try (InputStream tilesJson = Gdx.files.internal(TILES_PATH).read();
        InputStream figuresJson = Gdx.files.internal(FIGURES_PATH).read()) {
      tileSet = TileSet.load(tilesJson);
      figureSet = FigureSet.load(figuresJson);
    } catch (IOException e) {
      throw new UncheckedIOException("Can't read the game data", e);
    }
    mods = new Mods(modFolder, tileSet::problems);
    String notice = loadContent();
    nameWindow();
    canvas = new Canvas();
    tiles = new TileSheet(tileSet);
    figures = new FigureSheets(figureSet);
    openTitle(null, notice, false);
  }

  @Override
  public void render() {
    frame(Gdx.graphics.getDeltaTime());
  }

  @Override
  public void resize(int width, int height) {
    canvas.resize(width, height);
    super.resize(width, height);
  }

  @Override
  public void dispose() {
    super.dispose();
    if (canvas != null) {
      canvas.dispose();
    }
    if (tiles != null) {
      tiles.dispose();
    }
    if (figures != null) {
      figures.dispose();
    }
  }

  /** Shows the next moment of the game. Help is there on every screen. */
  void frame(float delta) {
    if (Keys.help()) {
      setScreen(
          getScreen() instanceof HelpScreen help
              ? help.getBack()
              : new HelpScreen(this, getScreen(), canvas));
    }
    getScreen().render(delta);
  }

  void newGame() {
    world = World.newGame(content, Dice.random());
    knownQuests = List.of();
    debugging = false;
    setScreen(new WorldScreen(this, "F1 shows the keys"));
  }

  void explore() {
    setScreen(new WorldScreen(this, ""));
  }

  /** The main menu; Escape there leads back to the given screen, unless it is null. */
  void openTitle(Screen back) {
    openTitle(back, "", false);
  }

  /** Back to the main menu as it was left. */
  void returnToTitle() {
    setScreen(title);
  }

  void openDebug() {
    if (debug == null) {
      debug = new DebugScreen(this, content);
    }
    setScreen(debug);
  }

  /**
   * @param playing whether there is a game in progress that could be saved
   */
  void openMods(boolean playing) {
    setScreen(new ModsScreen(this, mods, playing));
  }

  /** Reads the game data again after the mods have changed. That ends the game in progress. */
  void reload() {
    loadContent();
    nameWindow();
    world = null;
    debugging = false;
    knownQuests = List.of();
    opponents.clear();
    arena = null;
    debug = null;
  }

  /** Whether and how programs may play. */
  void openMcp() {
    setScreen(new McpScreen(this));
  }

  /** Lets programs play this game, or no longer, and returns what to tell the player. */
  String switchRemote() {
    String notice = remote.flip();
    nameWindow();
    return notice;
  }

  /** Leaves the current game for one to try things out in. */
  void debug(World trial) {
    world = trial;
    knownQuests = List.of();
    debugging = true;
    setScreen(new WorldScreen(this, "Debug mode"));
  }

  void fight(EnemyGroup enemies) {
    setScreen(new BattleScreen(this, world, enemies, false));
  }

  /** Back to walking after running from a battle. */
  void escaped() {
    setScreen(new WorldScreen(this, "You got away"));
  }

  /** A battle that leaves the current game alone. */
  void fight(Arena battle) {
    setScreen(new BattleScreen(this, battle.world(), battle.enemies(), true));
  }

  void openArena() {
    if (arena == null) {
      arena = new ArenaScreen(this, content);
    }
    setScreen(arena);
  }

  boolean hasSave() {
    return saveFile.exists();
  }

  /** Items and equipment. */
  void openParty() {
    setScreen(new PartyScreen(this));
  }

  void openSkills() {
    setScreen(new SkillScreen(this));
  }

  void openQuests() {
    setScreen(new QuestScreen(this));
  }

  /** The map of the world, if the game has one. */
  void openWorldMap() {
    if (content.world() != null) {
      setScreen(new WorldMapScreen(this));
    }
  }

  /** What has changed about the quests since the last call; empty if nothing has. */
  String questNews() {
    List<QuestLog.Stage> open = world.getState().getQuests().open();
    String news =
        open.stream()
            .filter(stage -> !knownQuests.contains(stage))
            .findFirst()
            .map(QuestText::news)
            .orElse("");
    knownQuests = open;
    return news;
  }

  /** Trading; leaving the shop goes back to the given screen. */
  void openShop(List<String> stock, Screen back) {
    setScreen(new ShopScreen(this, stock, back));
  }

  /** Picking a fight for a ticket; leaving goes back to the given screen. */
  void openColosseum(Command.Colosseum rules, Screen back) {
    setScreen(new ColosseumScreen(this, rules, opponents, back));
  }

  /** Saves the game and returns what to tell the player. */
  String save() {
    if (debugging) {
      return "Debug mode can't be saved";
    }
    try {
      saveFile.write(world.save().toBuilder().mods(loaded.active()).build());
      return "Game saved";
    } catch (IOException e) {
      Gdx.app.error("save", "Can't save", e);
      return "Saving failed";
    }
  }

  /**
   * Continues the saved game. If that fails, or the player should know something first, the main
   * menu says so, and the current game can go on from there.
   *
   * @param anyway whether to try even if the save was made with mods that aren't in use now
   */
  void load(boolean anyway) {
    if (!hasSave()) {
      setScreen(new WorldScreen(this, "No saved game"));
      return;
    }
    try {
      SaveGame save = saveFile.read();
      List<String> missing =
          save.mods().stream().filter(mod -> !loaded.active().contains(mod)).toList();
      if (!missing.isEmpty() && !anyway) {
        openTitle(
            current(),
            "Your save was made with mods that aren't in use now: %s.\nF9 again tries to load it"
                .formatted(String.join(", ", missing)),
            true);
        return;
      }
      world = World.restore(content, save, Dice.random());
      knownQuests = world.getState().getQuests().open();
      debugging = false;
      setScreen(new WorldScreen(this, "Game loaded"));
    } catch (IOException e) {
      Gdx.app.error("save", "Can't load", e);
      openTitle(current(), "Your save can't be loaded: " + e.getMessage(), false);
    }
  }

  /**
   * After a defeat: back to the last save, or a new game without a usable one. In debug mode, back
   * to its settings.
   */
  void retry() {
    if (debugging) {
      openTitle(null);
      openDebug();
      return;
    }
    world = World.newGame(content, Dice.random());
    knownQuests = List.of();
    if (hasSave()) {
      load(false);
    } else {
      explore();
    }
  }

  private void openTitle(Screen back, String notice, boolean loadAnyway) {
    title = new TitleScreen(this, content.title(), back, notice, loadAnyway);
    setScreen(title);
  }

  /** The title says on every screen whether programs may play. */
  private void nameWindow() {
    Gdx.graphics.setTitle(content.title() + (remote.isOn() ? " (MCP on)" : ""));
  }

  /** Where the game in progress goes on, or null if there is none. */
  private Screen current() {
    if (getScreen() instanceof TitleScreen menu) {
      return menu.getBack();
    }
    return getScreen() instanceof WorldScreen walking ? walking : null;
  }

  /** Reads the game data with its mods and returns what to tell the player; empty for nothing. */
  private String loadContent() {
    String notice = "";
    try {
      try {
        installed.update();
        loaded = mods.load(installed.files());
      } catch (IOException | ContentException e) {
        Gdx.app.error("content", "Can't use the player's copy of the game data", e);
        notice = "Your copy of the game data has mistakes. This is the original";
        loaded = mods.load(RpgGame::bundled);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Can't read the game data", e);
    }
    content = loaded.content();
    String rejected = report(loaded);
    return notice.isEmpty() ? rejected : notice;
  }

  /** The game data that comes with the game. */
  private static InputStream bundled(String name) {
    return Gdx.files.internal(CONTENT_PATH + name).read();
  }

  /** Logs which mods are used and what is wrong with the others, and sums the latter up. */
  private static String report(Mods.Result loaded) {
    if (!loaded.active().isEmpty()) {
      Gdx.app.log("mods", "Loaded " + String.join(", ", loaded.active()));
    }
    Stream.concat(loaded.rejected().stream(), loaded.unusable().stream())
        .forEach(
            mod ->
                Gdx.app.error(
                    "mods", mod.name() + " was left out:\n- " + String.join("\n- ", mod.problems())));
    return switch (loaded.rejected().size()) {
      case 0 -> "";
      case 1 ->
          "\"%s\" couldn't be loaded. See Mods".formatted(loaded.rejected().getFirst().name());
      default -> loaded.rejected().size() + " mods couldn't be loaded. See Mods";
    };
  }
}
