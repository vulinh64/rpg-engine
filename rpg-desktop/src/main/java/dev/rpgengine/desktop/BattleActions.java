package dev.rpgengine.desktop;

import dev.rpgengine.core.battle.AttackAngle;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.Skill;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/** The actions one hero can aim. */
@RequiredArgsConstructor
final class BattleActions {

  @RequiredArgsConstructor
  private static final class Attack implements BattleAction {
    private final Battle battle;
    private final Combatant hero;

    @Override
    public int range() {
      return hero.getDefinition().attackRange();
    }

    @Override
    public List<Combatant> targets(GridPos aim) {
      return battle.unitAt(aim).filter(unit -> unit.getTeam() == Team.ENEMIES).stream().toList();
    }

    @Override
    public List<BattleEvent> perform(GridPos aim) {
      return battle.attack(hero, targets(aim).getFirst());
    }

    @Override
    public String shortForecast(Combatant target) {
      return "-%d  %d%%".formatted(battle.basicDamage(hero, target), battle.hitChance(hero, target));
    }

    @Override
    public String forecast(Combatant target) {
      List<String> effects = new ArrayList<>();
      effects.add(damageText(battle.basicDamage(hero, target), target));
      int blows = hero.getDefinition().blows().size();
      if (blows > 1) {
        effects.add("in " + blows + " hits");
      }
      effects.add(battle.hitChance(hero, target) + "% to hit");
      battle
          .statusChances(hero, target)
          .forEach((status, chance) -> effects.add(status + " " + chance + "%"));
      return side(hero, target) + ": " + String.join(", ", effects);
    }
  }

  @RequiredArgsConstructor
  private static final class Steal implements BattleAction {
    private final Battle battle;
    private final Combatant hero;

    @Override
    public int range() {
      return 1;
    }

    @Override
    public List<Combatant> targets(GridPos aim) {
      return battle.unitAt(aim).filter(unit -> battle.canSteal(hero, unit)).stream().toList();
    }

    @Override
    public List<BattleEvent> perform(GridPos aim) {
      return battle.steal(hero, targets(aim).getFirst());
    }

    @Override
    public String shortForecast(Combatant target) {
      return battle.stealChance(hero, target) + "%";
    }

    @Override
    public String forecast(Combatant target) {
      return "%s: %d%% to steal"
          .formatted(side(hero, target), battle.stealChance(hero, target));
    }
  }

  @RequiredArgsConstructor
  private static final class Cast implements BattleAction {
    private final Battle battle;
    private final Combatant hero;
    private final Skill skill;

    @Override
    public int range() {
      return skill.range();
    }

    @Override
    public Set<GridPos> area(GridPos aim) {
      return skill.area(hero.getPosition(), aim);
    }

    @Override
    public List<Combatant> targets(GridPos aim) {
      return battle.targetsOf(hero, skill, aim);
    }

    @Override
    public List<BattleEvent> perform(GridPos aim) {
      return battle.cast(hero, skill, aim);
    }

    @Override
    public String shortForecast(Combatant target) {
      if (battle.resists(skill, target)) {
        return "Resist";
      }
      if (!skill.damage().isEmpty() || battle.healingHarms(skill, target)) {
        return "-" + battle.skillDamage(skill, target);
      }
      if (skill.heal() > 0) {
        return "+" + Math.min(skill.heal(), target.getMaxHealth() - target.getHealth());
      }
      if (skill.restore() > 0) {
        return "+%d RP"
            .formatted(
                Math.min(skill.restore(), target.getMaxResource() - target.getResource()));
      }
      if (skill.deathChance() > 0) {
        return battle.deathChance(skill, target) + "%";
      }
      if (skill.cleanses()) {
        return "Cure";
      }
      return battle.statusChances(skill, target).values().stream()
          .map(chance -> chance + "%")
          .collect(Collectors.joining(" "));
    }

    @Override
    public String forecast(Combatant target) {
      if (battle.resists(skill, target)) {
        return skill.name() + ": no effect";
      }
      List<String> effects = new ArrayList<>();
      boolean harmed = battle.healingHarms(skill, target);
      if (!skill.damage().isEmpty() || harmed) {
        effects.add(damageText(battle.skillDamage(skill, target), target));
      }
      if (harmed && target.getTeam() != hero.getTeam()) {
        return skill.name() + ": " + effects.getFirst();
      }
      if (skill.heal() > 0 && !harmed) {
        effects.add("heals " + skill.heal());
      }
      if (skill.restore() > 0) {
        effects.add("restores " + skill.restore() + " RP");
      }
      battle
          .statusChances(skill, target)
          .forEach((status, chance) -> effects.add(status + " " + chance + "%"));
      if (skill.dispels()) {
        effects.add("ends buffs");
      }
      if (skill.cleanses()) {
        effects.add("cures all ailments");
      }
      if (skill.leechPercent() > 0 && !target.getDefinition().is(Property.BLANK)) {
        effects.add("drains " + skill.leechPercent() + "% as HP");
      }
      if (skill.deathChance() > 0) {
        effects.add("Death " + battle.deathChance(skill, target) + "%");
      }
      return skill.name() + ": " + String.join(", ", effects);
    }
  }

  /** An item; the effect of a battle item is that of its skill, or null for other items. */
  @RequiredArgsConstructor
  private static final class Use implements BattleAction {
    private final Battle battle;
    private final Combatant hero;
    private final ItemDefinition item;
    private final Cast effect;

    @Override
    public int range() {
      return battle.itemRange(item);
    }

    @Override
    public Set<GridPos> area(GridPos aim) {
      return effect == null ? Set.of(aim) : effect.area(aim);
    }

    @Override
    public List<Combatant> targets(GridPos aim) {
      return battle.itemTargets(hero, item, aim);
    }

    @Override
    public List<BattleEvent> perform(GridPos aim) {
      return battle.useItem(hero, item, aim);
    }

    @Override
    public String shortForecast(Combatant target) {
      if (effect != null) {
        return effect.shortForecast(target);
      }
      if (item.heal() > 0) {
        int missing = target.getMaxHealth() - target.getHealth();
        int least = Math.min(item.heal(), missing);
        int most = Math.min(item.heal() + item.healExtra(), missing);
        return "+" + ItemText.range(least, most - least);
      }
      return item.restore() > 0
          ? "+" + Math.min(item.restore(), target.getMaxResource() - target.getResource()) + " RP"
          : "Cure";
    }

    @Override
    public String forecast(Combatant target) {
      return effect == null
          ? item.name() + ": " + shortForecast(target)
          : effect.forecast(target);
    }
  }

  private final Battle battle;
  private final Combatant hero;

  BattleAction attack() {
    return new Attack(battle, hero);
  }

  BattleAction steal() {
    return new Steal(battle, hero);
  }

  BattleAction cast(Skill skill) {
    return new Cast(battle, hero, skill);
  }

  BattleAction use(ItemDefinition item) {
    Optional<Cast> effect =
        item.kind() == ItemKind.BATTLE
            ? Optional.of(new Cast(battle, hero, battle.skillOf(item)))
            : Optional.empty();
    return new Use(battle, hero, item, effect.orElse(null));
  }

  private static String side(Combatant hero, Combatant target) {
    return switch (AttackAngle.of(hero.getPosition(), target.getPosition(), target.getFacing())) {
      case BACK -> "From behind";
      case SIDE -> "From the side";
      case FRONT -> "From the front";
    };
  }

  private static String damageText(int damage, Combatant target) {
    return damage + " damage" + (damage >= target.getHealth() ? " (defeats)" : "");
  }
}
