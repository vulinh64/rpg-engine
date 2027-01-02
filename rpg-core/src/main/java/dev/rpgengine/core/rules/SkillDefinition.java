package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.ability.Levels;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.item.Bonus;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;

/**
 * A skill with all its levels. Lists hold one value per level, see {@link Levels}.
 *
 * @param points skill points it takes to reach each level; 1 each if empty
 * @param shape the tiles it covers; a single one if missing
 * @param size how large the shape is; its smallest size if empty
 * @param element what the skill counts as; worked out from what it does if missing
 * @param scaling which of the caster's attributes add to its damage and healing, and with how many
 *     percent of their points; all of the intelligence if empty
 */
@Builder(toBuilder = true)
public record SkillDefinition(
    String id,
    String name,
    SkillTarget target,
    int levels,
    List<Integer> points,
    List<Integer> cost,
    List<Integer> range,
    AreaShape shape,
    List<Integer> size,
    Element element,
    Map<Attribute, Integer> scaling,
    List<Ability> abilities) {

  /** What a skill can scale with. */
  public static final Set<Attribute> SCALING =
      Set.of(Attribute.STRENGTH, Attribute.INTELLIGENCE, Attribute.VITALITY, Attribute.SPEED);

  public SkillDefinition {
    levels = Math.max(1, levels);
    points = points == null ? Collections.emptyList() : List.copyOf(points);
    cost = cost == null ? Collections.emptyList() : List.copyOf(cost);
    range = range == null ? Collections.emptyList() : List.copyOf(range);
    shape = shape == null ? AreaShape.SINGLE : shape;
    size = size == null ? Collections.emptyList() : List.copyOf(size);
    scaling = scaling == null ? Collections.emptyMap() : Map.copyOf(scaling);
    abilities = abilities == null ? Collections.emptyList() : List.copyOf(abilities);
  }

  /** What the passive ones among the skills add to whoever knows them at these levels. */
  public static Bonus passives(Map<String, Integer> levels, Map<String, SkillDefinition> skills) {
    return levels.entrySet().stream()
        .filter(entry -> entry.getValue() > 0 && skills.containsKey(entry.getKey()))
        .filter(entry -> skills.get(entry.getKey()).target() == SkillTarget.PASSIVE)
        .map(entry -> Bonus.of(skills.get(entry.getKey()).abilities(), entry.getValue()))
        .reduce(Bonus.NONE, Bonus::plus);
  }

  public Skill at(int level) {
    if (level < 1 || level > levels) {
      throw new IllegalArgumentException(id + " has no level " + level);
    }
    return Skill.of(this, level);
  }

  /** Skill points it takes to get from the level below to this one. */
  public int pointsFor(int level) {
    return points.isEmpty() ? 1 : Levels.at(points, level);
  }
}
