package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.ScriptPage;
import java.util.Objects;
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
    try (var figures = type.getResourceAsStream("/demo/figures/figures.json")) {
      FigureSet figureSet = FigureSet.load(figures);
      GameContent content = DemoContent.load();

      var npcs = content.maps().stream().flatMap(map -> map.npcs().stream()).toList();
      var usualLooks =
          npcs.stream()
              .filter(npc -> npc.pages().stream().anyMatch(page -> page.look() == null))
              .map(Npc::id);
      var otherLooks =
          npcs.stream()
              .flatMap(npc -> npc.pages().stream())
              .map(ScriptPage::look)
              .filter(Objects::nonNull);
      var ids =
          Stream.of(content.units().stream().map(UnitDefinition::id), usualLooks, otherLooks)
              .flatMap(all -> all)
              .toList();
      for (String id : ids) {
        assertTrue(figureSet.looks().containsKey(id), id);
        String path = "/" + figureSet.folder() + figureSet.look(id).image();
        var url = type.getResource(path);
        assertNotNull(url, path);
        var image = ImageIO.read(url);
        assertEquals(4 * FigureSheets.SIZE, image.getWidth(), path);
        assertTrue(image.getHeight() >= FigureSheets.WALK_FRAMES * FigureSheets.SIZE, path);
      }
      assertEquals(figureSet.look("villager"), figureSet.look("just-invented"));
    }
  }
}
