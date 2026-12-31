package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.world.Npc;
import java.io.IOException;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class FigureSetTest {

  @Test
  void everyImpactHasPictures() throws IOException {
    var type = FigureSetTest.class;
    try (var figures = type.getResourceAsStream("/demo/figures/figures.json")) {
      FigureSet figureSet = FigureSet.load(figures);
      for (Impact impact : Impact.values()) {
        var url = type.getResource("/" + figureSet.folder() + figureSet.impacts().get(impact));
        assertNotNull(url, impact.name());
        var image = ImageIO.read(url);
        assertEquals(FigureSheets.IMPACT_FRAMES * FigureSheets.IMPACT_SIZE, image.getWidth());
        assertEquals(FigureSheets.IMPACT_SIZE, image.getHeight());
      }
    }
  }

  @Test
  void everyUnitAndCharacterInTheDemoHasPictures() throws IOException {
    var type = FigureSetTest.class;
    try (var figures = type.getResourceAsStream("/demo/figures/figures.json");
        var game = type.getResourceAsStream("/demo/game.json")) {
      FigureSet figureSet = FigureSet.load(figures);
      GameContent content = ContentLoader.load(game);

      var ids =
          Stream.concat(
                  content.units().stream().map(UnitDefinition::id),
                  content.maps().stream().flatMap(map -> map.npcs().stream()).map(Npc::id))
              .toList();
      for (String id : ids) {
        String path = "/" + figureSet.folder() + figureSet.look(id).image();
        var url = type.getResource(path);
        assertNotNull(url, path);
        var image = ImageIO.read(url);
        assertEquals(4 * FigureSheets.SIZE, image.getWidth(), path);
        assertTrue(image.getHeight() >= FigureSheets.WALK_FRAMES * FigureSheets.SIZE, path);
      }
    }
  }
}
