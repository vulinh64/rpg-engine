package dev.rpgengine.core.rules;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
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
 * @param element what the skill counts as, or null
 * @param scaling see {@link SkillDefinition}
 * @param damage damage per element before the target's resistances
 * @param drainPercent share of the damage returned to the caster's resource, except from blank
 *     targets
 * @param leechPercent the same for the caster's health
 * @param statuses status id to chance of applying it
 * @param cures ids of the statuses it ends
 * @param strengths status id to the level of the status
 * @param dispels whether it ends all buffs
 * @param cleanses whether it ends all statuses that aren't buffs
 * @param ailmentTurns how much longer than usual the ailments last that it causes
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
    Element element,
    Map<Attribute, Integer> scaling,
    Map<Element, Integer> damage,
    int heal,
    int restore,
    int drainPercent,
    int leechPercent,
    Map<String, Integer> statuses,
    Set<String> cures,
    Map<String, Integer> strengths,
    boolean dispels,
    boolean cleanses,
    int ailmentTurns,
    int deathChance) {

  public Skill {
    shape = shape == null ? AreaShape.SINGLE : shape;
    scaling = scaling == null ? Collections.emptyMap() : Map.copyOf(scaling);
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
        .element(skill.element() == null ? element(abilities) : skill.element())
        .scaling(skill.scaling())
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
        .cleanses(!only(Ability.Cleanse.class, abilities).isEmpty())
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

  /** The skill as somebody casts it: with more damage and healing, and perhaps for less. */
  public Skill castBy(Stats caster) {
    int power = caster.spellPower(scaling);
    return toBuilder()
        .cost(cost - cost * Math.clamp(caster.spellSaving(), 0, 100) / 100)
        .ailmentTurns(caster.ailmentTurns())
        .damage(
            damage.entrySet().stream()
                .collect(
                    Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> (entry.getValue() + power) * (100 + caster.spellDamage()) / 100)))
        .heal(heal > 0 ? heal + power : 0)
        .build();
  }

  private static <T extends Ability> List<T> only(Class<T> type, Collection<Ability> abilities) {
    return abilities.stream().filter(type::isInstance).map(type::cast).toList();
  }

  /** The element of all its damage. Death belongs to life. */
  private static Element element(Collection<Ability> abilities) {
    Set<Element> elements =
        only(Ability.Damage.class, abilities).stream()
            .map(Ability.Damage::element)
            .collect(Collectors.toSet());
    if (elements.isEmpty() && !only(Ability.Kill.class, abilities).isEmpty()) {
      return Element.LIFE;
    }
    return elements.size() == 1 ? elements.iterator().next() : null;
  }
}
