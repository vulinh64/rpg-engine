package dev.rpgengine.core.battle;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.grid.Terrain;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/**
 * Plays one computer-controlled unit at a time: heal a badly hurt ally, cure a badly afflicted one,
 * sometimes strengthen one that is about to fight, otherwise go for the most threatening opponent,
 * with a skill or from behind when possible.
 */
@RequiredArgsConstructor
public final class BattleAi {

  private static final int SKILL_CHANCE = 50;
  private static final int BUFF_CHANCE = 50;

  /** An opponent this close to a unit makes strengthening it worthwhile. */
  private static final int BUFF_DISTANCE = 6;

  /** So many ailments at once are worth a cure, even if the unit can still act. */
  private static final int MANY_AILMENTS = 2;

  private static final int HEAL_BELOW_PERCENT = 40;
  private static final int BASE_THREAT = 10;
  private static final int DISTANCE_STEP = 3;

  /** What a status that is sure to take hold is worth, in percent of the target's health. */
  private static final int STATUS_WORTH = 15;

  private final Terrain terrain;
  private final Dice dice;

  public List<BattleEvent> takeTurn(Battle battle, Combatant unit) {
    if (!unit.canAct()) {
      return List.of();
    }
    List<BattleEvent> events = new ArrayList<>();
    if (!tryHeal(battle, unit, events)
        && !tryCleanse(battle, unit, events)
        && !tryBuff(battle, unit, events)
        && !tryAttackAny(battle, unit, events)) {
      approach(battle, unit, events);
    }
    if (battle.outcome() == Outcome.ONGOING && unit.canAct()) {
      battle.finish(unit);
    }
    return List.copyOf(events);
  }

  private boolean tryHeal(Battle battle, Combatant unit, List<BattleEvent> events) {
    Optional<Combatant> hurt =
        battle.living(unit.getTeam()).stream()
            .filter(ally -> healthPercent(ally) < HEAL_BELOW_PERCENT)
            .filter(ally -> !ally.getDefinition().is(Property.UNDEAD))
            .min(Comparator.comparingInt(BattleAi::healthPercent));
    if (hurt.isEmpty()) {
      return false;
    }
    Optional<Skill> heal =
        usable(battle, unit).stream()
            .filter(skill -> skill.heal() > 0 && skill.target() == SkillTarget.ALLY)
            .max(
                Comparator.comparingInt((Skill skill) -> healed(battle, unit, skill, hurt.get()))
                    .thenComparingInt(Skill::heal));
    return heal.isPresent() && castFromReach(battle, unit, heal.get(), hurt.get(), events);
  }

  private boolean tryBuff(Battle battle, Combatant unit, List<BattleEvent> events) {
    List<Skill> buffs =
        usable(battle, unit).stream().filter(skill -> strengthens(battle, unit, skill)).toList();
    if (buffs.isEmpty() || !dice.chance(BUFF_CHANCE)) {
      return false;
    }
    List<Combatant> fighting =
        battle.living(unit.getTeam()).stream()
            .filter(ally -> nearestOpponent(battle, ally) <= BUFF_DISTANCE)
            .sorted(Comparator.comparingInt(ally -> nearestOpponent(battle, ally)))
            .toList();
    for (Skill buff : buffs) {
      for (Combatant ally : fighting) {
        if ((buff.target() == SkillTarget.ALLY || ally == unit)
            && ally.statuses().keySet().stream()
                .noneMatch(status -> buff.statuses().containsKey(status.id()))
            && buff.statuses().keySet().stream().noneMatch(ally::isProtectedFrom)
            && castFromReach(battle, unit, buff, ally, events)) {
          return true;
        }
      }
    }
    return false;
  }

  /** Attacks the most threatening opponent within reach. */
  private boolean tryAttackAny(Battle battle, Combatant unit, List<BattleEvent> events) {
    for (Combatant target : targetsByThreat(battle, unit)) {
      if (tryAttack(battle, unit, target, events)) {
        return true;
      }
    }
    return false;
  }

  private boolean tryAttack(
      Battle battle, Combatant unit, Combatant target, List<BattleEvent> events) {
    if (dice.chance(SKILL_CHANCE)) {
      for (Skill skill : bestAgainst(battle, unit, target)) {
        if (castFromReach(battle, unit, skill, target, events)) {
          return true;
        }
      }
    }
    Optional<GridPos> spot =
        battle.reachable(unit).stream()
            .filter(pos -> battle.inAttackRange(unit, pos, target))
            .max(
                Comparator.<GridPos>comparingInt(
                        pos ->
                            AttackAngle.of(pos, target.getPosition(), target.getFacing()).ordinal())
                    .thenComparing(nearestTo(unit)));
    spot.ifPresent(
        pos -> {
          moveTo(battle, unit, pos, events);
          events.addAll(battle.attack(unit, target));
        });
    return spot.isPresent();
  }

  /** Walks as far as possible along the shortest way to any opponent. */
  private void approach(Battle battle, Combatant unit, List<BattleEvent> events) {
    if (!unit.canMove()) {
      return;
    }
    Set<GridPos> reachable = battle.reachable(unit);
    Predicate<GridPos> open =
        pos -> terrain.walkable(pos) && (battle.unitAt(pos).isEmpty() || reachable.contains(pos));
    for (Combatant target : targetsByThreat(battle, unit)) {
      Optional<GridPos> step =
          Pathfinder.path(
                  unit.getPosition(), pos -> pos.distanceTo(target.getPosition()) == 1, open)
              .flatMap(path -> path.stream().filter(reachable::contains).reduce((_, last) -> last));
      if (step.isPresent()) {
        moveTo(battle, unit, step.get(), events);
        return;
      }
    }
  }

  private static boolean tryCleanse(Battle battle, Combatant unit, List<BattleEvent> events) {
    Optional<Skill> cleanse =
        usable(battle, unit).stream()
            .filter(skill -> skill.cleanses() && skill.target() == SkillTarget.ALLY)
            .findFirst();
    Optional<Combatant> afflicted =
        battle.living(unit.getTeam()).stream()
            .filter(ally -> helpless(ally) || ailments(ally).size() >= MANY_AILMENTS)
            .max(
                Comparator.comparing(BattleAi::helpless)
                    .thenComparingInt(ally -> ailments(ally).size()));
    return cleanse.isPresent()
        && afflicted.isPresent()
        && castFromReach(battle, unit, cleanse.get(), afflicted.get(), events);
  }

  private static boolean castFromReach(
      Battle battle,
      Combatant unit,
      Skill skill,
      Combatant target,
      List<BattleEvent> events) {
    // A unit healing itself can stay where it is; its own tile moves with it.
    if (target == unit) {
      events.addAll(battle.cast(unit, skill, unit.getPosition()));
      return true;
    }
    Optional<GridPos> spot =
        battle.reachable(unit).stream()
            .filter(pos -> reaches(skill, pos, target.getPosition()))
            .max(nearestTo(unit));
    spot.ifPresent(
        pos -> {
          moveTo(battle, unit, pos, events);
          events.addAll(battle.cast(unit, skill, aim(skill, pos, target.getPosition())));
        });
    return spot.isPresent();
  }

  /** Whether the skill does nothing but give buffs that are of use in this battle. */
  private static boolean strengthens(Battle battle, Combatant unit, Skill skill) {
    boolean friendly = skill.target() == SkillTarget.ALLY || skill.target() == SkillTarget.SELF;
    return friendly
        && skill.heal() == 0
        && !skill.statuses().isEmpty()
        && battle.statusesOf(skill).stream()
            .allMatch(status -> status.buff() && isOfUse(battle, unit, status));
  }

  /** Protection against an element is only of use if an opponent has a skill of that element. */
  private static boolean isOfUse(Battle battle, Combatant unit, StatusDefinition buff) {
    return buff.nullifies() == null
        || battle.living(unit.getTeam().opponent()).stream()
            .flatMap(opponent -> battle.skillsOf(opponent).stream())
            .anyMatch(skill -> skill.damage().containsKey(buff.nullifies()));
  }

  /** The health all allies would get back if the skill was aimed at one of them. */
  private static int healed(Battle battle, Combatant unit, Skill skill, Combatant target) {
    return battle.targetsOf(unit, skill, target.getPosition()).stream()
        .filter(ally -> ally.getTeam() == unit.getTeam() && !battle.healingHarms(skill, ally))
        .mapToInt(ally -> Math.min(skill.heal(), ally.getMaxHealth() - ally.getHealth()))
        .sum();
  }

  private static List<StatusDefinition> ailments(Combatant unit) {
    return unit.statuses().keySet().stream().filter(status -> !status.buff()).toList();
  }

  private static boolean helpless(Combatant unit) {
    return ailments(unit).stream().anyMatch(StatusDefinition::preventsAction);
  }

  private static int nearestOpponent(Battle battle, Combatant unit) {
    return battle.living(unit.getTeam().opponent()).stream()
        .mapToInt(opponent -> opponent.getPosition().distanceTo(unit.getPosition()))
        .min()
        .orElse(Integer.MAX_VALUE);
  }

  private static Collection<Skill> usable(Battle battle, Combatant unit) {
    return battle.skillsOf(unit).stream().filter(skill -> battle.canUse(unit, skill)).toList();
  }

  /** Skills that would do something to the target, the most effective first. */
  private static List<Skill> bestAgainst(Battle battle, Combatant unit, Combatant target) {
    return usable(battle, unit).stream()
        .filter(
            skill ->
                skill.target() == SkillTarget.ENEMY
                    || (skill.target() == SkillTarget.ALLY && battle.healingHarms(skill, target)))
        .filter(skill -> worth(battle, skill, target) > 0)
        .sorted(
            Comparator.comparingInt((Skill skill) -> worth(battle, unit, skill, target)).reversed())
        .toList();
  }

  /** The health a skill costs the target and those around it, with statuses counted as health. */
  private static int worth(Battle battle, Combatant unit, Skill skill, Combatant target) {
    int others =
        battle.targetsOf(unit, skill, target.getPosition()).stream()
            .filter(other -> other != target && other.getTeam() != unit.getTeam())
            .mapToInt(other -> worth(battle, skill, other))
            .sum();
    return worth(battle, skill, target) + others;
  }

  private static int worth(Battle battle, Skill skill, Combatant target) {
    int damage = Math.min(target.getHealth(), battle.skillDamage(skill, target));
    Set<String> active =
        target.statuses().keySet().stream()
            .map(StatusDefinition::name)
            .collect(Collectors.toSet());
    int chances =
        battle.statusChances(skill, target).entrySet().stream()
            .filter(status -> !active.contains(status.getKey()))
            .mapToInt(Map.Entry::getValue)
            .sum();
    return damage
        + target.getMaxHealth() * STATUS_WORTH * chances / 10_000
        + target.getHealth() * battle.deathChance(skill, target) / 100;
  }

  private static boolean reaches(Skill skill, GridPos from, GridPos target) {
    return skill.range() == 0
        ? skill.area(from, from).contains(target)
        : from.distanceTo(target) <= skill.range();
  }

  /** A skill without range is centred on its caster. */
  private static GridPos aim(Skill skill, GridPos from, GridPos target) {
    return skill.range() == 0 ? from : target;
  }

  private static void moveTo(
      Battle battle, Combatant unit, GridPos pos, List<BattleEvent> events) {
    if (!pos.equals(unit.getPosition())) {
      events.addAll(battle.move(unit, pos));
    }
  }

  private static List<Combatant> targetsByThreat(Battle battle, Combatant unit) {
    return battle.living(unit.getTeam().opponent()).stream()
        .sorted(Comparator.comparingInt((Combatant target) -> threat(unit, target)).reversed())
        .toList();
  }

  private static int threat(Combatant unit, Combatant target) {
    int distance = unit.getPosition().distanceTo(target.getPosition());
    return (BASE_THREAT + unit.threatFrom(target.getId())) / (distance / DISTANCE_STEP + 1);
  }

  private static int healthPercent(Combatant unit) {
    return unit.getHealth() * 100 / unit.getMaxHealth();
  }

  /** Highest for the closest tile; the coordinates only make ties predictable. */
  private static Comparator<GridPos> nearestTo(Combatant unit) {
    return Comparator.<GridPos>comparingInt(pos -> -pos.distanceTo(unit.getPosition()))
        .thenComparingInt(GridPos::x)
        .thenComparingInt(GridPos::y);
  }
}
