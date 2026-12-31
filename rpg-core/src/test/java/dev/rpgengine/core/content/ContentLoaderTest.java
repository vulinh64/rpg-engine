package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertFalse;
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

  @Test
  void theUltimateSkillIsOnlyForHeroesAndNobodyElseDoesOmniDamage() {
    String json =
        """
        {
          "levelCap": 5,
          "ultimateSkill": "ultima",
          "skills": [
            {"id": "ultima", "target": "ENEMY", "abilities": [{"type": "DAMAGE", "element": "OMNI", "amount": 9}]},
            {"id": "copy", "target": "ENEMY", "shape": "LINE", "size": 6, "abilities": [{"type": "DAMAGE", "element": "OMNI", "amount": 9}]}
          ],
          "monsters": [{"id": "dragon", "name": " ", "accuracy": 300, "properties": ["HERO"], "skills": [{"skill": "ultima", "level": 1}]}],
          "items": [{"id": "scroll", "kind": "BATTLE", "abilities": [{"type": "CAST", "skill": "ultima"}]}]
        }
        """;
    var input = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));

    String message =
        assertThrows(ContentException.class, () -> ContentLoader.load(input)).getMessage();

    assertTrue(message.contains("unit dragon: only heroes can be HERO"), message);
    assertTrue(message.contains("skill copy: only the ultimateSkill can do OMNI"), message);
    assertTrue(message.contains("skill copy: the size of a LINE goes from 1 to 5"), message);
    assertFalse(message.contains("skill ultima: only"), message);
    assertTrue(message.contains("unit dragon: ultima is only for heroes"), message);
    assertTrue(message.contains("unit dragon: has no name"), message);
    assertTrue(message.contains("unit dragon: accuracy has to be from 0 to 100"), message);
    assertTrue(message.contains("unit dragon: attackRange has to be at least 1"), message);
    assertTrue(message.contains("item scroll Cast: ultima is only for heroes"), message);
  }
}
