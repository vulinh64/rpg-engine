package dev.rpgengine.desktop;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.world.GameMap;

/** Draws a scrolling map and the figures on it. */
final class MapView {

  static final int TILE = 32;
  static final Color DRAINER = new Color(0xb04a6eff);
  static final Color SLAYER = new Color(0x7f9fb5ff);

  private static final Color SHADOW = new Color(1, 1, 1, 0.35f);

  private final Canvas canvas;
  private final TileSheet sheet;
  private final FigureSheets figures;
  private final TileLayout layout;
  private final GameMap map;
  private final int topMargin;
  private final int bottomMargin;
  private float left;
  private float top;

  /**
   * @param topMargin height at the top of the screen that is covered by panels; the map can scroll
   *     far enough to stay clear of it
   * @param bottomMargin the same at the bottom
   */
  MapView(RpgGame game, GameMap map, int topMargin, int bottomMargin) {
    this.canvas = game.getCanvas();
    this.sheet = game.getTiles();
    this.figures = game.getFigures();
    this.layout = new TileLayout(sheet.getTileSet(), map);
    this.map = map;
    this.topMargin = topMargin;
    this.bottomMargin = bottomMargin;
  }

  /** Scrolls so that the point, in tiles, is as central between the panels as the edges allow. */
  void lookAt(float x, float y) {
    left = scroll((x + 0.5f) * TILE, map.width() * TILE, Canvas.WIDTH);
    int free = Canvas.HEIGHT - topMargin - bottomMargin;
    top = scroll((y + 0.5f) * TILE, map.height() * TILE, free) - topMargin;
  }

  void tiles() {
    for (int y = 0; y < map.height(); y++) {
      for (int x = 0; x < map.width(); x++) {
        for (TileLayout.Piece piece : layout.at(x, y)) {
          tile(piece, screenX(x), screenY(y));
        }
      }
    }
  }

  /** Moves the picture sideways by some screen pixels until the next {@link #lookAt}. */
  void shake(float distance) {
    left += distance;
  }

  void highlight(GridPos pos, Color color) {
    canvas.box(screenX(pos.x()), screenY(pos.y()), TILE - 1f, TILE - 1f, color);
  }

  /** A symbol that stands on a tile, with a text above it. */
  void symbol(TileSet.Symbol symbol, String text, GridPos pos, Color color) {
    int rows = Math.ceilDiv(symbol.tiles().size(), symbol.columns());
    float left = screenX(pos.x()) - (symbol.columns() - 1) * TILE / 2f;
    float top = screenY(pos.y()) - (rows - 1f) * TILE;
    for (int i = 0; i < symbol.tiles().size(); i++) {
      float x = left + i % symbol.columns() * TILE;
      float y = top + i / symbol.columns() * (float) TILE;
      if (symbol.ground() != null) {
        canvas.image(sheet.region(TileLayout.whole(symbol.ground())), x, y, TILE, TILE);
      }
      canvas.image(sheet.region(TileLayout.whole(symbol.tiles().get(i))), x, y, TILE, TILE);
    }
    canvas.tag(text, screenX(pos.x()) + TILE / 2f, top - 10, color);
  }

  void cursor(GridPos pos) {
    float x = screenX(pos.x());
    float y = screenY(pos.y());
    canvas.box(x, y, TILE, 2, Color.WHITE);
    canvas.box(x, y + TILE - 2, TILE, 2, Color.WHITE);
    canvas.box(x, y, 2, TILE, Color.WHITE);
    canvas.box(x + TILE - 2, y, 2, TILE, Color.WHITE);
  }

  /**
   * A figure standing on a tile. Large ones reach over the tiles beside and above it.
   *
   * @param id of the unit or character
   * @param pose see {@link FigureSheets#region}
   */
  void figure(String id, float x, float y, Direction facing, int pose, Color tint) {
    int zoom = figures.getFigureSet().look(id).zoom();
    float size = (float) FigureSheets.SIZE * zoom;
    float centerX = screenX(x) + TILE / 2f;
    float bottom = screenY(y) + TILE - 2f;
    TextureRegion shadow = figures.getShadow();
    float shadowWidth = (float) shadow.getRegionWidth() * zoom;
    float shadowHeight = (float) Math.abs(shadow.getRegionHeight()) * zoom;
    canvas.image(
        shadow,
        centerX - shadowWidth / 2,
        bottom - shadowHeight + 4,
        shadowWidth,
        shadowHeight,
        SHADOW);
    canvas.image(
        figures.region(id, facing, pose), centerX - size / 2, bottom - size, size, size, tint);
  }

  /** Covers a figure in white. Takes the same position and pose as the figure. */
  void flash(String id, float x, float y, Direction facing, int pose) {
    float size = (float) FigureSheets.SIZE * figures.getFigureSet().look(id).zoom();
    canvas.image(
        figures.silhouette(id, facing, pose),
        screenX(x) + (TILE - size) / 2,
        screenY(y) + TILE - 2f - size,
        size,
        size);
  }

  void impact(Impact impact, int frame, float x, float y) {
    float size = 2f * FigureSheets.IMPACT_SIZE;
    canvas.image(
        figures.impact(impact, frame),
        screenX(x) + (TILE - size) / 2,
        screenY(y) + (TILE - size) / 2,
        size,
        size);
  }

  /** Marks the side of the tile a figure looks towards. */
  void facing(float x, float y, Direction facing, Color color) {
    float width = facing.getDx() == 0 ? 12 : 3;
    float height = facing.getDy() == 0 ? 12 : 3;
    float reach = TILE / 2f - 2;
    canvas.box(
        screenX(x) + TILE / 2f + facing.getDx() * reach - width / 2,
        screenY(y) + TILE / 2f + facing.getDy() * reach - height / 2,
        width,
        height,
        color);
  }

  void tag(String text, float x, float y, Color color) {
    canvas.tag(text, screenX(x) + TILE / 2f, screenY(y) - 10, color);
  }

  void largeTag(String text, float x, float y, Color color) {
    canvas.largeTag(text, screenX(x) + TILE / 2f, screenY(y) - 16, color);
  }

  void healthBar(float x, float y, int value, int max, Color color) {
    canvas.bar(screenX(x) + 4, screenY(y) + TILE - 5f, TILE - 8f, value, max, color);
  }

  private void tile(TileLayout.Piece piece, float x, float y) {
    TextureRegion region = sheet.region(piece);
    float half = TILE / 2f;
    canvas.image(
        region,
        piece.right() > 0 ? x + half : x,
        piece.down() > 0 ? y + half : y,
        piece.right() == 0 ? TILE : half,
        piece.down() == 0 ? TILE : half);
  }

  private float screenX(float x) {
    return x * TILE - left;
  }

  private float screenY(float y) {
    return y * TILE - top;
  }

  /** Even numbers only, so the enlarged pixels of the tiles stay on the pixels of the screen. */
  private static float scroll(float center, int mapSize, int screenSize) {
    if (mapSize <= screenSize) {
      return Math.round((mapSize - screenSize) / 4f) * 2f;
    }
    float left = MathUtils.clamp(center - screenSize / 2f, 0, mapSize - (float) screenSize);
    return Math.round(left / 2) * 2f;
  }
}
