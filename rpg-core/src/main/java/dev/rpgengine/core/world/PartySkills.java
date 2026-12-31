package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.SkillDefinition;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** Learning and improving skills with skill points. */
@RequiredArgsConstructor
public final class PartySkills {

  private final GameContent content;

  /** Everything the hero knows or can learn with points. */
  public List<SkillDefinition> skills(PartyMember member) {
    return member.skillLevels().keySet().stream().map(content.skillsById()::get).toList();
  }

  public boolean canRaise(PartyMember member, SkillDefinition skill) {
    int next = member.skillLevel(skill.id()) + 1;
    return skills(member).contains(skill)
        && next <= skill.levels()
        && member.getLevel() >= member.levelToLearn(skill.id())
        && member.getSkillPoints() >= skill.pointsFor(next);
  }

  /** Spends skill points on the next level of the skill; there is no way back. */
  public void raise(PartyMember member, SkillDefinition skill) {
    if (!canRaise(member, skill)) {
      throw new IllegalArgumentException(
          member.getDefinition().id() + " can't improve " + skill.id());
    }
    int next = member.skillLevel(skill.id()) + 1;
    member.raiseSkill(skill.id(), skill.pointsFor(next));
  }

  /** Spends all points it can, on the skills listed first before the others. */
  void spendAll(PartyMember member) {
    for (SkillDefinition skill : skills(member)) {
      while (canRaise(member, skill)) {
        raise(member, skill);
      }
    }
  }
}
