package dev.rpgengine.editor;

import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.grid.GridPos;
import java.util.Set;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** A small picture of the tiles a spell covers. The caster is on the left, or in the middle. */
final class AreaPreview extends Canvas {

  private static final int COLUMNS = 10;
  private static final int ROWS = 9;
  private static final int TILE = 7;
  private static final GridPos LEFT = GridPos.of(0, 4);
  private static final GridPos AIM = GridPos.of(5, 4);

  AreaPreview() {
    super(COLUMNS * TILE, (double) ROWS * TILE);
  }

  void draw(AreaShape shape, int size, boolean aroundCaster) {
    GridPos caster = aroundCaster ? AIM : LEFT;
    Set<GridPos> covered = shape.tiles(caster, AIM, size);
    GraphicsContext graphics = getGraphicsContext2D();
    graphics.clearRect(0, 0, getWidth(), getHeight());
    for (int y = 0; y < ROWS; y++) {
      for (int x = 0; x < COLUMNS; x++) {
        graphics.setFill(color(GridPos.of(x, y), caster, covered));
        graphics.fillRect((double) x * TILE, (double) y * TILE, TILE - 1.0, TILE - 1.0);
      }
    }
  }

  private static Color color(GridPos pos, GridPos caster, Set<GridPos> covered) {
    if (pos.equals(caster)) {
      return Color.CORNFLOWERBLUE;
    }
    if (pos.equals(AIM)) {
      return Color.GOLD;
    }
    return covered.contains(pos) ? Color.DARKORANGE : Color.gray(0.5, 0.25);
  }
}
