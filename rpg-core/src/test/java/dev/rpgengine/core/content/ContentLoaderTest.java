package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ContentLoaderTest {

  @Test
  void reportsEveryMistakeAtOnce() {
    String json =
        """
        {
          "levelCap": 5,
          "experience": {"base": 10, "step": 5},
          "start": {"map": "m", "pos": {"x": 0, "y": 0}, "level": 1, "party": ["ghost"]},
          "maps": [{
            "id": "m", "rows": ["#."], "solid": "#",
            "npcs": [{"id": "n", "pos": {"x": 1, "y": 0}, "pages": [
              {"commands": [{"do": "warp", "map": "nowhere", "pos": {"x": 0, "y": 0}}]}]}],
            "exits": [{"pos": {"x": 1, "y": 0}, "map": "m", "to": {"x": 1, "y": 0}}]
          }],
          "movedMaps": {"old": {"map": "gone", "pos": {"x": 0, "y": 0}}}
        }
        """;
    var input = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));

    String message =
        assertThrows(ContentException.class, () -> ContentLoader.load(input)).getMessage();

    assertTrue(message.contains("start: blocked"), message);
    assertTrue(message.contains("unknown unit ghost"), message);
    assertTrue(message.contains("unknown map nowhere"), message);
    assertTrue(message.contains("leads onto another exit"), message);
    assertTrue(message.contains("moved map old: unknown map gone"), message);
  }
}
