package dev.rpgengine.core.script;

import lombok.Builder;

/**
 * One line of an inn's bill.
 *
 * @param count how much of it there is to pay for
 * @param each what one of it costs
 * @param freeUntil the level from which on it has to be paid for, or 0 if it has to be now
 */
@Builder(toBuilder = true)
public record Charge(Kind kind, int count, int each, int freeUntil) {

  /** What there is to pay for. */
  public enum Kind {
    NIGHT,
    LEVEL,
    HEALTH,
    RESOURCE,
    AILMENT
  }

  public boolean isFree() {
    return freeUntil > 0;
  }

  public int amount() {
    return isFree() ? 0 : count * each;
  }
}
