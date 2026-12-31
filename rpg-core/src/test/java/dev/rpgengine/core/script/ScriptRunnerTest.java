package dev.rpgengine.core.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.world.GameState;
import java.util.List;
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

  private static Command.Option option(String text, int amount) {
    return Command.Option.builder()
        .text(text)
        .then(List.of(Command.AddVariable.builder().name("v").amount(amount).build()))
        .build();
  }

  private static Command.Say say(String text) {
    return Command.Say.builder().text(text).build();
  }
}
