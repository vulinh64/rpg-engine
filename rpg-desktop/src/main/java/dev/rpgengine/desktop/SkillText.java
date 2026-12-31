package dev.rpgengine.desktop;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/** Says what skills do. */
@RequiredArgsConstructor
final class SkillText {

  private final GameContent content;

  /** Cost and reach, such as "6 RP, an enemy, range 4, 3x3 box". */
  static String use(Skill skill) {
    if (skill.target() == SkillTarget.PASSIVE) {
      return "Always works";
    }
    String reach =
        switch (skill.target()) {
          case SELF, PASSIVE -> "around the caster";
          case ALLY -> "an ally, range " + skill.range();
          case ENEMY ->
              skill.range() == 0
                  ? "enemies around the caster"
                  : "an enemy, range " + skill.range();
        };
    return skill.cost() + " RP, " + reach + area(skill);
  }

  /** The element's name in running text. */
  static String element(Element element) {
    return element.name().toLowerCase(Locale.ROOT);
  }

  String effects(Skill skill) {
    List<String> parts = new ArrayList<>();
    if (skill.heal() > 0) {
      parts.add("Heals " + skill.heal());
    }
    if (skill.restore() > 0) {
      parts.add("Restores " + skill.restore() + " RP");
    }
    if (!skill.cures().isEmpty()) {
      parts.add("Cures " + String.join(", ", skill.cures().stream().sorted().map(this::status).toList()));
    }
    addDamage(parts, skill.damage());
    skill.statuses().entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .forEach(
            entry ->
                parts.add(status(entry.getKey(), entry.getValue(), skill.strengths())));
    if (skill.dispels()) {
      parts.add("Ends buffs");
    }
    if (skill.cleanses()) {
      parts.add("Cures all ailments");
    }
    if (skill.deathChance() > 0) {
      parts.add("Death " + skill.deathChance() + "%");
    }
    if (skill.drainPercent() > 0) {
      parts.add("Drains " + skill.drainPercent() + "% as RP");
    }
    if (skill.leechPercent() > 0) {
      parts.add("Drains " + skill.leechPercent() + "% as HP");
    }
    return String.join(", ", parts);
  }

  /** What equipment, a boost or a passive skill adds. */
  String bonus(Bonus bonus) {
    List<String> parts = new ArrayList<>();
    add(parts, "Strength", bonus.strength());
    add(parts, "Intelligence", bonus.intelligence());
    add(parts, "Vitality", bonus.vitality());
    add(parts, "Speed", bonus.speed());
    add(parts, "HP", bonus.health());
    add(parts, "RP", bonus.resource());
    add(parts, "Attack", bonus.attack());
    add(parts, "Defence", bonus.armor());
    addPercent(parts, "Accuracy", bonus.accuracy());
    addPercent(parts, "Evasion", bonus.evasion());
    addPercent(parts, "Enemies miss", bonus.elusion());
    addPercent(parts, "Critical", bonus.critChance());
    addPercent(parts, "Critical damage", bonus.critBonus());
    add(parts, "Move", bonus.move());
    if (bonus.regenExtra() > 0) {
      parts.add("Regeneration +" + ItemText.range(bonus.regen(), bonus.regenExtra()));
    } else {
      add(parts, "Regeneration", bonus.regen());
    }
    addPercent(parts, "Spell damage", bonus.spellDamage());
    addPercent(parts, "Spell cost", -bonus.spellSaving());
    addPercent(parts, "Block", bonus.block());
    if (bonus.penetration() != 0) {
      parts.add("Pierces defence by %d%% of Strength".formatted(bonus.penetration()));
    }
    if (bonus.steadyAim() >= 100) {
      parts.add("Never misses");
    } else {
      addPercent(parts, "Fewer misses", bonus.steadyAim());
    }
    bonus
        .resistances()
        .forEach((element, amount) -> add(parts, "Anti-" + element(element), amount));
    bonus
        .statusResistances()
        .forEach((status, amount) -> addPercent(parts, "Anti-" + status(status), amount));
    bonus
        .statusRelief()
        .forEach((status, amount) -> add(parts, status(status) + " HP loss", -amount));
    bonus
        .statusTurns()
        .forEach((status, turns) -> add(parts, status(status) + " turns", -turns));
    bonus.weaknesses().stream()
        .sorted()
        .forEach(element -> parts.add("Weak to " + element(element)));
    return String.join(", ", parts);
  }

  /** What a weapon adds to every hit. */
  String onHit(Collection<Ability> abilities) {
    List<String> parts = new ArrayList<>();
    addDamage(parts, Skill.damage(abilities, 1));
    Skill.statuses(abilities, 1).entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .forEach(entry -> parts.add(status(entry.getKey()) + " " + entry.getValue() + "%"));
    return String.join(", ", parts);
  }

  /**
   * Names the level of a status only if it has several, as in "Brittle 2 100%". Says what a buff
   * does instead.
   */
  private String status(String id, int chance, Map<String, Integer> strengths) {
    StatusDefinition status = content.statusesById().get(id);
    int level = strengths.getOrDefault(id, 1);
    String bonus = bonus(status.at(level).bonus());
    if (status.buff() && chance >= 100 && !bonus.isEmpty()) {
      return bonus;
    }
    String strength = status.levels() > 1 ? " " + level : "";
    return status(id) + strength + " " + chance + "%";
  }

  private String status(String id) {
    return content.statusesById().get(id).name();
  }

  private static String area(Skill skill) {
    int size = skill.size();
    if (size == skill.shape().getSmallest()) {
      return "";
    }
    return switch (skill.shape()) {
      case SINGLE -> "";
      case BOX -> ", %dx%d box".formatted(size, size);
      case CROSS -> ", cross of " + size;
      case LINE -> ", line of " + size;
      case ROW -> ", row of " + size;
    };
  }

  private static void add(List<String> parts, String name, int amount) {
    if (amount != 0) {
      parts.add("%s %+d".formatted(name, amount));
    }
  }

  private static void addPercent(List<String> parts, String name, int amount) {
    if (amount != 0) {
      parts.add("%s %+d%%".formatted(name, amount));
    }
  }

  private static void addDamage(List<String> parts, Map<Element, Integer> damage) {
    damage.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .forEach(
            entry ->
                parts.add("%d %s damage".formatted(entry.getValue(), element(entry.getKey()))));
  }
}
