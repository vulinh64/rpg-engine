package dev.rpgengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class LevelValuesTest {

  @Test
  void aSingleValueSpreadsOutWhenOneLevelDiffers() {
    assertEquals(List.of(5, 5, 9, 5), LevelValues.with(List.of(5), 3, 9, 4, 0));
    assertEquals(List.of(1, 2), LevelValues.with(List.of(), 2, 2, 2, 1));
  }

  @Test
  void equalValuesBecomeOne() {
    assertEquals(List.of(5), LevelValues.with(List.of(5, 9), 2, 5, 2, 0));
    assertEquals(List.of(4), LevelValues.resized(List.of(4, 6), 1));
  }

  @Test
  void newLevelsStartLikeTheLastOne() {
    assertEquals(List.of(4, 6, 6), LevelValues.resized(List.of(4, 6), 3));
    assertEquals(List.of(), LevelValues.resized(List.of(), 3));
  }
}
