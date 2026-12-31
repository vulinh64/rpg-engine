package dev.rpgengine.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AilingGuestTest {

  /** The inn charges for an ailment and ends it, and leaves buffs alone. */
  @ParameterizedTest
  @CsvSource({"false,520", "true,20"})
  void anInnChargesForAilmentsOnly(boolean buff, String price) {
    PartyMember hero =
        new PartyMember(Fixtures.unit("hero").build(), 1, Map.of(), 10, SkillPoints.DEFAULT);
    hero.take(
        StatusDefinition.builder().id("s").name("S").turns(2).buff(buff).outlastsBattle(true).build());
    GameState guests = new GameState(List.of(hero), "m", GridPos.of(0, 0));
    guests.addMoney(1000);
    Command inn =
        Command.Inn.builder()
            .text("{price}")
            .stay("Stay")
            .leave("Leave")
            .base(20)
            .ailment(500)
            .build();

    ScriptRunner runner = new ScriptRunner(List.of(inn), guests);
    assertEquals(price, ((Command.Choice) runner.next().orElseThrow()).text());
    runner.choose(0);
    runner.next();

    if (buff) {
      assertNotNull(hero.getEffect());
    } else {
      assertNull(hero.getEffect());
    }
  }
}
