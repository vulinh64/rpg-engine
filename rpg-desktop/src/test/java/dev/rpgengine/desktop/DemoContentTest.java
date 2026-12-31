package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleAi;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.world.Arena;
import dev.rpgengine.core.world.Encounter;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Lets the computer play both sides of the demo's battles, with a party of the encounter's level.
 */
class DemoContentTest {

  private static final int BATTLES = 300;
  private static final int MAX_PHASES = 400;

  private static GameContent content;

  @BeforeAll
  static void load() throws IOException {
    try (InputStream json = DemoContentTest.class.getResourceAsStream("/demo/game.json")) {
      content = ContentLoader.load(json);
    }
  }

  @Test
  void everyEncounterHasATarget() {
    assertEquals(
        List.of("beasts", "nest", "ritual", "boss"),
        Encounter.all(content).stream().map(Encounter::id).toList());
  }

  @Test
  void oneFightNeverLeadsStraightIntoTheNext() {
    for (GameMap map : content.maps()) {
      for (EnemyGroup one : map.enemies()) {
        for (EnemyGroup other : map.enemies()) {
          assertTrue(
              one.equals(other)
                  || one.pos().distanceTo(other.pos()) > one.aggroRadius() + other.aggroRadius(),
              one.id() + " is too close to " + other.id());
        }
      }
    }
  }

  @ParameterizedTest
  @CsvSource({"beasts,83,97", "nest,83,97", "ritual,83,97", "boss,50,70"})
  void encountersAreAsHardAsIntended(String id, int leastWon, int mostWon) {
    Encounter encounter =
        Encounter.all(content).stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();

    List<Battle> battles =
        IntStream.range(0, BATTLES).mapToObj(seed -> play(encounter, seed)).toList();

    battles.forEach(b -> assertNotEquals(Outcome.ONGOING, b.outcome(), id + " never ended"));
    List<Battle> won = battles.stream().filter(b -> b.outcome() == Outcome.WON).toList();
    int percent = won.size() * 100 / BATTLES;
    System.out.printf(
        "%s: %d%% won, %.1f rounds; after a victory %.0f%% health left and %.1f heroes down%n",
        id,
        percent,
        battles.stream().mapToInt(Battle::getRound).average().orElse(0),
        won.stream().mapToDouble(DemoContentTest::healthLeft).average().orElse(0),
        won.stream().mapToInt(DemoContentTest::fallenHeroes).average().orElse(0));
    assertTrue(percent >= leastWon && percent <= mostWon, id + ": " + percent + "% won");
  }

  private static Battle play(Encounter encounter, int seed) {
    Dice dice = Dice.from(new Random(seed));
    Arena arena =
        Arena.prepare(
            content,
            Arena.Setup.builder()
                .map(encounter.map())
                .partyLevel(encounter.level())
                .enemyLevel(encounter.level())
                .units(encounter.units())
                .build(),
            dice);
    Battle battle = arena.startBattle();
    BattleAi ai = new BattleAi(content.skillsById(), arena.world().map(), dice);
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
    return battle;
  }

  private static Optional<Combatant> nextUnit(Battle battle) {
    if (battle.outcome() != Outcome.ONGOING) {
      return Optional.empty();
    }
    return battle.living(battle.getActiveTeam()).stream().filter(Combatant::canAct).findFirst();
  }

  private static double healthLeft(Battle battle) {
    return 100.0
        * heroes(battle).stream().mapToInt(Combatant::getHealth).sum()
        / heroes(battle).stream().mapToInt(Combatant::getMaxHealth).sum();
  }

  private static int fallenHeroes(Battle battle) {
    return (int) heroes(battle).stream().filter(hero -> !hero.isAlive()).count();
  }

  private static List<Combatant> heroes(Battle battle) {
    return battle.getUnits().stream().filter(unit -> unit.getTeam() == Team.HEROES).toList();
  }
}
