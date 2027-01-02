package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.rpgengine.core.grid.GridPos;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AimTest {

  private static final GridPos HERO = GridPos.of(0, 0);
  private static final GridPos EDGE = GridPos.of(1, 0);
  private static final GridPos MIDDLE = GridPos.of(2, 0);
  private static final GridPos BESIDE = GridPos.of(3, 0);

  @Test
  void startsWhereTheMostAreHit() {
    Map<GridPos, Integer> targets = Map.of(HERO, 0, EDGE, 1, MIDDLE, 4, BESIDE, 4);

    assertEquals(
        MIDDLE, BattleScreen.bestAim(List.of(HERO, EDGE, MIDDLE, BESIDE), targets::get, HERO));
    assertEquals(EDGE, BattleScreen.bestAim(List.of(HERO, EDGE), targets::get, HERO));
    assertEquals(HERO, BattleScreen.bestAim(List.of(HERO), targets::get, HERO));
  }
}
