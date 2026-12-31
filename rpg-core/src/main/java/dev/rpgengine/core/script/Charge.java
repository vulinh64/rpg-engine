package dev.rpgengine.core.script;

import lombok.Builder;

/**
 * One line of an inn's bill.
 *
 * @param count how much of it there is to pay for
 * @param each what one of it costs
 */
@Builder
public record Charge(Kind kind, int count, int each) {

  /** What there is to pay for. */
  public enum Kind {
    NIGHT,
    LEVEL,
    HEALTH,
    RESOURCE,
    AILMENT
  }

  public int amount() {
    return count * each;
  }
}
