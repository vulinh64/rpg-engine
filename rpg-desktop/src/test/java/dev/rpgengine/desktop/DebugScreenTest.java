package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DebugScreenTest {

  @ParameterizedTest
  @CsvSource({"60,1,100", "60,-1,0", "100,1,500", "500,1,0", "0,-1,500"})
  void amountsGoStepByStepAndStartOver(int now, int direction, int expected) {
    assertEquals(expected, DebugScreen.next(List.of(0, 100, 500), now, direction));
  }
}
