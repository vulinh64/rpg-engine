package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.UnitDefinition;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The roles of the demo's heroes. */
class HeroSkillsTest {

  private static GameContent content;

  @BeforeAll
  static void load() throws IOException {
    content = DemoContent.load();
  }

  @Test
  void everyHeroCanLearnEveryPassiveSkill() {
    Set<String> passives =
        content.skills().stream()
            .filter(skill -> skill.target() == SkillTarget.PASSIVE)
            .map(SkillDefinition::id)
            .collect(Collectors.toSet());
    for (UnitDefinition hero : content.heroes()) {
      assertTrue(skills(hero.id()).containsAll(passives), hero.id());
    }
  }

  @Test
  void onlyTheMageAndTheArcherShareSpells() {
    Set<String> shared =
        Set.of("thunder-bolt", "thunder-beam", "thunder-cone", "ice-sliver", "absolute-zero");
    for (UnitDefinition one : content.heroes()) {
      for (UnitDefinition other : content.heroes()) {
        if (!one.equals(other)) {
          Set<String> both = spells(one.id());
          both.retainAll(spells(other.id()));
          boolean casters = Set.of("mage", "archer").equals(Set.of(one.id(), other.id()));
          assertEquals(casters ? shared : Set.of(), both, one.id() + " and " + other.id());
        }
      }
    }
  }

  private static Set<String> spells(String hero) {
    return skills(hero).stream()
        .filter(id -> content.skillsById().get(id).target() != SkillTarget.PASSIVE)
        .collect(Collectors.toSet());
  }

  private static Set<String> skills(String hero) {
    return content.unit(hero).skills().stream().map(KnownSkill::skill).collect(Collectors.toSet());
  }
}
