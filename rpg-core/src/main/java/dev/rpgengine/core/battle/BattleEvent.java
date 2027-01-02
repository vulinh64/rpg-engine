package dev.rpgengine.core.battle;

import dev.rpgengine.core.grid.GridPos;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * Something that happened in a battle, for the client to animate or log. Fields that don't apply to
 * a type are null, zero or empty.
 *
 * @param actor id of the unit that acts, or that the event is about
 * @param target id of the unit acted upon
 * @param team whose turn it is when a phase starts
 * @param detail name of the skill, status or item involved
 */
@Builder
public record BattleEvent(
    Type type,
    Team team,
    String actor,
    String target,
    int amount,
    String detail,
    List<GridPos> path) {

  public enum Type {
    PHASE_STARTED,
    MOVED,
    SKILL_USED,
    MISSED,
    EVADED,
    BLOCKED,
    HIT,
    CRITICAL_HIT,
    /** The attack goes on to those around its target. */
    TRAMPLED,
    DAMAGED,
    HEALED,
    RESTORED,
    DRAINED,
    ITEM_USED,
    STOLEN,
    STEAL_FAILED,
    STATUS_APPLIED,
    STATUS_RESISTED,
    STATUS_ENDED,
    DEFEATED
  }

  public BattleEvent {
    path = path == null ? Collections.emptyList() : List.copyOf(path);
  }
}
