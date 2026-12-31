package dev.rpgengine.editor;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import java.util.List;

final class SpellSection implements Section<SkillDefinition> {

  @Override
  public String noun() {
    return "spell";
  }

  @Override
  public List<SkillDefinition> entries(GameContent content) {
    return content.skills();
  }

  @Override
  public GameContent with(GameContent content, List<SkillDefinition> entries) {
    return content.toBuilder().skills(entries).build();
  }

  @Override
  public String id(SkillDefinition spell) {
    return spell.id();
  }

  @Override
  public String name(SkillDefinition spell) {
    return spell.name();
  }

  @Override
  public String summary(SkillDefinition spell) {
    String levels = spell.levels() == 1 ? "1 level" : spell.levels() + " levels";
    return Labels.of(spell.target()) + ", " + levels;
  }

  @Override
  public SkillDefinition create(String id, String name) {
    return SkillDefinition.builder()
        .id(id)
        .name(name)
        .target(SkillTarget.ENEMY)
        .levels(4)
        .cost(List.of(5))
        .range(List.of(3))
        .abilities(
            List.of(Ability.Damage.builder().element(Element.FIRE).amount(List.of(10)).build()))
        .build();
  }

  @Override
  public SkillDefinition copy(SkillDefinition spell, String id, String name) {
    return spell.toBuilder().id(id).name(name).build();
  }
}
