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
    int least = low;
    int most = high;
    while (least < most) {
      int middle = least + (most - least) / 2;
      if (chance((middle - least + 1) * 100 / (most - least + 1))) {
        most = middle;
      } else {
        least = middle + 1;
      }
    }
    return least;
  }
}
