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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

  /** 30, 10 for each level, and from level 5 on 64 for missing health and 60 for resource. */
  @ParameterizedTest
  @CsvSource({"4,70", "5,204"})
  void anInnTakesCareOfBeginnersForFree(int level, int price) {
    PartyMember hero = member("hero", level);
    PartyMember other = member("other");
    hero.recover(hero.stats().maxHealth(), hero.stats().maxResource());
    other.recover(1, other.stats().maxResource() - 20);
    GameState guests = new GameState(List.of(hero, other), "m", GridPos.of(0, 0));
    Command inn =
        Command.Inn.builder()
            .text("{price}")
            .stay("Stay")
            .leave("Leave")
            .base(30)
            .perLevel(10)
            .perHealth(1)
            .perResource(3)
            .freeUntil(5)
            .build();

    Command.Choice offer =
        (Command.Choice) new ScriptRunner(List.of(inn), guests).next().orElseThrow();

    assertEquals(String.valueOf(price), offer.text());
    assertEquals(
        level < 5 ? List.of(0, 0, 5, 5) : List.of(0, 0, 0, 0),
        offer.bill().stream().map(Charge::freeUntil).toList());
  }

  /** 1000, 30 for each of the 2 levels, 1 for each of 65 health and 2 for each of 5 resource. */
  @Test
  void anInnAsksMoreOfAWornOutParty() {
    PartyMember hero = member("hero", 2);
    PartyMember other = member("other");
    hero.recover(hero.stats().maxHealth() - 1, hero.stats().maxResource() - 5);
    other.recover(0, other.stats().maxResource());
    GameState guests = new GameState(List.of(hero, other), "m", GridPos.of(0, 0));
    guests.addMoney(1134);
    List<Command> inn =
        List.of(
            Command.Inn.builder()
                .text("{price} a night")
                .stay("Stay")
                .leave("Leave")
                .base(1000)
                .perLevel(30)
                .perHealth(1)
                .perResource(2)
                .ailment(500)
                .then(List.of(say("Good morning")))
                .otherwise(List.of(say("Too expensive")))
                .build());

    ScriptRunner poor = new ScriptRunner(inn, guests);
    Command.Choice offer = (Command.Choice) poor.next().orElseThrow();
    assertEquals("1,135 a night", offer.text());
    assertEquals(
        List.of(
            "NIGHT 1 x 1000 = 1000",
            "LEVEL 2 x 30 = 60",
            "HEALTH 65 x 1 = 65",
            "RESOURCE 5 x 2 = 10",
            "AILMENT 0 x 500 = 0"),
        offer.bill().stream()
            .map(
                charge ->
                    "%s %d x %d = %d"
                        .formatted(charge.kind(), charge.count(), charge.each(), charge.amount()))
            .toList());
    poor.choose(0);
    assertEquals(Optional.of(say("Too expensive")), poor.next());
    assertEquals(1, other.getHealth());

    guests.addMoney(1);
    ScriptRunner undecided = new ScriptRunner(inn, guests);
    offer(undecided);
    undecided.choose(1);
    assertTrue(undecided.next().isEmpty());
    assertEquals(1135, guests.getMoney());

    ScriptRunner guest = new ScriptRunner(inn, guests);
    offer(guest);
    guest.choose(0);
    assertEquals(Optional.of(say("Good morning")), guest.next());
    assertEquals(0, guests.getMoney());
    assertEquals(other.stats().maxHealth(), other.getHealth());
    assertEquals("1,060 a night", offer(new ScriptRunner(inn, guests)));
  }

  private static Command.Option option(String text, int amount) {
    return Command.Option.builder()
        .text(text)
        .then(List.of(Command.AddVariable.builder().name("v").amount(amount).build()))
        .build();
  }

  private static PartyMember member(String id) {
    return member(id, 1);
  }

  private static PartyMember member(String id, int level) {
    return new PartyMember(Fixtures.unit(id).build(), level, Map.of(), 10, SkillPoints.DEFAULT);
  }

  private static Command.Say say(String text) {
    return Command.Say.builder().text(text).build();
  }

  private static String offer(ScriptRunner runner) {
    return ((Command.Choice) runner.next().orElseThrow()).text();
  }
}
