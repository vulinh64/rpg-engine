package dev.rpgengine.desktop;

import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.World;
import java.util.Optional;

/** The map of the world. Places where the party hasn't been yet are only question marks. */
final class WorldMapScreen extends ScreenAdapter {

  private static final String UNKNOWN = "?";

  private final RpgGame game;
  private final Canvas canvas;
  private final World world;
  private final MapView view;

  /** The map that stands for where the party is, if that is on here. */
  private final Optional<GameMap> here;

  WorldMapScreen(RpgGame game) {
    this.game = game;
    this.canvas = game.getCanvas();
    this.world = game.getWorld();
    this.view = new MapView(game, world.getContent().world(), 0, 0);
    this.here = world.landmark();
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
  }
}
