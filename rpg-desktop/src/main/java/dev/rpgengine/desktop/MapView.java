package dev.rpgengine.desktop;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.world.GameMap;

/** Draws a scrolling map and the figures on it. Coloured boxes stand in for artwork. */
final class MapView {

  static final int TILE = 32;
  static final Color DRAINER = new Color(0xb04a6eff);
  static final Color SLAYER = new Color(0x7f9fb5ff);
  static final Color ENEMY = new Color(0xc4572eff);
  static final Color VILLAGER = new Color(0xc9b458ff);

  private static final Color FACE = new Color(0x101018ff);

  private final Canvas canvas;
  private final GameMap map;
  private final int bottomMargin;
  private float left;
  private float top;

  /**
   * @param bottomMargin height at the bottom of the screen that is covered by panels; the map can
   *     scroll far enough to stay clear of it
   */
  MapView(Canvas canvas, GameMap map, int bottomMargin) {
    this.canvas = canvas;
    this.map = map;
    this.bottomMargin = bottomMargin;
  }

  static Color colorOf(Team team, ResourceSource source) {
    if (team == Team.ENEMIES) {
      return ENEMY;
    }
    return source == ResourceSource.DRAINING ? DRAINER : SLAYER;
  }

  /** Scrolls so that the point, in tiles, is as central as the map edges allow. */
  void lookAt(float x, float y) {
    left = scroll((x + 0.5f) * TILE, map.width() * TILE, Canvas.WIDTH);
    top = scroll((y + 0.5f) * TILE, map.height() * TILE, Canvas.HEIGHT - bottomMargin);
  }

  void tiles() {
    for (int y = 0; y < map.height(); y++) {
      for (int x = 0; x < map.width(); x++) {
        GridPos pos = GridPos.of(x, y);
        canvas.box(screenX(x), screenY(y), TILE - 1f, TILE - 1f, tileColor(map.tileAt(pos)));
      }
    }
  }

  void highlight(GridPos pos, Color color) {
    canvas.box(screenX(pos.x()), screenY(pos.y()), TILE - 1f, TILE - 1f, color);
  }

  void cursor(GridPos pos) {
    float x = screenX(pos.x());
    float y = screenY(pos.y());
    canvas.box(x, y, TILE, 2, Color.WHITE);
    canvas.box(x, y + TILE - 2, TILE, 2, Color.WHITE);
    canvas.box(x, y, 2, TILE, Color.WHITE);
    canvas.box(x + TILE - 2, y, 2, TILE, Color.WHITE);
  }

  /** A figure; the dark mark shows which way it looks. */
  void figure(float x, float y, Direction facing, Color color) {
    float centerX = screenX(x) + TILE / 2f;
    float centerY = screenY(y) + TILE / 2f;
    canvas.box(centerX - 10, centerY - 10, 20, 20, color);
    if (facing != null) {
      canvas.box(
          centerX + facing.getDx() * 7 - 3, centerY + facing.getDy() * 7 - 3, 6, 6, FACE);
    }
  }

  void label(String text, float x, float y, Color color) {
    canvas.centered(text, screenX(x) + TILE / 2f, screenY(y) - 10, color);
  }

  void tag(String text, float x, float y, Color color) {
    canvas.tag(text, screenX(x) + TILE / 2f, screenY(y) - 10, color);
  }

  void healthBar(float x, float y, int value, int max) {
    canvas.bar(screenX(x) + 4, screenY(y) + TILE - 5f, TILE - 8f, value, max, Color.SCARLET);
  }

  private float screenX(float x) {
    return x * TILE - left;
  }

  private float screenY(float y) {
    return y * TILE - top;
  }

  private static float scroll(float center, int mapSize, int screenSize) {
    if (mapSize <= screenSize) {
      return (mapSize - screenSize) / 2f;
    }
    return MathUtils.clamp(center - screenSize / 2f, 0, mapSize - (float) screenSize);
  }

  private static Color tileColor(char tile) {
    return switch (tile) {
      case '#' -> Color.SLATE;
      case 'T' -> Color.FOREST;
      case '~' -> Color.NAVY;
      case ',' -> Color.BROWN;
      case '_' -> Color.DARK_GRAY;
      default -> Color.OLIVE;
    };
  }
}
