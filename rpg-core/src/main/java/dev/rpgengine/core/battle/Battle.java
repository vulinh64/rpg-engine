package dev.rpgengine.core.battle;

import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.grid.Terrain;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * Turn-based battle on a map. Teams alternate; in its phase each unit may move around within its
 * area until it acts, once. Every method that changes something returns the events it caused, in
 * order, and rejects illegal actions with an exception.
 */
public final class Battle {

  public static final String PHYSICAL = "physical";

  private static final int MINIMUM_DAMAGE = 1;

  private final Terrain terrain;
  private final Map<String, StatusDefinition> statuses;
  private final Dice dice;
  @Getter private final List<Combatant> units;
  @Getter private Team activeTeam = Team.HEROES;
  @Getter private int round = 1;

  public Battle(
      Terrain terrain,
      List<Combatant> units,
      Map<String, StatusDefinition> statuses,
      Dice dice) {
    this.terrain = terrain;
    this.units = List.copyOf(units);
    this.statuses = Map.copyOf(statuses);
    this.dice = dice;
  }

  public Outcome outcome() {
    if (living(Team.HEROES).isEmpty()) {
      return Outcome.LOST;
    }
    return living(Team.ENEMIES).isEmpty() ? Outcome.WON : Outcome.ONGOING;
  }

  public List<Combatant> living(Team team) {
    return units.stream().filter(unit -> unit.isAlive() && unit.getTeam() == team).toList();
  }

  public Optional<Combatant> unitAt(GridPos pos) {
    return units.stream()
        .filter(unit -> unit.isAlive() && unit.getPosition().equals(pos))
        .findFirst();
  }

  public Combatant unit(String id) {
    return units.stream()
        .filter(unit -> unit.getId().equals(id))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("No unit " + id));
  }

  /** True when nobody on the active team can do anything more. */
  public boolean phaseComplete() {
    return living(activeTeam).stream().noneMatch(Combatant::canAct);
  }

  /**
   * Tiles the unit can stand on this turn, including its own. They depend on where it began the
   * turn, so moving around doesn't use them up. Allies can be walked through.
   */
  public Set<GridPos> reachable(Combatant unit) {
    if (!unit.canMove()) {
      return Set.of(unit.getPosition());
    }
    return movementArea(unit).stream()
        .filter(pos -> pos.equals(unit.getPosition()) || unitAt(pos).isEmpty())
        .collect(Collectors.toUnmodifiableSet());
  }

  public boolean inAttackRange(Combatant attacker, GridPos from, Combatant target) {
    return from.distanceTo(target.getPosition()) <= attacker.getDefinition().attackRange();
  }

  public boolean canUse(Combatant caster, SkillDefinition skill) {
    return caster.canCast()
        && caster.getDefinition().skills().contains(skill.id())
        && caster.getResource() >= skill.cost();
  }

  /** Units the skill would affect when aimed at the tile. */
  public List<Combatant> targetsOf(Combatant caster, SkillDefinition skill, GridPos aim) {
    Team side =
        skill.target() == SkillTarget.ENEMY ? caster.getTeam().opponent() : caster.getTeam();
    return living(side).stream()
        .filter(unit -> unit.getPosition().distanceTo(aim) <= skill.radius())
        .toList();
  }

  /** Walks to a reachable tile. Can be repeated until the unit acts. */
  public List<BattleEvent> move(Combatant unit, GridPos destination) {
    requireActive(unit);
    if (!unit.canMove() || !reachable(unit).contains(destination)) {
      throw new IllegalArgumentException(unit.getId() + " can't move to " + destination);
    }
    List<GridPos> path =
        Pathfinder.path(unit.getPosition(), destination::equals, movementArea(unit)::contains)
            .orElseThrow();
    if (path.isEmpty()) {
      return List.of();
    }
    GridPos beforeLast = path.size() > 1 ? path.get(path.size() - 2) : unit.getPosition();
    unit.setFacing(Direction.towards(beforeLast, destination));
    unit.setPosition(destination);
    return List.of(BattleEvent.builder().type(Type.MOVED).actor(unit.getId()).path(path).build());
  }

  /** Turns a unit on the spot; free until it has acted. */
  public void face(Combatant unit, Direction direction) {
    requireActive(unit);
    unit.setFacing(direction);
  }

  /** Basic attack. From behind it always connects; from the side it can't be evaded. */
  public List<BattleEvent> attack(Combatant attacker, Combatant target) {
    requireActive(attacker);
    if (!target.isAlive()
        || target.getTeam() == attacker.getTeam()
        || !inAttackRange(attacker, attacker.getPosition(), target)) {
      throw new IllegalArgumentException(attacker.getId() + " can't attack " + target.getId());
    }
    attacker.setFacing(Direction.towards(attacker.getPosition(), target.getPosition()));
    attacker.setDone(true);

    AttackAngle angle =
        AttackAngle.of(attacker.getPosition(), target.getPosition(), target.getFacing());
    if (angle != AttackAngle.BACK && !dice.chance(attacker.accuracy())) {
      return List.of(event(Type.MISSED, attacker, target, 0, null));
    }
    if (angle == AttackAngle.FRONT && dice.chance(target.evasion())) {
      return List.of(event(Type.EVADED, attacker, target, 0, null));
    }
    int damage = basicDamage(attacker, target);
    boolean critical = dice.chance(attacker.getDefinition().critChance());
    if (critical) {
      damage += damage * attacker.getDefinition().critBonus() / 100;
    }
    List<BattleEvent> events = new ArrayList<>();
    events.add(event(critical ? Type.CRITICAL_HIT : Type.HIT, attacker, target, damage, null));
    hurt(attacker, target, damage, events);
    return List.copyOf(events);
  }

  /** Damage of a basic attack that connects without a critical hit. */
  public int basicDamage(Combatant attacker, Combatant target) {
    int raw = attacker.getStats().attack() + attacker.getDefinition().weaponPower();
    int blocked =
        target.getStats().defence()
            + target.getDefinition().armor()
            + target.getDefinition().resistances().getOrDefault(PHYSICAL, 0);
    return Math.max(MINIMUM_DAMAGE, raw - blocked);
  }

  /** Percent chance that a basic attack connects from where the attacker stands now. */
  public int hitChance(Combatant attacker, Combatant target) {
    int accuracy = Math.clamp(attacker.accuracy(), 0, 100);
    int evasion = Math.clamp(target.evasion(), 0, 100);
    return switch (AttackAngle.of(
        attacker.getPosition(), target.getPosition(), target.getFacing())) {
      case BACK -> 100;
      case SIDE -> accuracy;
      case FRONT -> accuracy * (100 - evasion) / 100;
    };
  }

  /** Damage the skill does to the target. Skills never miss. */
  public int skillDamage(SkillDefinition skill, Combatant target) {
    Map<String, Integer> resistances = target.getDefinition().resistances();
    return skill.damage().entrySet().stream()
        .mapToInt(
            entry -> Math.max(0, entry.getValue() - resistances.getOrDefault(entry.getKey(), 0)))
        .sum();
  }

  /** Names of the statuses the skill can cause, with the percent chance after resistances. */
  public Map<String, Integer> statusChances(SkillDefinition skill, Combatant target) {
    Map<String, Integer> resistances = target.getDefinition().statusResistances();
    return skill.statuses().entrySet().stream()
        .collect(
            Collectors.toMap(
                entry -> statuses.get(entry.getKey()).name(),
                entry ->
                    entry.getValue() * (100 - resistances.getOrDefault(entry.getKey(), 0)) / 100));
  }

  public List<BattleEvent> cast(Combatant caster, SkillDefinition skill, GridPos aim) {
    requireActive(caster);
    GridPos center = skill.target() == SkillTarget.SELF ? caster.getPosition() : aim;
    if (!canUse(caster, skill) || caster.getPosition().distanceTo(center) > skill.range()) {
      throw new IllegalArgumentException(caster.getId() + " can't cast " + skill.id());
    }
    caster.changeResource(-skill.cost());
    if (!center.equals(caster.getPosition())) {
      caster.setFacing(Direction.towards(caster.getPosition(), center));
    }
    caster.setDone(true);
    List<BattleEvent> events = new ArrayList<>();
    events.add(event(Type.SKILL_USED, caster, null, 0, skill.name()));
    for (Combatant target : targetsOf(caster, skill, center)) {
      applySkill(caster, skill, target, events);
    }
    return List.copyOf(events);
  }

  /** Ends the unit's turn without acting. */
  public void finish(Combatant unit) {
    requireActive(unit);
    unit.setDone(true);
  }

  /** Hands over to the other team and applies its status effects. */
  public List<BattleEvent> endPhase() {
    if (outcome() != Outcome.ONGOING) {
      throw new IllegalStateException("The battle is over");
    }
    activeTeam = activeTeam.opponent();
    if (activeTeam == Team.HEROES) {
      round++;
    }
    List<BattleEvent> events = new ArrayList<>();
    events.add(
        BattleEvent.builder()
            .type(Type.PHASE_STARTED)
            .detail(activeTeam.name())
            .amount(round)
            .build());
    for (Combatant unit : living(activeTeam)) {
      unit.setTurnStart(unit.getPosition());
      unit.setDone(false);
      tickStatuses(unit, events);
    }
    return List.copyOf(events);
  }

  private void applySkill(
      Combatant caster, SkillDefinition skill, Combatant target, List<BattleEvent> events) {
    if (!skill.damage().isEmpty()) {
      int dealt = hurt(caster, target, skillDamage(skill, target), events);
      drain(caster, skill, target, dealt, events);
    }
    if (skill.heal() > 0 && target.isAlive()) {
      int healed = target.changeHealth(skill.heal());
      events.add(event(Type.HEALED, caster, target, healed, null));
    }
    skill.statuses().entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .takeWhile(_ -> target.isAlive())
        .forEach(entry -> inflict(caster, target, entry.getKey(), entry.getValue(), events));
  }

  private void inflict(
      Combatant caster, Combatant target, String statusId, int chance, List<BattleEvent> events) {
    if (!dice.chance(chance)) {
      return;
    }
    StatusDefinition status = statuses.get(statusId);
    int resistance = target.getDefinition().statusResistances().getOrDefault(statusId, 0);
    if (dice.chance(resistance)) {
      events.add(event(Type.STATUS_RESISTED, caster, target, 0, status.name()));
      return;
    }
    target.putStatus(status, status.turns());
    events.add(event(Type.STATUS_APPLIED, caster, target, status.turns(), status.name()));
  }

  /** Applies damage from a unit with everything it triggers, and returns the health lost. */
  private int hurt(Combatant source, Combatant target, int damage, List<BattleEvent> events) {
    int lost = -target.changeHealth(-damage);
    events.add(event(Type.DAMAGED, target, null, lost, null));
    target.addThreat(source.getId(), lost);
    if (!target.isAlive()) {
      defeat(target, events);
    } else if (lost > 0) {
      List.copyOf(target.statuses().keySet()).stream()
          .filter(status -> dice.chance(status.endsOnHitPercent()))
          .forEach(status -> endStatus(target, status, events));
    }
    return lost;
  }

  private void defeat(Combatant unit, List<BattleEvent> events) {
    unit.clearStatuses();
    events.add(event(Type.DEFEATED, unit, null, 0, null));
    if (unit.getTeam() == Team.ENEMIES) {
      living(Team.HEROES).stream()
          .filter(hero -> hero.getDefinition().resourceSource() == ResourceSource.SLAYING)
          .forEach(hero -> hero.changeResource(unit.getDefinition().slayReward()));
    }
  }

  private void tickStatuses(Combatant unit, List<BattleEvent> events) {
    for (Map.Entry<StatusDefinition, Integer> entry : List.copyOf(unit.statuses().entrySet())) {
      StatusDefinition status = entry.getKey();
      if (entry.getValue() <= 0) {
        endStatus(unit, status, events);
        continue;
      }
      unit.putStatus(status, entry.getValue() - 1);
      int percent = status.healthPercentPerTurn();
      if (percent != 0) {
        int change = unit.getMaxHealth() * percent / 100;
        int amount = unit.changeHealth(change == 0 ? Integer.signum(percent) : change);
        Type type = percent > 0 ? Type.HEALED : Type.DAMAGED;
        events.add(event(type, unit, unit, Math.abs(amount), status.name()));
      }
      if (!unit.isAlive()) {
        defeat(unit, events);
        return;
      }
    }
  }

  /** Every tile within walking distance of where the unit began the turn, allies' tiles included. */
  private Set<GridPos> movementArea(Combatant unit) {
    return Pathfinder.reachable(unit.getTurnStart(), unit.getStats().move(), passableFor(unit))
        .keySet();
  }

  private Predicate<GridPos> passableFor(Combatant unit) {
    return pos ->
        terrain.walkable(pos)
            && unitAt(pos).map(other -> other.getTeam() == unit.getTeam()).orElse(true);
  }

  private void requireActive(Combatant unit) {
    if (outcome() != Outcome.ONGOING || unit.getTeam() != activeTeam || !unit.canAct()) {
      throw new IllegalStateException(unit.getId() + " can't act now");
    }
  }

  private static void drain(
      Combatant caster,
      SkillDefinition skill,
      Combatant target,
      int dealt,
      List<BattleEvent> events) {
    if (skill.drainPercent() > 0 && target.getDefinition().drainable()) {
      int gained = caster.changeResource(dealt * skill.drainPercent() / 100);
      events.add(event(Type.DRAINED, caster, target, gained, null));
    }
  }

  private static void endStatus(
      Combatant unit, StatusDefinition status, List<BattleEvent> events) {
    unit.removeStatus(status);
    events.add(event(Type.STATUS_ENDED, unit, null, 0, status.name()));
  }

  private static BattleEvent event(
      Type type, Combatant actor, Combatant target, int amount, String detail) {
    return BattleEvent.builder()
        .type(type)
        .actor(actor.getId())
        .target(target == null ? null : target.getId())
        .amount(amount)
        .detail(detail)
        .build();
  }
}
