package dev.rpgengine.core.battle;

import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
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
  private final UnitDefinition definition;
  private final Team team;
  private final Stats stats;
  private final int maxHealth;
  private final int maxResource;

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

  /** Null health or resource means full. */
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
      boolean robbed) {
    this.id = id;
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

  int accuracy() {
    return definition.accuracy()
        + statuses.keySet().stream().mapToInt(StatusDefinition::accuracyModifier).sum();
  }

  /** A unit that can't act can't dodge either. */
  int evasion() {
    return has(StatusDefinition::preventsAction) ? 0 : definition.evasion();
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

  void putStatus(StatusDefinition status, int turns) {
    statuses.put(status, turns);
  }

  void removeStatus(StatusDefinition status) {
    statuses.remove(status);
  }

  void clearStatuses() {
    statuses.clear();
  }

  private boolean has(Predicate<StatusDefinition> property) {
    return statuses.keySet().stream().anyMatch(property);
  }
}
