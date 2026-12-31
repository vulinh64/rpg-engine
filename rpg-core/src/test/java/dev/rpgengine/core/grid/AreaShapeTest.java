package dev.rpgengine.core.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AreaShapeTest {

  private static final int SIDE = 7;

  /** The caster stands at the given tile of a 7 by 7 field and aims at its middle. */
  @ParameterizedTest
  @CsvSource({
    "SINGLE, 0, 0, 3, ......./......./......./...*.../......./......./.......",
    "BOX,    2, 0, 3, ......./......./......./...**../...**../......./.......",
    "BOX,    2, 6, 6, ......./......./..**.../..**.../......./......./.......",
    "BOX,    3, 0, 3, ......./......./..***../..***../..***../......./.......",
    "BOX,    4, 0, 3, ......./......./..****./..****./..****./..****./.......",
    "BOX,    4, 6, 6, ......./.****../.****../.****../.****../......./.......",
    "CROSS,  0, 0, 3, ......./......./......./...*.../......./......./.......",
    "CROSS,  1, 0, 3, ......./......./...*.../..***../...*.../......./.......",
    "CROSS,  2, 0, 3, ......./...*.../..***../.*****./..***../...*.../.......",
    "LINE,   2, 2, 3, ......./......./......./...**../......./......./.......",
    "LINE,   4, 4, 3, ......./......./......./****.../......./......./.......",
    "LINE,   3, 3, 2, ......./......./......./...*.../...*.../...*.../.......",
    "LINE,   3, 2, 6, ......./...*.../...*.../...*.../......./......./.......",
    "CROSS,  3, 0, 3, ...*.../..***../.*****./*******/.*****./..***../...*...",
    "ROW,    1, 0, 3, ......./......./......./...*.../......./......./.......",
    "ROW,    3, 1, 3, ......./......./...*.../...*.../...*.../......./.......",
    "ROW,    3, 3, 5, ......./......./......./..***../......./......./.......",
    "BOX,    3, 3, 3, ......./......./..***../..***../..***../......./......."
  })
  void coversTheTilesOfItsShape(AreaShape shape, int size, int x, int y, String expected) {
    Set<GridPos> tiles = shape.tiles(GridPos.of(x, y), GridPos.of(3, 3), size);

    assertEquals(expected, draw(tiles));
  }

  private static String draw(Set<GridPos> tiles) {
    return IntStream.range(0, SIDE)
        .mapToObj(
            y ->
                IntStream.range(0, SIDE)
                    .mapToObj(x -> tiles.contains(GridPos.of(x, y)) ? "*" : ".")
                    .collect(Collectors.joining()))
        .collect(Collectors.joining("/"));
  }
}
