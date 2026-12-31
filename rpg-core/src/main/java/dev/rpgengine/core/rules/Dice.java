package dev.rpgengine.core.rules;

import java.util.random.RandomGenerator;

/** The only source of randomness in the rules, so tests and replays can control every roll. */
@FunctionalInterface
public interface Dice {

  static Dice random() {
    return from(RandomGenerator.getDefault());
  }

  static Dice from(RandomGenerator random) {
    return percent -> random.nextInt(100) < percent;
  }

  /** True with the given percent probability: never at 0 or below, always at 100 or above. */
  boolean chance(int percent);

  /** A number from low to high, each about equally likely. */
  default int between(int low, int high) {
    for (int number = low; number < high; number++) {
      if (chance(100 / (high - number + 1))) {
        return number;
      }
    }
    return high;
  }
}
