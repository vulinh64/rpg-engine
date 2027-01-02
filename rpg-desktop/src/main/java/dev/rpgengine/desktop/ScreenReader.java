package dev.rpgengine.desktop;

import com.badlogic.gdx.Screen;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.Exit;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.World;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Puts what a player sees into data: the text on the screen, and the map as characters. Lists of
 * things are tables, in which every row has the same fields.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ScreenReader {

  /** Texts this close to each other are on the same line, in pixels. */
  private static final int SAME_LINE = 6;

  private static final int TENS = 10;

  static Map<String, Object> read(RpgGame game) {
    Screen screen = game.getScreen();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("screen", screen.getClass().getSimpleName().replace("Screen", ""));
    List<Canvas.Text> drawn = game.getCanvas().drawn();
    if (screen instanceof WorldScreen world) {
      view.put("talking", world.talking());
      walking(game.getWorld(), view);
      drawn = drawn.stream().filter(text -> !known(text, game.getWorld())).toList();
    } else if (screen instanceof BattleScreen battle) {
      battle(battle, view);
    }
    view.put("text", lines(drawn));
    return view;
  }

  /** Line by line; a star is in front of what is chosen or stands out. */
  static List<String> lines(List<Canvas.Text> drawn) {
    TreeMap<Float, List<Canvas.Text>> lines = new TreeMap<>();
    for (Canvas.Text text : drawn.stream().filter(text -> !text.text().isBlank()).toList()) {
      Float line = lines.floorKey(text.y() + SAME_LINE);
      boolean fits = line != null && line >= text.y() - SAME_LINE;
      lines.computeIfAbsent(fits ? line : text.y(), _ -> new ArrayList<>()).add(text);
    }
    return lines.values().stream()
        .map(
            line ->
                line.stream()
                    .sorted(Comparator.comparingDouble(Canvas.Text::x))
                    .map(text -> (text.marked() ? "*" : "") + text.text())
                    .collect(Collectors.joining(" / ")))
        .toList();
  }

  /** The map with one character per tile. The first row counts the columns: a is 10, b is 20. */
  static List<Map<String, Object>> grid(
      GameMap map, Map<GridPos, Character> figures, Predicate<GridPos> offered) {
    String columns =
        IntStream.range(0, map.width()).mapToObj(ScreenReader::column).collect(Collectors.joining());
    Stream<Map<String, Object>> rows =
        IntStream.range(0, map.height())
            .mapToObj(
                y ->
                    row(
                        IntStream.range(0, map.width())
                            .mapToObj(x -> tile(map, GridPos.of(x, y), figures, offered))
                            .collect(Collectors.joining()),
                        y));
    return Stream.concat(Stream.of(row(columns, "x")), rows).toList();
  }

  private static String column(int x) {
    boolean ten = x > 0 && x % TENS == 0;
    return String.valueOf((char) (ten ? 'a' + x / TENS - 1 : '0' + x % TENS));
  }

  private static String tile(
      GameMap map, GridPos pos, Map<GridPos, Character> figures, Predicate<GridPos> offered) {
    char ground = map.walkable(pos) ? '.' : '#';
    return String.valueOf(figures.getOrDefault(pos, offered.test(pos) ? '+' : ground));
  }

  private static Map<String, Object> row(String tiles, Object y) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("tiles", tiles);
    row.put("y", y);
    return row;
  }

  /** Whether the text only repeats what the tables say. */
  private static boolean known(Canvas.Text text, World world) {
    return text.tag()
        || world.getState().getParty().stream()
            .anyMatch(
                hero ->
                    text.text()
                        .equals(hero.getDefinition().name() + "  L" + hero.getLevel()));
  }

  private static void walking(World world, Map<String, Object> view) {
    GameState state = world.getState();
    GameMap map = world.map();
    view.put("map", map.id());
    view.put("at", at(state.getPosition()));
    view.put("facing", state.getFacing().name());
    view.put("money", state.getMoney());
    view.put("party", state.getParty().stream().map(ScreenReader::hero).toList());
    Map<GridPos, Character> figures = new HashMap<>();
    map.exits().forEach(exit -> figures.put(exit.pos(), 'X'));
    world.npcs().forEach(npc -> figures.put(npc.pos(), 'N'));
    world.enemies().forEach(group -> figures.put(group.pos(), 'E'));
    view.put("rows", grid(map, figures, _ -> false));
    view.put(
        "people",
        world.npcs().stream()
            .map(npc -> person(npc, state.getQuests().concerns(npc)))
            .toList());
    view.put("enemies", world.enemies().stream().map(ScreenReader::group).toList());
    view.put("exits", map.exits().stream().map(ScreenReader::exit).toList());
  }

  private static Map<String, Object> hero(PartyMember hero) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("name", hero.getDefinition().name());
    row.put("level", hero.getLevel());
    row.put("hp", hero.getHealth() + "/" + hero.stats().maxHealth());
    row.put("rp", hero.getResource() + "/" + hero.stats().maxResource());
    row.put("points", hero.getSkillPoints());
    row.put("ailing", hero.isAiling());
    return row;
  }

  private static Map<String, Object> person(Npc npc, boolean quest) {
    Map<String, Object> row = placed(npc.pos());
    row.put("name", npc.name());
    row.put("quest", quest);
    return row;
  }

  private static Map<String, Object> group(EnemyGroup group) {
    Map<String, Object> row = placed(group.pos());
    row.put("level", group.level());
    row.put("units", String.join(" ", group.units()));
    return row;
  }

  private static Map<String, Object> exit(Exit exit) {
    Map<String, Object> row = placed(exit.pos());
    row.put("to", exit.map());
    return row;
  }

  private static Map<String, Object> placed(GridPos pos) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("x", pos.x());
    row.put("y", pos.y());
    return row;
  }

  private static void battle(BattleScreen screen, Map<String, Object> view) {
    Battle battle = screen.getBattle();
    view.put("round", battle.getRound());
    view.put("task", screen.task());
    view.put("cursor", at(screen.getCursor()));
    Map<GridPos, Character> figures = new HashMap<>();
    List<Map<String, Object>> units = new ArrayList<>();
    char hero = 'A';
    char enemy = 'a';
    // The fallen keep their letters, so that nobody else gets them.
    for (Combatant unit : battle.getUnits()) {
      char sign = unit.getTeam() == Team.HEROES ? hero++ : enemy++;
      if (unit.isAlive()) {
        figures.put(unit.getPosition(), sign);
        units.add(unit(unit, sign));
      }
    }
    view.put("rows", grid(screen.getMap(), figures, screen::offers));
    view.put("units", units);
  }

  private static Map<String, Object> unit(Combatant unit, char sign) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("sign", String.valueOf(sign));
    row.put("name", unit.name());
    row.putAll(placed(unit.getPosition()));
    row.put("hp", unit.getHealth() + "/" + unit.getMaxHealth());
    row.put("rp", unit.getResource() + "/" + unit.getMaxResource());
    row.put("facing", unit.getFacing().name());
    row.put("ready", unit.canAct());
    row.put(
        "statuses",
        unit.statuses().keySet().stream()
            .map(StatusDefinition::name)
            .sorted()
            .collect(Collectors.joining(" ")));
    return row;
  }

  private static String at(GridPos pos) {
    return pos.x() + " " + pos.y();
  }
}
