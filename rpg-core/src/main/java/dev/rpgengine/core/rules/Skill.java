package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.ability.Levels;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.grid.GridPos;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * A skill at one level, as battles use it. Skills never miss; flat resistances and status
 * resistances still apply.
 *
 * @param range distance from the caster to the aimed tile
 * @param size how large the shape is, see {@link AreaShape}
 * @param damage damage per element before the target's resistances
 * @param drainPercent share of the damage returned to the caster's resource, except from blank
 *     targets
 * @param leechPercent the same for the caster's health
 * @param statuses status id to chance of applying it
 * @param cures ids of the statuses it ends
 * @param strengths status id to the level of the status
 * @param dispels whether it ends all buffs
 * @param deathChance percent chance of killing at once
 */
@Builder(toBuilder = true)
public record Skill(
    String id,
    String name,
    int level,
    SkillTarget target,
    int cost,
    int range,
    AreaShape shape,
    int size,
    Map<Element, Integer> damage,
    int heal,
    int restore,
    int drainPercent,
    int leechPercent,
    Map<String, Integer> statuses,
    Set<String> cures,
    Map<String, Integer> strengths,
    boolean dispels,
    int deathChance) {

  public Skill {
    shape = shape == null ? AreaShape.SINGLE : shape;
    damage = damage == null ? Collections.emptyMap() : Map.copyOf(damage);
    statuses = statuses == null ? Collections.emptyMap() : Map.copyOf(statuses);
    cures = cures == null ? Collections.emptySet() : Set.copyOf(cures);
    strengths = strengths == null ? Collections.emptyMap() : Map.copyOf(strengths);
  }

  static Skill of(SkillDefinition skill, int level) {
    List<Ability> abilities = skill.abilities();
    return builder()
        .id(skill.id())
        .name(skill.name())
        .level(level)
        .target(skill.target())
        .cost(Levels.at(skill.cost(), level))
        .range(Levels.at(skill.range(), level))
        .shape(skill.shape())
        .size(Math.max(skill.shape().getSmallest(), Levels.at(skill.size(), level)))
        .damage(damage(abilities, level))
        .heal(
            only(Ability.Heal.class, abilities).stream()
                .mapToInt(heal -> Levels.at(heal.amount(), level))
                .sum())
        .restore(
            only(Ability.Restore.class, abilities).stream()
                .mapToInt(restore -> Levels.at(restore.amount(), level))
                .sum())
        .drainPercent(
            only(Ability.Drain.class, abilities).stream()
                .mapToInt(drain -> Levels.at(drain.percent(), level))
                .sum())
        .leechPercent(
            only(Ability.Leech.class, abilities).stream()
                .mapToInt(leech -> Levels.at(leech.percent(), level))
                .sum())
        .statuses(statuses(abilities, level))
        .cures(
            only(Ability.Cure.class, abilities).stream()
                .map(Ability.Cure::status)
                .collect(Collectors.toSet()))
        .strengths(strengths(abilities, level))
        .dispels(!only(Ability.Dispel.class, abilities).isEmpty())
        .deathChance(
            only(Ability.Kill.class, abilities).stream()
                .mapToInt(kill -> Levels.at(kill.chance(), level))
                .sum())
        .build();
  }

  /** Damage per element. Several of the same element add up. */
  public static Map<Element, Integer> damage(Collection<Ability> abilities, int level) {
    return only(Ability.Damage.class, abilities).stream()
        .collect(
            Collectors.toMap(
                Ability.Damage::element,
                damage -> Levels.at(damage.amount(), level),
                Integer::sum));
  }

  /** Status id to chance, if there is any. Several of the same status add up. */
  public static Map<String, Integer> statuses(Collection<Ability> abilities, int level) {
    return only(Ability.Inflict.class, abilities).stream()
        .filter(inflict -> Levels.at(inflict.chance(), level) > 0)
        .collect(
            Collectors.toMap(
                Ability.Inflict::status,
                inflict -> Levels.at(inflict.chance(), level),
                Integer::sum));
  }

  /** Status id to the level of the status. */
  public static Map<String, Integer> strengths(Collection<Ability> abilities, int level) {
    return only(Ability.Inflict.class, abilities).stream()
        .collect(
            Collectors.toMap(
                Ability.Inflict::status,
                inflict -> Math.max(1, Levels.at(inflict.strength(), level)),
                Math::max));
  }

  /** The tiles it covers when cast from one tile at another. */
  public Set<GridPos> area(GridPos caster, GridPos aim) {
    return shape.tiles(caster, aim, size);
  }

  /** The skill as somebody with this much spell power casts it: more damage and healing. */
  public Skill withPower(int power) {
    return toBuilder()
        .damage(
            damage.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue() + power)))
        .heal(heal > 0 ? heal + power : 0)
        .build();
  }

  private static <T extends Ability> List<T> only(Class<T> type, Collection<Ability> abilities) {
    return abilities.stream().filter(type::isInstance).map(type::cast).toList();
  }
}
