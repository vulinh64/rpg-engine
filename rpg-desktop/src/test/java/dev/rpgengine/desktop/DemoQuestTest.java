package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.quest.QuestStatus;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Plays the main quest of the demo through its characters. */
class DemoQuestTest {

  private static final String QUEST = "road-south";

  private World world;
  private GameState state;

  @BeforeEach
  void start() throws IOException {
    world = World.newGame(DemoContent.load(), Dice.random());
    state = world.getState();
  }

  @Test
  void theRoadSouthCanBeFinished() {
    talkTo("guard");
    assertStep(0);
    state.setSwitch("defeated:beasts", true);
    assertStep(1);
    talkTo("ferryman");
    assertStep(2);
    state.setSwitch("defeated:ritual", true);
    assertStep(3);
    state.setSwitch("defeated:boss", true);
    assertEquals(QuestStatus.READY, state.getQuests().status(QUEST));

    int money = state.getMoney();
    assertTrue(talkTo("guard").stream().anyMatch(Command.QuestDone.class::isInstance));

    assertEquals(money + 400, state.getMoney());
    assertEquals(QuestStatus.DONE, state.getQuests().status(QUEST));
    assertTrue(talkTo("guard").stream().noneMatch(Command.QuestDone.class::isInstance));
  }

  private void assertStep(int step) {
    assertEquals(step, state.getQuests().step(state.getQuests().definition(QUEST)));
    assertEquals(QuestStatus.ACTIVE, state.getQuests().status(QUEST));
  }

  /** Talks until there is nothing more to say, and always gives the first answer. */
  private List<Command.Prompt> talkTo(String id) {
    Npc npc =
        world.getContent().maps().stream()
            .flatMap(map -> map.npcs().stream())
            .filter(character -> character.id().equals(id))
            .findFirst()
            .orElseThrow();
    ScriptRunner script = world.talkTo(npc).orElseThrow();
    List<Command.Prompt> prompts = new ArrayList<>();
    for (var prompt = script.next(); prompt.isPresent(); prompt = script.next()) {
      prompts.add(prompt.get());
      if (prompt.get() instanceof Command.Choice) {
        script.choose(0);
      }
    }
    return prompts;
  }
}
