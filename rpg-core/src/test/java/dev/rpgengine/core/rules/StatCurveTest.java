package dev.rpgengine.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StatCurveTest {

  @ParameterizedTest
  @ValueSource(ints = {0, 50, 100, 150, 200})
  void startsAtStartAndEndsAtTarget(int curve) {
    StatCurve stat = StatCurve.builder().start(3).target(40).curve(curve).build();

    assertEquals(3, stat.valueAt(1, 30));
    assertEquals(40, stat.valueAt(30, 30));
    for (int level = 2; level <= 30; level++) {
      assertTrue(stat.valueAt(level, 30) >= stat.valueAt(level - 1, 30), "level " + level);
    }
  }

  @Test
  void higherCurveGrowsEarlier() {
    StatCurve late = StatCurve.builder().start(0).target(100).curve(20).build();
    StatCurve early = StatCurve.builder().start(0).target(100).curve(180).build();

    assertTrue(late.valueAt(10, 30) < early.valueAt(10, 30));
  }
}
