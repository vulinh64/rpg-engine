package dev.rpgengine.editor;

import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.grid.GridPos;
import java.util.Set;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** A small picture of the tiles a spell covers. The caster is on the left. */
final class AreaPreview extends Canvas {

  private static final int COLUMNS = 9;
  private static final int ROWS = 5;
  private static final int TILE = 8;
  private static final GridPos CASTER = GridPos.of(0, 2);
  private static final GridPos AIM = GridPos.of(3, 2);

  AreaPreview(AreaShape shape, int size) {
    super(COLUMNS * TILE, (double) ROWS * TILE);
    Set<GridPos> covered = shape.tiles(CASTER, AIM, size);
    GraphicsContext graphics = getGraphicsContext2D();
    for (int y = 0; y < ROWS; y++) {
      for (int x = 0; x < COLUMNS; x++) {
        graphics.setFill(color(GridPos.of(x, y), covered));
        graphics.fillRect((double) x * TILE, (double) y * TILE, TILE - 1.0, TILE - 1.0);
      }
    }
  }

  private static Color color(GridPos pos, Set<GridPos> covered) {
    if (pos.equals(CASTER)) {
      return Color.CORNFLOWERBLUE;
    }
    if (pos.equals(AIM)) {
      return Color.GOLD;
    }
    return covered.contains(pos) ? Color.DARKORANGE : Color.gray(0.5, 0.25);
  }
}
