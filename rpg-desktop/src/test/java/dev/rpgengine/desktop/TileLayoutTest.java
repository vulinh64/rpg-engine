package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Landmark;
import dev.rpgengine.desktop.TileLayout.Piece;
import dev.rpgengine.desktop.TileSet.Kind;
import dev.rpgengine.desktop.TileSet.Style;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TileLayoutTest {

  /** Numbers equal to their place in the list, which makes results easy to read. */
  private static final List<Integer> NUMBERED = IntStream.range(0, 13).boxed().toList();

  @Test
  void everyPlaceOnTheDemoMapsHasAPicture() throws IOException {
    var type = TileLayoutTest.class;
    try (var tiles = type.getResourceAsStream("/demo/tiles/tiles.json")) {
      TileSet tileSet = TileSet.load(tiles);
      var url = type.getResource("/" + tileSet.image());
      assertNotNull(url);
      var image = ImageIO.read(url);
      int size = tileSet.tileSize();
      int count = image.getWidth() / size * (image.getHeight() / size);
      assertEquals(tileSet.columns(), image.getWidth() / size);

      for (GameMap map : DemoContent.load().maps()) {
        TileLayout layout = new TileLayout(tileSet, map);
        for (int y = 0; y < map.height(); y++) {
          for (int x = 0; x < map.width(); x++) {
            assertTrue(layout.at(x, y).stream().allMatch(piece -> piece.tile() < count));
          }
        }
      }
    }
  }

  @Test
  void aNarrowPathGetsBothItsEdges() {
    assertEquals(List.of(3, 5, 3, 5), drawn(Kind.BLEND, 1, 1, ".x.", ".x.", ".x."));
  }

  @Test
  void everyDemoMapIsOnTheMapOfTheWorldWithASymbol() throws IOException {
    try (var tiles = DemoContent.open("tiles/tiles.json")) {
      TileSet tileSet = TileSet.load(tiles);
      GameContent content = DemoContent.load();

      assertEquals(List.of(), tileSet.problems(content));
      assertEquals(Set.of(Landmark.Kind.values()), tileSet.landmarks().keySet());
      for (GameMap map : content.maps()) {
        assertTrue(map.landmark() != null || map.within() != null, map.id());
      }
    }
  }

  @Test
  void reportsMapsItCannotDraw() {
    TileSet tileSet =
        TileSet.builder()
            .themes(Map.of("t", Map.of("x", Style.builder().kind(Kind.PLAIN).build())))
            .build();
    GameMap good = GameMap.builder().id("good").theme("t").rows(List.of("xx")).build();

    assertEquals(
        List.of(
            "map odd: the theme t has no tile \"?\"",
            "map bare: unknown theme null, there are t",
            "map lost: unknown theme sea, there are t"),
        tileSet.problems(
            GameContent.builder()
                .maps(
                    List.of(
                        good,
                        good.toBuilder().id("odd").rows(List.of("x?", "?x")).build(),
                        good.toBuilder().id("bare").theme(null).build(),
                        good.toBuilder().id("lost").theme("sea").build()))
                .build()));
  }

  @Test
  void aBendGetsAnInnerCorner() {
    // Quarters in order: top left, top right, bottom left, bottom right.
    assertEquals(List.of(3, 10, 6, 7), drawn(Kind.BLEND, 1, 1, ".x.", ".xx", "..."));
  }

  @Test
  void aHouseHasARoofADoorAndAWindow() {
    String[] house = {"......", ".xxxx.", ".xxxx.", ".xxxx.", "......"};

    assertEquals(List.of(0), drawn(Kind.HOUSE, 1, 1, house));
    assertEquals(List.of(5), drawn(Kind.HOUSE, 4, 2, house));
    assertEquals(List.of(6), drawn(Kind.HOUSE, 1, 3, house));
    assertEquals(List.of(9), drawn(Kind.HOUSE, 2, 3, house));
    assertEquals(List.of(10), drawn(Kind.HOUSE, 3, 3, house));
    assertEquals(List.of(8), drawn(Kind.HOUSE, 4, 3, house));
  }

  @Test
  void aWallShowsItsFrontAboveOpenGround() {
    assertEquals(List.of(0), drawn(Kind.WALL, 0, 0, "x", "x", "."));
    assertEquals(List.of(1), drawn(Kind.WALL, 0, 1, "x", "x", "."));
  }

  @Test
  void aRealDoorIsPartOfItsHouse() {
    // Without joining the door, the walls beside it would look like the ends of the house.
    String[] house = {"......", ".xxxx.", ".xxxx.", ".xDxx.", "......"};

    assertEquals(List.of(6), drawn(Kind.HOUSE, 1, 3, house));
    assertEquals(List.of(10), drawn(Kind.HOUSE, 3, 3, house));
    assertEquals(List.of(4), drawn(Kind.HOUSE, 2, 2, house));
  }

  private static List<Integer> drawn(Kind kind, int x, int y, String... rows) {
    TileSet tileSet =
        TileSet.builder()
            .themes(
                Map.of(
                    "t",
                    Map.of("x", Style.builder().kind(kind).joins("D").tiles(NUMBERED).build())))
            .build();
    GameMap map = GameMap.builder().id("m").theme("t").rows(List.of(rows)).build();
    return new TileLayout(tileSet, map).at(x, y).stream().map(Piece::tile).toList();
  }
}
