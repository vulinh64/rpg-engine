package dev.rpgengine.core.content;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.AbilityPlace;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.item.EquipmentSlot;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Checks that abilities are complete, and used where they can work. */
final class AbilityCheck {

  private static final String NO_VALUE = ": has no value";
  private static final String TOO_MANY = ": has more values than levels";

  private final Map<String, SkillDefinition> skills;
  private final Map<String, Integer> statusLevels;
  private final String ultimateSkill;
  private final int levelCap;
  private final Set<String> statuses;
  private final Consumer<String> problems;

  AbilityCheck(GameContent content, Set<String> statuses, Consumer<String> problems) {
    this.skills =
        content.skills().stream()
            .collect(Collectors.toMap(SkillDefinition::id, Function.identity(), (one, _) -> one));
    this.ultimateSkill = content.ultimateSkill();
    this.levelCap = content.levelCap();
    this.statusLevels =
        content.statuses().stream()
            .collect(
                Collectors.toMap(
                    status -> String.valueOf(status.id()),
                    StatusDefinition::levels,
                    (one, _) -> one));
    this.statuses = statuses;
    this.problems = problems;
  }

  void skill(SkillDefinition skill) {
    String where = "skill " + skill.id();
    require(skill.target() != null, where + ": target is missing");
    require(!skill.abilities().isEmpty(), where + ": has no abilities");
    for (List<Integer> values :
        List.of(skill.points(), skill.cost(), skill.range(), skill.size())) {
      values(where, values, skill.levels());
    }
    AreaShape shape = skill.shape();
    require(
        skill.size().stream()
            .allMatch(size -> size >= shape.getSmallest() && size <= shape.getLargest()),
        "%s: the size of a %s goes from %d to %d"
            .formatted(where, shape, shape.getSmallest(), shape.getLargest()));
    all(where, skill.abilities(), AbilityPlace.of(skill.target()), skill.levels());
    require(
        SkillDefinition.SCALING.containsAll(skill.scaling().keySet())
            && skill.scaling().values().stream().allMatch(percent -> percent >= 0),
        where + ": can only scale with strength, intelligence, vitality and speed, from 0% up");
    if (!skill.id().equals(ultimateSkill)) {
      noOmni(where, skill.abilities());
    }
  }

  void status(StatusDefinition status) {
    String where = "status " + status.id();
    all(where, status.abilities(), AbilityPlace.LASTING, status.levels());
    status.prevents().forEach(id -> knownStatus(where, id));
    require(status.turns() > 0, where + ": has to last at least one turn");
    require(
        status.mostTurns() == 0 || status.mostTurns() >= status.turns(),
        where + ": mostTurns can't be less than turns");
  }

  void item(ItemDefinition item) {
    String where = "item " + item.id();
    if (item.kind() == null) {
      problems.accept(where + ": kind is missing");
      return;
    }
    require(!item.abilities().isEmpty() || !item.onHit().isEmpty(), where + ": does nothing");
    all(where, item.abilities(), AbilityPlace.of(item.kind()), 1);
    all(where, item.onHit(), AbilityPlace.ON_HIT, 1);
    noOmni(where, item.onHit());
    require(
        item.level() >= 0 && item.level() <= levelCap,
        where + ": nobody reaches level " + item.level() + " to wear it");
    require(
        item.slot() == EquipmentSlot.WEAPON || !(item.twoHanded() || item.eitherHand()),
        where + ": only a weapon can be twoHanded or for eitherHand");
    switch (item.kind()) {
      case BATTLE ->
          require(item.abilities().size() == 1, where + ": has to cast exactly one skill");
      case EQUIPMENT -> require(item.slot() != null, where + ": slot is missing");
      case CONSUMABLE, BOOST ->
          require(item.onHit().isEmpty(), where + ": only equipment can work on hits");
    }
  }

  void unit(UnitDefinition unit) {
    String where = "unit " + unit.id();
    for (KnownSkill known : unit.skills()) {
      level(where, known.skill(), known.level(), 0);
      require(
          known.fromLevel() >= 0 && known.fromLevel() <= levelCap,
          where + ": nobody reaches level " + known.fromLevel() + " to learn " + known.skill());
    }
    require(
        unit.skills().stream().map(KnownSkill::skill).distinct().count() == unit.skills().size(),
        where + ": has a skill twice");
    all(where, unit.onHit(), AbilityPlace.ON_HIT, 1);
    noOmni(where, unit.onHit());
    require(
        Element.WEAKNESSES.containsAll(unit.weaknesses()),
        where + ": can only be weak to " + Element.WEAKNESSES);
    require(
        !unit.resistances().containsKey(Element.LIFE),
        where + ": nothing resists LIFE; give the unit the property BLANK");
  }

  private void noOmni(String where, List<Ability> abilities) {
    require(
        abilities.stream()
            .noneMatch(
                ability ->
                    ability instanceof Ability.Damage damage && damage.element() == Element.OMNI),
        where + ": only the ultimateSkill can do OMNI damage");
  }

  private void all(String where, List<Ability> abilities, AbilityPlace place, int levels) {
    for (Ability ability : abilities) {
      String name = ability.getClass().getSimpleName();
      require(place.allows(ability), where + ": " + name + " doesn't work here");
      one(where + " " + name, ability, levels);
    }
  }

  private void one(String where, Ability ability, int levels) {
    switch (ability) {
      case Ability.Damage damage -> {
        require(damage.element() != null, where + ": element is missing");
        needed(where, damage.amount(), levels);
      }
      case Ability.Heal heal -> needed(where, heal.amount(), levels);
      case Ability.HealMore heal -> needed(where, heal.most(), levels);
      case Ability.Restore restore -> needed(where, restore.amount(), levels);
      case Ability.Drain drain -> needed(where, drain.percent(), levels);
      case Ability.Leech leech -> needed(where, leech.percent(), levels);
      case Ability.Inflict inflict -> {
        knownStatus(where, inflict.status());
        needed(where, inflict.chance(), levels);
        values(where, inflict.strength(), levels);
        int highest = statusLevels.getOrDefault(String.valueOf(inflict.status()), 1);
        require(
            inflict.strength().stream().allMatch(level -> level >= 1 && level <= highest),
            where + ": the strength of " + inflict.status() + " goes from 1 to " + highest);
      }
      case Ability.Dispel _, Ability.Cleanse _ -> {
        // Nothing to get wrong.
      }
      case Ability.Expose expose ->
          require(
              expose.element() != null && Element.WEAKNESSES.contains(expose.element()),
              where + ": needs one of " + Element.WEAKNESSES);
      case Ability.Kill kill -> needed(where, kill.chance(), levels);
      case Ability.Cure cure -> knownStatus(where, cure.status());
      case Ability.Cast cast -> {
        level(where, cast.skill(), cast.level(), 1);
        SkillDefinition skill = skills.get(String.valueOf(cast.skill()));
        require(
            skill == null || skill.target() != SkillTarget.PASSIVE,
            where + ": " + cast.skill() + " is passive");
      }
      case Ability.Relieve relieve -> {
        knownStatus(where, relieve.status());
        needed(where, relieve.amount(), levels);
      }
      case Ability.Shorten shorten -> {
        knownStatus(where, shorten.status());
        needed(where, shorten.turns(), levels);
      }
      case Ability.Improve improve -> {
        require(improve.attribute() != null, where + ": attribute is missing");
        // A curse may well take something away.
        require(!improve.amount().isEmpty(), where + NO_VALUE);
        require(improve.amount().size() <= levels, where + TOO_MANY);
      }
      case Ability.Resist resist -> {
        require(
            resist.element() != null && resist.element() != Element.LIFE,
            where + ": needs an element other than LIFE");
        require(!resist.amount().isEmpty(), where + NO_VALUE);
        require(resist.amount().size() <= levels, where + TOO_MANY);
      }
      case Ability.ResistStatus resist -> {
        knownStatus(where, resist.status());
        require(!resist.chance().isEmpty(), where + NO_VALUE);
        require(resist.chance().size() <= levels, where + TOO_MANY);
      }
    }
  }

  private void level(String where, String id, int level, int lowest) {
    SkillDefinition skill = id == null ? null : skills.get(id);
    if (skill == null) {
      problems.accept(where + ": unknown skill " + id);
    } else {
      require(
          !id.equals(ultimateSkill),
          where + ": " + id + " is only for heroes, and only an event can teach it");
      require(level >= lowest && level <= skill.levels(), where + ": " + id + " has no level " + level);
    }
  }

  private void knownStatus(String where, String id) {
    require(id != null && statuses.contains(id), where + ": unknown status " + id);
  }

  private void needed(String where, List<Integer> values, int levels) {
    require(!values.isEmpty(), where + NO_VALUE);
    values(where, values, levels);
  }

  private void values(String where, List<Integer> values, int levels) {
    require(values.size() <= levels, where + TOO_MANY);
    require(values.stream().allMatch(value -> value >= 0), where + ": has a negative value");
  }

  private void require(boolean valid, String problem) {
    if (!valid) {
      problems.accept(problem);
    }
  }
}
