package dev.rpgengine.core.battle;

import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.Bonus;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/** A unit taking part in a battle. Only the battle package changes its state. */
@Getter
@Setter(AccessLevel.PACKAGE)
public final class Combatant {

  private final String id;

  @Getter(AccessLevel.NONE)
  private final UnitDefinition usualDefinition;

  private final Team team;

  @Getter(AccessLevel.NONE)
  private final Stats usualStats;

  /** Stays the same for the whole battle, whatever statuses do to the stats. */
  private final int maxHealth;

  private final int maxResource;

  /** The unit with everything its statuses change right now. */
  @Setter(AccessLevel.NONE)
  private UnitDefinition definition;

  @Setter(AccessLevel.NONE)
  private Stats stats;

  @Getter(AccessLevel.NONE)
  private final Map<StatusDefinition, Integer> statuses = new LinkedHashMap<>();

  @Getter(AccessLevel.NONE)
  private final Map<String, Integer> threat = new HashMap<>();

  private GridPos position;

  /** Where the unit stood when its team's phase began; its movement area is measured from here. */
  private GridPos turnStart;

  private Direction facing;
  private int health;
  private int resource;
  private boolean done;

  /** Whether what the unit carried has been stolen. */
  private boolean robbed;

  /**
   * Null health or resource means full.
   *
   * @param statuses what the unit brings into the battle, with the turns left; can be null
   */
  @Builder
  private Combatant(
      String id,
      UnitDefinition definition,
      Team team,
      Stats stats,
      GridPos position,
      Direction facing,
      Integer health,
      Integer resource,
      boolean robbed,
      Map<StatusDefinition, Integer> statuses) {
    this.id = id;
    this.usualDefinition = definition;
    this.usualStats = stats;
    this.definition = definition;
    this.team = team;
    this.stats = stats;
    this.position = position;
    this.turnStart = position;
    this.facing = facing;
    this.robbed = robbed;
    this.maxHealth = stats.maxHealth();
    this.maxResource = stats.maxResource();
    this.health = health == null ? maxHealth : Math.clamp(health, 0, maxHealth);
    this.resource = resource == null ? maxResource : Math.clamp(resource, 0, maxResource);
    if (statuses != null) {
      statuses.forEach(this::putStatus);
    }
  }

  public String name() {
    return definition.name();
  }

  public boolean isAlive() {
    return health > 0;
  }

  /** Active effects with the turns they have left. */
  public Map<StatusDefinition, Integer> statuses() {
    return Collections.unmodifiableMap(statuses);
  }

  public boolean canAct() {
    return isAlive() && !done && !has(StatusDefinition::preventsAction);
  }

  public boolean canMove() {
    return canAct() && !has(StatusDefinition::preventsMove);
  }

  public boolean canCast() {
    return canAct() && !has(StatusDefinition::preventsCasting);
  }

  public int threatFrom(String unitId) {
    return threat.getOrDefault(unitId, 0);
  }

  /** Whether damage of the element does nothing to the unit at the moment. */
  public boolean nullifies(Element element) {
    return has(status -> status.nullifies() == element);
  }

  /** Whether an active status keeps this one away. */
  public boolean isProtectedFrom(String statusId) {
    return has(status -> status.prevents().contains(statusId));
  }

  /** A blind unit only hits from behind, however steady its aim. */
  int accuracy(UnitDefinition blow) {
    if (has(StatusDefinition::missesUnlessBehind)) {
      return 0;
    }
    int misses = Math.clamp(100L - blow.accuracy(), 0, 100);
    return blow.accuracy() + misses * Math.clamp(blow.steadyAim(), 0, 100) / 100;
  }

  /** A unit that can't act can't dodge either. */
  int evasion() {
    return has(StatusDefinition::preventsAction) ? 0 : definition.evasion();
  }

  /** Nor can it raise its shield. */
  int block() {
    return has(StatusDefinition::preventsAction) ? 0 : Math.clamp(definition.block(), 0, 100);
  }

  /** Changes health within its limits and returns the amount that really changed. */
  int changeHealth(int amount) {
    int before = health;
    health = Math.clamp((long) health + amount, 0, maxHealth);
    return health - before;
  }

  /** Changes the resource within its limits and returns the amount that really changed. */
  int changeResource(int amount) {
    int before = resource;
    resource = Math.clamp((long) resource + amount, 0, maxResource);
    return resource - before;
  }

  void addThreat(String unitId, int amount) {
    threat.merge(unitId, amount, Integer::sum);
  }

  /** Takes the place of the same status at another level. */
  void putStatus(StatusDefinition status, int turns) {
    statuses.keySet().removeIf(old -> old.id().equals(status.id()) && !old.equals(status));
    statuses.put(status, turns);
    applyStatuses();
  }

  void removeStatus(StatusDefinition status) {
    statuses.remove(status);
    applyStatuses();
  }

  void clearStatuses() {
    statuses.clear();
    applyStatuses();
  }

  private void applyStatuses() {
    Bonus bonus =
        statuses.keySet().stream().map(StatusDefinition::bonus).reduce(Bonus.NONE, Bonus::plus);
    definition = usualDefinition.with(bonus);
    stats = usualStats.with(bonus);
  }

  private boolean has(Predicate<StatusDefinition> property) {
    return statuses.keySet().stream().anyMatch(property);
  }
}
