package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.QuestLog;
import dev.rpgengine.core.world.World;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The map of the world. Places where the party hasn't been yet are only question marks, and an
 * exclamation mark is where a quest goes on.
 */
final class WorldMapScreen extends ScreenAdapter {

  private static final String UNKNOWN = "?";
  private static final String MARK = "!";
  private static final Color MAIN = Color.GOLD;
  private static final Color SIDE = Color.SKY;

  /** Open quests that are listed; the others are still marked. */
  private static final int LISTED = 4;

  private static final int LIST_WIDTH = 210;

  private final RpgGame game;
  private final Canvas canvas;
  private final World world;
  private final MapView view;

  /** The map that stands for where the party is, if that is on here. */
  private final Optional<GameMap> here;

  /** The open quests, each with the landmark where it goes on, if there is one. */
  private final Map<QuestDefinition, Optional<GameMap>> quests = new LinkedHashMap<>();

  WorldMapScreen(RpgGame game) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.world = game.getWorld();
    this.view = new MapView(game, world.getContent().world(), 0, 0);
    this.here = world.landmark();
    QuestLog log = world.getState().getQuests();
    log.open()
        .forEach(
            stage -> quests.put(stage.quest(), log.place(stage).flatMap(world::landmarkOf)));
  }

  @Override
  public void render(float delta) {
    if (Keys.worldMap() || Keys.cancel()) {
      game.explore();
      return;
    }
    canvas.begin();
    GridPos center =
        here.map(map -> map.landmark().pos())
            .orElse(
                GridPos.of(
                    world.getContent().world().width() / 2,
                    world.getContent().world().height() / 2));
    view.lookAt(center.x(), center.y());
    view.tiles();
    for (GameMap map : world.getContent().maps()) {
      if (map.landmark() != null) {
        draw(map);
      }
    }
    String leader = world.getState().getParty().getFirst().getDefinition().id();
    here.ifPresent(
        map ->
            view.figure(
                leader,
                map.landmark().pos().x(),
                map.landmark().pos().y() + 0.75f,
                Direction.DOWN,
                FigureSheets.STANDING,
                Color.WHITE));
    drawQuests();
    canvas.panel(6, Canvas.HEIGHT - 32f, Canvas.WIDTH - 12f, 26);
    String place = here.isPresent() ? "You are in: " : "Not on this map: ";
    canvas.text(place + world.map().name(), 16, Canvas.HEIGHT - 26f, Color.GOLD);
    canvas.right("M or Escape closes this", Canvas.WIDTH - 16f, Canvas.HEIGHT - 26f, Color.GRAY);
    canvas.end();
  }

  private void draw(GameMap map) {
    GridPos pos = map.landmark().pos();
    if (world.visited(map)) {
      Color color = here.filter(map::equals).isPresent() ? Color.GOLD : Color.WHITE;
      view.symbol(
          game.getTiles().getTileSet().landmarks().get(map.landmark().kind()),
          map.name(),
          pos,
          color);
    } else {
      view.largeTag(UNKNOWN, pos.x(), pos.y() + 0.5f, Color.LIGHT_GRAY);
    }
    // To the right for the main story and to the left for the rest, so both can be seen.
    if (leadsTo(map, true)) {
      view.largeTag(MARK, pos.x() + 1f, pos.y() + 0.5f, MAIN);
    }
    if (leadsTo(map, false)) {
      view.largeTag(MARK, pos.x() - 1f, pos.y() + 0.5f, SIDE);
    }
  }

  private boolean leadsTo(GameMap map, boolean main) {
    return quests.entrySet().stream()
        .filter(entry -> entry.getKey().main() == main)
        .anyMatch(entry -> entry.getValue().filter(map::equals).isPresent());
  }

  /** Names the open quests in the colours of their marks; gray ones can go on anywhere. */
  private void drawQuests() {
    if (quests.isEmpty()) {
      return;
    }
    float left = Canvas.WIDTH - LIST_WIDTH - 6f;
    canvas.panel(left, 6, LIST_WIDTH, Math.min(quests.size(), LISTED) * 20f + 10);
    float y = 14;
    for (Map.Entry<QuestDefinition, Optional<GameMap>> entry :
        quests.entrySet().stream().limit(LISTED).toList()) {
      boolean marked = entry.getValue().isPresent();
      Color color = entry.getKey().main() ? MAIN : SIDE;
      canvas.text(marked ? MARK : "-", left + 10, y, marked ? color : Color.GRAY);
      canvas.text(entry.getKey().title(), left + 24, y, marked ? color : Color.GRAY);
      y += 20;
    }
  }
}
