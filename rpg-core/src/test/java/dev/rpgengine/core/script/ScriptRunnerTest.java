package dev.rpgengine.core.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.PartyMember;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScriptRunnerTest {

  private final GameState state = new GameState(List.of(), "m", GridPos.of(0, 0));

  @Test
  void runsTheChosenOptionAndThenTheRest() {
    ScriptRunner runner =
        new ScriptRunner(
            List.of(
                Command.Choice.builder()
                    .text("?")
                    .options(List.of(option("a", 1), option("b", 5)))
                    .build(),
                Command.Branch.builder()
                    .when(Condition.builder().variable("v").atLeast(5).build())
                    .then(List.of(say("many")))
                    .otherwise(List.of(say("few")))
                    .build(),
                say("end")),
            state);

    runner.next();
    assertThrows(IllegalStateException.class, runner::next);
    runner.choose(1);

    assertEquals(Optional.of(say("many")), runner.next());
    assertEquals(Optional.of(say("end")), runner.next());
    assertTrue(runner.next().isEmpty());
  }

  @Test
  void aNightAtTheInnCostsMoneyAndHealsEveryone() {
    PartyMember hero = member("hero");
    PartyMember fallen = member("fallen");
    hero.recover(20, 3);
    fallen.recover(0, 0);
    GameState guests = new GameState(List.of(hero, fallen), "m", GridPos.of(0, 0));
    guests.addMoney(30);
    List<Command> night =
        List.of(
            Command.Branch.builder()
                .when(Condition.builder().moneyAtLeast(20).build())
                .then(List.of(new Command.Pay(20), new Command.Heal(), say("Good morning")))
                .otherwise(List.of(say("Too expensive")))
                .build());

    assertEquals(Optional.of(say("Good morning")), new ScriptRunner(night, guests).next());
    assertEquals(10, guests.getMoney());
    for (PartyMember guest : guests.getParty()) {
      assertEquals(65, guest.getHealth());
      assertEquals(55, guest.getResource());
    }

    assertEquals(Optional.of(say("Too expensive")), new ScriptRunner(night, guests).next());
    assertEquals(10, guests.getMoney());
  }

  private static Command.Option option(String text, int amount) {
    return Command.Option.builder()
        .text(text)
        .then(List.of(Command.AddVariable.builder().name("v").amount(amount).build()))
        .build();
  }

  private static PartyMember member(String id) {
    return new PartyMember(Fixtures.unit(id).build(), 1, Map.of(), 10, SkillPoints.DEFAULT);
  }

  private static Command.Say say(String text) {
    return Command.Say.builder().text(text).build();
  }
}
