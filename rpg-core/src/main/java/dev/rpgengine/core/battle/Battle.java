package dev.rpgengine.core.battle;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.grid.Terrain;
import dev.rpgengine.core.item.Inventory;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.ResourceSource;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.Strike;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Getter;

/**
 * Turn-based battle on a map. Teams alternate; in its phase each unit may move around within its
 * area until it acts, once. Every method that changes something returns the events it caused, in
 * order, and rejects illegal actions with an exception.
 */
public final class Battle {

  private static final int MINIMUM_DAMAGE = 1;
  private static final int WEAKNESS_PERCENT = 50;

  /** How much less damage spells do to {@link Property#HERO}. */
  private static final int HERO_PERCENT = 10;

  /** What events call being killed at once. */
  private static final String DEATH = "Death";
  private static final int ITEM_RANGE = 2;
  private static final int STEAL_RANGE = 1;

  private final Terrain terrain;
  private final Map<String, StatusDefinition> statuses;
  private final Map<String, SkillDefinition> skills;
  private final Map<String, ItemDefinition> items;

  /** What the heroes carry; it changes as they use and steal items. */
  private final Inventory inventory;

  private final Dice dice;
  @Getter private final List<Combatant> units;
  @Getter private Team activeTeam = Team.HEROES;
  @Getter private int round = 1;

  /** Without an inventory the heroes carry nothing. */
  @Builder
  private Battle(
      Terrain terrain,
      List<Combatant> units,
      Map<String, StatusDefinition> statuses,
      Map<String, SkillDefinition> skills,
      Map<String, ItemDefinition> items,
      Inventory inventory,
      Dice dice) {
    this.terrain = terrain;
    this.units = List.copyOf(units);
    this.statuses = statuses == null ? Collections.emptyMap() : Map.copyOf(statuses);
    this.skills = skills == null ? Collections.emptyMap() : Map.copyOf(skills);
    this.items = items == null ? Collections.emptyMap() : Map.copyOf(items);
    this.inventory = inventory == null ? new Inventory() : inventory;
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

  /** The skills the unit has learned, at its levels and with its spell power. */
  public List<Skill> skillsOf(Combatant unit) {
    return unit.getDefinition().skills().stream()
        .filter(known -> known.level() > 0)
        .map(known -> skills.get(known.skill()).at(known.level()))
        .filter(skill -> skill.target() != SkillTarget.PASSIVE)
        .map(skill -> skill.castBy(unit.getStats()))
        .toList();
  }

  public boolean canUse(Combatant caster, Skill skill) {
    return caster.canCast()
        && skill.target() != SkillTarget.PASSIVE
        && caster.getDefinition().skills().stream()
            .anyMatch(
                known -> known.skill().equals(skill.id()) && known.level() == skill.level())
        && caster.getResource() >= skill.cost();
  }

  /** Units the skill would affect when aimed at the tile. */
  public List<Combatant> targetsOf(Combatant caster, Skill skill, GridPos aim) {
    Set<GridPos> area = skill.area(caster.getPosition(), aim);
    return units.stream()
        .filter(Combatant::isAlive)
        .filter(unit -> area.contains(unit.getPosition()) && affects(caster, skill, unit))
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

    List<BattleEvent> events = new ArrayList<>();
    for (Strike blow : attacker.getDefinition().blows()) {
      if (target.isAlive()) {
        strike(attacker, target, blow, events);
      }
    }
    trample(attacker, target, events);
    return List.copyOf(events);
  }

  /** Damage of a basic attack if all of its blows connect without a critical hit. */
  public int basicDamage(Combatant attacker, Combatant target) {
    return attacker.getDefinition().blows().stream()
        .mapToInt(blow -> basicDamage(attacker, target, blow, false))
        .sum();
  }

  /**
   * Percent chance that a basic attack, or its first blow, connects from where the attacker stands
   * now. A shield doesn't help against attacks from behind.
   */
  public int hitChance(Combatant attacker, Combatant target) {
    UnitDefinition unit = attacker.getDefinition();
    AttackAngle angle = angle(attacker, target);
    int unblocked = angle == AttackAngle.BACK ? 100 : 100 - target.block();
    return aimChance(attacker, target, unit.during(unit.blows().getFirst()), angle)
        * unblocked
        / 100;
  }

  /** Damage the skill does to the target, healing that harms it included. Skills never miss. */
  public int skillDamage(Skill skill, Combatant target) {
    int damage = elementalDamage(skill.damage(), target);
    if (target.getDefinition().is(Property.HERO)) {
      int life = elementalDamage(Element.LIFE, skill.damage().getOrDefault(Element.LIFE, 0), target);
      damage -= (damage - life) * HERO_PERCENT / 100;
    }
    return healingHarms(skill, target) ? damage + skill.heal() : damage;
  }

  /** Whether what the skill heals is damage to the target instead. */
  public boolean healingHarms(Skill skill, Combatant target) {
    return skill.heal() > 0 && target.getDefinition().is(Property.UNDEAD);
  }

  /** Whether the skill does nothing at all to the target. */
  public boolean resists(Skill skill, Combatant target) {
    return skill.element() == Element.LIFE && target.getDefinition().is(Property.BLANK);
  }

  /** Names of the statuses the skill can cause, with the percent chance after resistances. */
  public Map<String, Integer> statusChances(Skill skill, Combatant target) {
    return resists(skill, target) ? Collections.emptyMap() : chances(skill.statuses(), target);
  }

  /** The statuses the skill can cause. */
  public List<StatusDefinition> statusesOf(Skill skill) {
    return skill.statuses().keySet().stream().map(statuses::get).toList();
  }

  /** Percent chance that the skill kills the target at once. */
  public int deathChance(Skill skill, Combatant target) {
    UnitDefinition unit = target.getDefinition();
    return unit.is(Property.BLANK) || unit.deathless() ? 0 : skill.deathChance();
  }

  /** The same for the statuses a basic attack can cause when it connects. */
  public Map<String, Integer> statusChances(Combatant attacker, Combatant target) {
    UnitDefinition unit = attacker.getDefinition();
    Map<String, Integer> all = new TreeMap<>();
    for (Strike blow : unit.blows()) {
      chances(Skill.statuses(unit.during(blow).onHit(), 1), target)
          .forEach(
              (status, chance) ->
                  all.merge(status, chance, (one, two) -> one + two - one * two / 100));
    }
    return all;
  }

  public List<BattleEvent> cast(Combatant caster, Skill skill, GridPos aim) {
    requireActive(caster);
    GridPos center = skill.target() == SkillTarget.SELF ? caster.getPosition() : aim;
    if (!canUse(caster, skill) || caster.getPosition().distanceTo(center) > skill.range()) {
      throw new IllegalArgumentException(caster.getId() + " can't cast " + skill.id());
    }
    caster.changeResource(-skill.cost());
    act(caster, center);
    List<BattleEvent> events = new ArrayList<>();
    events.add(event(Type.SKILL_USED, caster, null, 0, skill.name()));
    for (Combatant target : targetsOf(caster, skill, center)) {
      applySkill(caster, skill, target, events);
    }
    return List.copyOf(events);
  }

  /** The skill a battle item sets off. It doesn't depend on who uses it. */
  public Skill skillOf(ItemDefinition item) {
    Ability.Cast cast =
        item.cast().orElseThrow(() -> new IllegalArgumentException(item.id() + " casts nothing"));
    return skills.get(cast.skill()).at(cast.level());
  }

  /** How far away a tile can be to use the item on it. */
  public int itemRange(ItemDefinition item) {
    if (item.kind() != ItemKind.BATTLE) {
      return ITEM_RANGE;
    }
    Skill skill = skillOf(item);
    return skill.target() == SkillTarget.SELF ? 0 : skill.range();
  }

  /** Units the item would do something for or to when used on the tile. */
  public List<Combatant> itemTargets(Combatant user, ItemDefinition item, GridPos aim) {
    if (user.getPosition().distanceTo(aim) > itemRange(item)) {
      return List.of();
    }
    return switch (item.kind()) {
      case BATTLE -> targetsOf(user, skillOf(item), aim);
      case CONSUMABLE ->
          unitAt(aim)
              .filter(unit -> unit.getTeam() == user.getTeam() && helps(item, unit))
              .stream()
              .toList();
      case BOOST, EQUIPMENT -> List.of();
    };
  }

  public List<BattleEvent> useItem(Combatant user, ItemDefinition item, GridPos aim) {
    requireActive(user);
    List<Combatant> targets = itemTargets(user, item, aim);
    if (targets.isEmpty()) {
      throw new IllegalArgumentException(user.getId() + " can't use " + item.id() + " there");
    }
    inventory.removeOne(item.id());
    act(user, aim);
    List<BattleEvent> events = new ArrayList<>();
    events.add(event(Type.ITEM_USED, user, null, 0, item.name()));
    for (Combatant target : targets) {
      if (item.kind() == ItemKind.BATTLE) {
        applySkill(user, skillOf(item), target, events);
      } else {
        consume(user, item, target, events);
      }
    }
    return List.copyOf(events);
  }

  public boolean canSteal(Combatant thief, Combatant target) {
    return thief.canAct()
        && thief.getDefinition().canSteal()
        && target.isAlive()
        && target.getTeam() != thief.getTeam()
        && target.getDefinition().carries() != null
        && !target.isRobbed()
        && thief.getPosition().distanceTo(target.getPosition()) <= STEAL_RANGE;
  }

  /** Percent chance of stealing from where the thief stands now. */
  public int stealChance(Combatant thief, Combatant target) {
    AttackAngle angle =
        AttackAngle.of(thief.getPosition(), target.getPosition(), target.getFacing());
    int bonus =
        switch (angle) {
          case FRONT -> 0;
          case SIDE -> 15;
          case BACK -> 35;
        };
    return Math.min(100, target.getDefinition().carries().chance() + bonus);
  }

  /** Tries to take what the target carries. Each unit can be robbed once. */
  public List<BattleEvent> steal(Combatant thief, Combatant target) {
    requireActive(thief);
    if (!canSteal(thief, target)) {
      throw new IllegalArgumentException(thief.getId() + " can't rob " + target.getId());
    }
    int chance = stealChance(thief, target);
    act(thief, target.getPosition());
    if (!dice.chance(chance)) {
      return List.of(event(Type.STEAL_FAILED, thief, target, 0, null));
    }
    String item = target.getDefinition().carries().item();
    target.setRobbed(true);
    inventory.add(item, 1);
    return List.of(event(Type.STOLEN, thief, target, 1, items.get(item).name()));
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
      regenerate(unit, events);
    }
    return List.copyOf(events);
  }

  /** Status names with their chances after the target's resistances. */
  private Map<String, Integer> chances(Map<String, Integer> statusIds, Combatant target) {
    Map<String, Integer> resistances = target.getDefinition().statusResistances();
    return statusIds.entrySet().stream()
        .collect(
            Collectors.toMap(
                entry -> statuses.get(entry.getKey()).name(),
                entry ->
                    target.isProtectedFrom(entry.getKey())
                        ? 0
                        : entry.getValue()
                            * Math.max(0, 100 - resistances.getOrDefault(entry.getKey(), 0))
                            / 100));
  }

  /** Uses up the unit's action, looking at the tile it is aimed at. */
  private void act(Combatant unit, GridPos aim) {
    if (!aim.equals(unit.getPosition())) {
      unit.setFacing(Direction.towards(unit.getPosition(), aim));
    }
    unit.setDone(true);
  }

  private boolean affects(Combatant caster, Skill skill, Combatant unit) {
    boolean opponent = unit.getTeam() != caster.getTeam();
    return switch (skill.target()) {
      case ENEMY -> opponent;
      case ALLY -> !opponent || healingHarms(skill, unit);
      case SELF -> !opponent;
      case PASSIVE -> false;
    };
  }

  /** One blow of a basic attack: unless it's from behind, it can miss, be evaded or be blocked. */
  private void strike(
      Combatant attacker, Combatant target, Strike strike, List<BattleEvent> events) {
    UnitDefinition blow = attacker.getDefinition().during(strike);
    AttackAngle angle = angle(attacker, target);
    if (angle != AttackAngle.BACK) {
      int accuracy = Math.clamp(attacker.accuracy(blow), 0, 100);
      if (!dice.chance(accuracy)) {
        events.add(event(Type.MISSED, attacker, target, 0, null));
        return;
      }
      // What the target takes off the accuracy, as a share of the attacks that didn't miss.
      int evaded = accuracy - aimChance(attacker, target, blow, angle);
      if (dice.chance(evaded * 100 / Math.max(1, accuracy))) {
        events.add(event(Type.EVADED, attacker, target, 0, null));
        return;
      }
      if (target.block() > 0 && dice.chance(target.block())) {
        events.add(event(Type.BLOCKED, attacker, target, 0, null));
        return;
      }
    }
    boolean critical = dice.chance(blow.critChance());
    int damage = basicDamage(attacker, target, strike, critical);
    events.add(event(critical ? Type.CRITICAL_HIT : Type.HIT, attacker, target, damage, null));
    hurt(attacker, target, damage, events);
    inflictAll(
        attacker,
        target,
        Skill.statuses(blow.onHit(), 1),
        Skill.strengths(blow.onHit(), 1),
        attacker.getStats().ailmentTurns(),
        events);
  }

  /** Hurts everyone around the target but the attacker's own side, whatever became of the target. */
  private void trample(Combatant attacker, Combatant target, List<BattleEvent> events) {
    UnitDefinition unit = attacker.getDefinition();
    List<Combatant> around =
        living(target.getTeam()).stream()
            .filter(other -> other != target)
            .filter(other -> areNeighbours(other.getPosition(), target.getPosition()))
            .toList();
    if (unit.tramplePercent() == 0 || around.isEmpty()) {
      return;
    }
    int attack = attacker.getStats().attack() + unit.weaponPower();
    int damage = Math.max(MINIMUM_DAMAGE, attack * unit.tramplePercent() / 100);
    events.add(event(Type.TRAMPLED, attacker, target, damage, null));
    around.forEach(other -> hurt(attacker, other, damage, events));
  }

  private void applySkill(
      Combatant caster, Skill skill, Combatant target, List<BattleEvent> events) {
    if (resists(skill, target)) {
      events.add(event(Type.STATUS_RESISTED, caster, target, 0, skill.name()));
      return;
    }
    boolean harmed = healingHarms(skill, target);
    if (!skill.damage().isEmpty() || harmed) {
      int dealt = hurt(caster, target, skillDamage(skill, target), events);
      drain(caster, skill, target, dealt, events);
    }
    if (harmed && target.getTeam() != caster.getTeam()) {
      // The rest of a healing spell is meant for allies.
      return;
    }
    if (skill.heal() > 0 && !harmed && target.isAlive()) {
      int healed = target.changeHealth(skill.heal());
      events.add(event(Type.HEALED, caster, target, healed, null));
    }
    if (skill.restore() > 0 && target.isAlive()) {
      int restored = target.changeResource(skill.restore());
      events.add(event(Type.RESTORED, caster, target, restored, null));
    }
    cure(target, skill.cures(), events);
    List.copyOf(target.statuses().keySet()).stream()
        .filter(status -> status.buff() ? skill.dispels() : skill.cleanses())
        .forEach(status -> endStatus(target, status, events));
    inflictAll(
        caster, target, skill.statuses(), skill.strengths(), skill.ailmentTurns(), events);
    if (skill.deathChance() > 0 && target.isAlive()) {
      kill(caster, target, deathChance(skill, target), events);
    }
  }

  private void kill(Combatant caster, Combatant target, int chance, List<BattleEvent> events) {
    if (chance == 0) {
      events.add(event(Type.STATUS_RESISTED, caster, target, 0, DEATH));
    } else if (dice.chance(chance)) {
      events.add(event(Type.STATUS_APPLIED, caster, target, 0, DEATH));
      hurt(caster, target, target.getHealth(), events);
    }
  }

  private void inflictAll(
      Combatant caster,
      Combatant target,
      Map<String, Integer> statusIds,
      Map<String, Integer> strengths,
      int extraTurns,
      List<BattleEvent> events) {
    statusIds.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .takeWhile(_ -> target.isAlive())
        .forEach(
            entry -> {
              StatusDefinition status =
                  statuses.get(entry.getKey()).at(strengths.getOrDefault(entry.getKey(), 1));
              inflict(caster, target, status, entry.getValue(), extraTurns, events);
            });
  }

  private void inflict(
      Combatant caster,
      Combatant target,
      StatusDefinition status,
      int chance,
      int extraTurns,
      List<BattleEvent> events) {
    if (!dice.chance(chance)) {
      return;
    }
    int resistance = target.getDefinition().statusResistances().getOrDefault(status.id(), 0);
    if (target.isProtectedFrom(status.id()) || dice.chance(resistance)) {
      events.add(event(Type.STATUS_RESISTED, caster, target, 0, status.name()));
      return;
    }
    int usual = dice.between(status.turns(), Math.max(status.turns(), status.mostTurns()));
    if (status.longerWithIntelligence()) {
      usual += extraTurns;
    }
    int turns =
        Math.max(1, usual - target.getStats().statusTurns().getOrDefault(status.id(), 0));
    target.putStatus(status, turns);
    events.add(event(Type.STATUS_APPLIED, caster, target, turns, status.name()));
    cure(target, status.prevents(), events);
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
      int change = healthChange(status, unit);
      if (change != 0) {
        int amount = unit.changeHealth(change);
        Type type = change > 0 ? Type.HEALED : Type.DAMAGED;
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

  private void consume(
      Combatant user, ItemDefinition item, Combatant target, List<BattleEvent> events) {
    if (item.heal() > 0) {
      int amount = dice.between(item.heal(), item.heal() + item.healExtra());
      events.add(event(Type.HEALED, user, target, target.changeHealth(amount), null));
    }
    if (item.restore() > 0) {
      events.add(event(Type.RESTORED, user, target, target.changeResource(item.restore()), null));
    }
    cure(target, item.cures(), events);
    if (item.cleanses()) {
      List.copyOf(target.statuses().keySet()).stream()
          .filter(status -> !status.buff())
          .forEach(status -> endStatus(target, status, events));
    }
    item.effects().forEach(id -> inflict(user, target, statuses.get(id), 100, 0, events));
  }

  private static void cure(
      Combatant target, Collection<String> statusIds, List<BattleEvent> events) {
    List.copyOf(target.statuses().keySet()).stream()
        .filter(status -> statusIds.contains(status.id()))
        .forEach(status -> endStatus(target, status, events));
  }

  /** What the status does to the unit's health this turn. Relief can take away all of a loss. */
  private static int healthChange(StatusDefinition status, Combatant unit) {
    int percent = status.healthPercentPerTurn();
    int change = unit.getMaxHealth() * percent / 100;
    if (change == 0) {
      change = Integer.signum(percent);
    }
    int relief = unit.getStats().statusRelief().getOrDefault(status.id(), 0);
    return change < 0 ? Math.min(0, change + relief) : change;
  }

  private static AttackAngle angle(Combatant attacker, Combatant target) {
    return AttackAngle.of(attacker.getPosition(), target.getPosition(), target.getFacing());
  }

  private static boolean areNeighbours(GridPos one, GridPos other) {
    return Math.abs(one.x() - other.x()) <= 1 && Math.abs(one.y() - other.y()) <= 1;
  }

  /**
   * Percent chance that a blow neither misses nor is evaded. From the front the target's evasion is
   * taken off the accuracy, so accuracy above 100 makes up for it. Elusion works from the side as
   * well.
   */
  private static int aimChance(
      Combatant attacker, Combatant target, UnitDefinition blow, AttackAngle angle) {
    int fromTheSide = attacker.accuracy(blow) - target.getStats().elusion();
    int chance =
        switch (angle) {
          case BACK -> 100;
          case SIDE -> fromTheSide;
          case FRONT -> fromTheSide - Math.max(0, target.evasion());
        };
    return Math.clamp(chance, 0, 100);
  }

  /**
   * A critical hit raises the attack before anything blocks it. The share of the blow counts after
   * the defence, which would otherwise weigh more on each of two blows than on a single one.
   */
  private static int basicDamage(
      Combatant attacker, Combatant target, Strike strike, boolean critical) {
    UnitDefinition blow = attacker.getDefinition().during(strike);
    int attack = attacker.getStats().attack() + blow.weaponPower();
    int raw = critical ? attack + attack * blow.critBonus() / 100 : attack;
    int blocked =
        target.getStats().defence()
            + target.getDefinition().armor()
            + target.getDefinition().resistances().getOrDefault(Element.PHYSICAL, 0);
    int pierced = attacker.getStats().strength() * blow.penetration() / 100;
    int damage =
        Math.max(MINIMUM_DAMAGE, raw - Math.max(0, blocked - pierced))
            + elementalDamage(Skill.damage(blow.onHit(), 1), target);
    return Math.max(MINIMUM_DAMAGE, damage * strike.percent() / 100);
  }

  private static int elementalDamage(Map<Element, Integer> damage, Combatant target) {
    return damage.entrySet().stream()
        .mapToInt(entry -> elementalDamage(entry.getKey(), entry.getValue(), target))
        .sum();
  }

  /** A weakness adds half of the damage as it was before the resistance. */
  private static int elementalDamage(Element element, int amount, Combatant target) {
    UnitDefinition unit = target.getDefinition();
    if (target.nullifies(element) || (element == Element.LIFE && unit.is(Property.BLANK))) {
      return 0;
    }
    if (element == Element.LIFE) {
      return amount;
    }
    int passed = Math.max(0, amount - unit.resistances().getOrDefault(element, 0));
    return unit.weakTo(element) ? passed + amount * WEAKNESS_PERCENT / 100 : passed;
  }

  private static boolean helps(ItemDefinition item, Combatant unit) {
    return (item.heal() > 0 && unit.getHealth() < unit.getMaxHealth())
        || (item.restore() > 0 && unit.getResource() < unit.getMaxResource())
        || unit.statuses().keySet().stream()
            .anyMatch(
                status ->
                    item.cures().contains(status.id()) || (item.cleanses() && !status.buff()))
        || !unit.statuses().keySet().stream()
            .map(StatusDefinition::id)
            .toList()
            .containsAll(item.effects());
  }

  private void regenerate(Combatant unit, List<BattleEvent> events) {
    Stats stats = unit.getStats();
    int regen = dice.between(stats.regen(), stats.regen() + stats.regenExtra());
    int percent = unit.getDefinition().regenPercent();
    if (percent > 0) {
      regen += Math.max(1, unit.getMaxHealth() * percent / 100);
    }
    if (regen > 0 && unit.isAlive() && unit.getHealth() < unit.getMaxHealth()) {
      events.add(event(Type.HEALED, unit, unit, unit.changeHealth(regen), null));
    }
  }

  private static void drain(
      Combatant caster,
      Skill skill,
      Combatant target,
      int dealt,
      List<BattleEvent> events) {
    if (target.getDefinition().is(Property.BLANK)) {
      return;
    }
    if (skill.drainPercent() > 0) {
      int gained = caster.changeResource(dealt * skill.drainPercent() / 100);
      events.add(event(Type.DRAINED, caster, target, gained, null));
    }
    if (skill.leechPercent() > 0) {
      int healed = caster.changeHealth(dealt * skill.leechPercent() / 100);
      events.add(event(Type.HEALED, caster, caster, healed, null));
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
