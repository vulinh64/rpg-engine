package dev.rpgengine.desktop;

import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.grid.GridPos;
import java.util.List;
import java.util.Set;

/** Something a hero does to a tile the player aims at. */
interface BattleAction {

  int range();

  /** The tiles the effect covers. */
  default Set<GridPos> area(GridPos aim) {
    return Set.of(aim);
  }

  /** Everyone it would affect; empty when aiming there makes no sense. */
  List<Combatant> targets(GridPos aim);

  List<BattleEvent> perform(GridPos aim);

  /** The effect on the target in a few characters. */
  String shortForecast(Combatant target);

  /** The effect on the target in one line. */
  String forecast(Combatant target);
}
