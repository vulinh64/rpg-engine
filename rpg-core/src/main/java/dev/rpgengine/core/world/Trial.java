package dev.rpgengine.core.world;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleAi;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.rules.Dice;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;
import lombok.Builder;

/**
 * How a battle turns out when the computer plays both sides many times. The same data always gives
 * the same result.
 *
 * @param undecided battles that were stopped because they went on forever
 * @param rounds how many a battle takes on average
 * @param healthLeft percent of the party's health after a victory, on average
 * @param fallen heroes down after a victory, on average
 */
@Builder
public record Trial(
    int fights, int won, int undecided, double rounds, double healthLeft, double fallen) {

  /** What is worth remembering of one battle. */
  @Builder
  private record Ending(Outcome outcome, int rounds, double healthLeft, int fallen) {}

  private static final int MAX_PHASES = 400;

  public static Trial run(GameContent content, Arena.Setup setup, int fights) {
    List<Ending> endings =
        IntStream.range(0, fights)
            .parallel()
            .mapToObj(seed -> ending(play(content, setup, seed)))
            .toList();
    List<Ending> victories =
        endings.stream().filter(ending -> ending.outcome() == Outcome.WON).toList();
    return builder()
        .fights(fights)
        .won(victories.size())
        .undecided(
            (int) endings.stream().filter(end -> end.outcome() == Outcome.ONGOING).count())
        .rounds(endings.stream().mapToInt(Ending::rounds).average().orElse(0))
        .healthLeft(victories.stream().mapToDouble(Ending::healthLeft).average().orElse(0))
        .fallen(victories.stream().mapToInt(Ending::fallen).average().orElse(0))
        .build();
  }

  public int percentWon() {
    return fights == 0 ? 0 : won * 100 / fights;
  }

  private static Battle play(GameContent content, Arena.Setup setup, int seed) {
    Dice dice = Dice.from(new Random(seed));
    Arena arena = Arena.prepare(content, setup, dice);
    Battle battle = arena.startBattle();
    BattleAi ai = new BattleAi(arena.world().map(), dice);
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

  private static Ending ending(Battle battle) {
    List<Combatant> heroes =
        battle.getUnits().stream().filter(unit -> unit.getTeam() == Team.HEROES).toList();
    return Ending.builder()
        .outcome(battle.outcome())
        .rounds(battle.getRound())
        .healthLeft(
            100.0
                * heroes.stream().mapToInt(Combatant::getHealth).sum()
                / heroes.stream().mapToInt(Combatant::getMaxHealth).sum())
        .fallen((int) heroes.stream().filter(hero -> !hero.isAlive()).count())
        .build();
  }
}
