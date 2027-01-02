package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.quest.QuestReward;
import dev.rpgengine.core.quest.QuestStatus;
import dev.rpgengine.core.quest.QuestStep;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.Condition;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuestLogTest {

  private static final QuestDefinition HUNT =
      QuestDefinition.builder()
          .id("hunt")
          .title("Hunt")
          .main(true)
          .level(1)
          .giver("elder")
          .steps(
              List.of(
                  QuestStep.builder().text("Beat them").defeat("pack").build(),
                  QuestStep.builder().text("Look around").switchOn("looked").build(),
                  QuestStep.builder().text("Report back").build()))
          .reward(QuestReward.builder().money(50).experience(20).items(Map.of("herb", 2)).build())
          .build();
  private static final QuestDefinition HERBS =
      QuestDefinition.builder()
          .id("herbs")
          .title("Herbs")
          .giver("elder")
          .steps(List.of(QuestStep.builder().text("Bring herbs").item("herb").count(3).build()))
          .build();
  private static final Npc ELDER =
      Npc.builder().id("elder").name("Elder").pos(GridPos.of(7, 0)).build();

  private final World world = World.newGame(content(List.of(HERBS, HUNT)), LUCKY);
  private final GameState state = world.getState();
  private final QuestLog log = state.getQuests();

  @Test
  void goesFromStepToStepAndIsHandedInOnce() {
    assertEquals(QuestStatus.NEW, log.status("hunt"));
    assertTrue(log.concerns(ELDER));
    log.start("hunt");
    log.start("herbs");
    assertFalse(log.concerns(ELDER));
    assertEquals(List.of("hunt 0 ACTIVE", "herbs 0 ACTIVE"), describe(log.open()));

    World.remove(world.enemies().getFirst(), state);
    assertEquals("hunt 1 ACTIVE", describe(log.open()).getFirst());
    assertThrows(IllegalStateException.class, () -> log.finish("hunt"));
    state.setSwitch("looked", true);
    assertEquals("hunt 2 READY", describe(log.open()).getFirst());
    assertTrue(log.concerns(ELDER));

    assertEquals(List.of("hero"), log.finish("hunt"));
    assertEquals(50, state.getMoney());
    assertEquals(2, state.getInventory().count("herb"));
    assertEquals(2, state.getParty().getFirst().getLevel());
    assertEquals(List.of("hunt 2 DONE"), describe(log.finished()));
    assertThrows(IllegalStateException.class, () -> log.finish("hunt"));
  }

  @Test
  void countsWhatWasDoneBeforeAccepting() {
    World.remove(world.enemies().getFirst(), state);
    log.start("hunt");

    assertEquals(List.of("hunt 1 ACTIVE"), describe(log.open()));
  }

  @Test
  void knowsWhereAQuestGoesOn() {
    QuestStep dig = QuestStep.builder().text("Dig").switchOn("dug").map("m").build();
    QuestDefinition treasure =
        HERBS.toBuilder()
            .id("treasure")
            .steps(List.of(dig, QuestStep.builder().text("Report back").build()))
            .build();
    World dug = World.newGame(content(List.of(HERBS, HUNT, treasure)), LUCKY);
    QuestLog quests = dug.getState().getQuests();
    quests.start("hunt");
    quests.start("herbs");
    quests.start("treasure");

    // The enemies, the map the step names, and nothing for herbs that can be anywhere.
    assertEquals(List.of("hunt m", "herbs -", "treasure m"), places(quests));
    dug.getState().getInventory().add("herb", 3);
    World.remove(dug.enemies().getFirst(), dug.getState());
    // A switch without a map says nothing, and the elder wants the herbs.
    assertEquals(List.of("hunt -", "herbs m", "treasure m"), places(quests));
  }

  @Test
  void itemsCountWhileThePartyHasThemAndAreHandedOver() {
    log.start("herbs");
    state.getInventory().add("herb", 4);
    assertEquals(QuestStatus.READY, log.status("herbs"));
    assertEquals(3, log.collected(HERBS.steps().getFirst()));
    state.getInventory().removeOne("herb");
    state.getInventory().removeOne("herb");
    assertEquals(QuestStatus.ACTIVE, log.status("herbs"));
    state.getInventory().add("herb", 2);

    log.finish("herbs");

    assertEquals(1, state.getInventory().count("herb"));
  }

  @Test
  void savesKeepQuests() throws SaveException {
    log.start("hunt");
    World.remove(world.enemies().getFirst(), state);

    World loaded = World.restore(world.getContent(), world.save(), LUCKY);

    assertEquals(log.open(), loaded.getState().getQuests().open());
  }

  @Test
  void scriptsOfferAndFinishQuests() {
    List<Command> talk =
        List.of(
            Command.QuestFinish.builder().quest("herbs").build(),
            Command.QuestOffer.builder()
                .quest("herbs")
                .text("Herbs?")
                .accept("Yes")
                .decline("No")
                .build());
    ScriptRunner first = new ScriptRunner(talk, state);
    assertEquals(HERBS, ((Command.Choice) first.next().orElseThrow()).quest());
    first.choose(1);
    assertTrue(first.next().isEmpty());
    assertEquals(QuestStatus.NEW, log.status("herbs"));

    ScriptRunner second = new ScriptRunner(talk, state);
    second.next();
    second.choose(0);
    assertTrue(second.next().isEmpty());
    assertEquals(QuestStatus.ACTIVE, log.status("herbs"));

    state.getInventory().add("herb", 3);
    Command.QuestDone done =
        (Command.QuestDone) new ScriptRunner(talk, state).next().orElseThrow();
    assertEquals(HERBS, done.quest());
    assertEquals(QuestStatus.DONE, log.status("herbs"));
  }

  @Test
  void answersCanDependOnAQuest() {
    Command.Choice choice =
        Command.Choice.builder()
            .text("?")
            .options(
                List.of(
                    Command.Option.builder()
                        .text("Herbs?")
                        .when(
                            Condition.builder().quest("herbs").questIs(QuestStatus.ACTIVE).build())
                        .build(),
                    Command.Option.builder().text("Bye").build()))
            .build();

    assertEquals(List.of("Bye"), answers(choice));
    log.start("herbs");
    assertEquals(List.of("Herbs?", "Bye"), answers(choice));
  }

  @Test
  void findsQuestsNobodyCouldFinish() {
    QuestDefinition broken =
        QuestDefinition.builder()
            .id("broken")
            .title("Broken")
            .giver("nobody")
            .steps(
                List.of(
                    QuestStep.builder().text("a").build(),
                    QuestStep.builder().text("b").item("herb").count(1).build(),
                    QuestStep.builder().text("c").defeat("ghosts").switchOn("s").map("moon").build()))
            .reward(QuestReward.builder().items(Map.of("gold", 1)).build())
            .build();

    List<String> problems =
        ContentLoader.problems(content(List.of(broken))).stream()
            .filter(problem -> problem.startsWith("quest"))
            .toList();

    assertEquals(
        List.of(
            "quest broken: unknown giver nobody",
            "quest broken step 1: only the last step can be without a goal",
            "quest broken step 2: only the last step can ask for items",
            "quest broken step 3: has several goals",
            "quest broken step 3: unknown enemy group ghosts",
            "quest broken step 3: unknown map moon",
            "quest broken: unknown item gold"),
        problems);
  }

  private List<String> answers(Command.Choice choice) {
    return ((Command.Choice) new ScriptRunner(List.of(choice), state).next().orElseThrow())
        .options().stream().map(Command.Option::text).toList();
  }

  private static List<String> describe(List<QuestLog.Stage> stages) {
    return stages.stream()
        .map(stage -> stage.quest().id() + " " + stage.step() + " " + stage.status())
        .toList();
  }

  private static List<String> places(QuestLog log) {
    return log.open().stream()
        .map(
            stage -> stage.quest().id() + " " + log.place(stage).map(GameMap::id).orElse("-"))
        .toList();
  }

  private static GameContent content(List<QuestDefinition> quests) {
    EnemyGroup pack =
        EnemyGroup.builder()
            .id("pack")
            .pos(GridPos.of(5, 0))
            .level(1)
            .units(List.of("foe"))
            .build();
    return Fixtures.content(List.of("........"), List.of(ELDER), List.of(pack)).toBuilder()
        .heroes(List.of(unit("hero").build()))
        .monsters(List.of(unit("foe").build()))
        .items(
            List.of(
                ItemDefinition.builder()
                    .id("herb")
                    .name("Herb")
                    .kind(ItemKind.CONSUMABLE)
                    .build()))
        .quests(quests)
        .start(
            GameContent.Start.builder()
                .map("m")
                .pos(GridPos.of(0, 0))
                .level(1)
                .party(List.of("hero"))
                .build())
        .build();
  }
}
