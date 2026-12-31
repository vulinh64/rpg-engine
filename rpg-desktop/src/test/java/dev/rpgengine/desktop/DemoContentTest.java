package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleAi;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Loads the shipped demo and lets the computer play both sides of its battles. */
class DemoContentTest {

  private static final int BATTLES = 200;
  private static final int MAX_PHASES = 400;

  @Test
  void everyBattleEndsAndTheFirstOneIsFair() throws IOException {
    GameContent content;
    try (InputStream json = getClass().getResourceAsStream("/demo/game.json")) {
      content = ContentLoader.load(json);
    }
    for (GameMap map : content.maps()) {
      int won = 0;
      for (int seed = 0; seed < BATTLES; seed++) {
        Outcome outcome = play(content, map, seed);
        assertNotEquals(Outcome.ONGOING, outcome, map.id() + " never ended, seed " + seed);
        won += outcome == Outcome.WON ? 1 : 0;
      }
      System.out.printf("%s: %d of %d battles won%n", map.id(), won, BATTLES);
      if (map.id().equals(content.start().map())) {
        assertTrue(won > BATTLES / 2, "only " + won + " won");
      }
    }
  }

  private static Outcome play(GameContent content, GameMap map, int seed) {
    Dice dice = Dice.from(new Random(seed));
    World world = World.newGame(content, dice);
    EnemyGroup first = map.enemies().getFirst();
    world.warp(map.id(), first.pos().step(Direction.LEFT));
    List<EnemyGroup> attackers = world.attackers();
    Battle battle = world.startBattle(attackers);
    BattleAi ai = new BattleAi(content.skillsById(), map, dice);
    for (int phase = 0; phase < MAX_PHASES && battle.outcome() == Outcome.ONGOING; phase++) {
      Optional<Combatant> next = nextUnit(battle);
      while (next.isPresent()) {
        ai.takeTurn(battle, next.get());
        next = nextUnit(battle);
      }
      if (battle.outcome() == Outcome.ONGOING) {
        battle.endPhase();
      }
    }
    return battle.outcome();
  }

  private static Optional<Combatant> nextUnit(Battle battle) {
    if (battle.outcome() != Outcome.ONGOING) {
      return Optional.empty();
    }
    return battle.living(battle.getActiveTeam()).stream().filter(Combatant::canAct).findFirst();
  }
}
