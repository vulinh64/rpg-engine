package dev.rpgengine.core.save;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.content;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.Place;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class SaveTest {

  private static final GameContent CONTENT =
      content(List.of("...#", "...."), List.of(), List.of());

  @TempDir private Path folder;

  @Test
  void remembersTheModsAndReadsSavesFromBeforeThem() throws IOException {
    SaveGame save = World.newGame(CONTENT, UNLUCKY).save();
    Path path = folder.resolve("save.json");
    SaveFile file = new SaveFile(path);

    file.write(save.toBuilder().mods(List.of("b", "a")).build());
    assertEquals(List.of("b", "a"), file.read().mods());

    Files.writeString(
        path, Files.readString(path).replaceAll(",\\s*\"mods\" : \\[[^]]*]", ""));
    assertFalse(Files.readString(path).contains("mods"));
    assertEquals(save, file.read());
  }

  @Test
  void aGameContinuesWhereItWasSaved() throws IOException {
    World world = World.newGame(CONTENT, UNLUCKY);
    world.step(Direction.DOWN);
    world.step(Direction.RIGHT);
    world.getState().setSwitch("met", true);
    world.getState().addVariable("coins", 7);
    PartyMember hero = world.getState().getParty().getFirst();
    hero.gainExperience(25, CONTENT.experience());
    hero.recover(30, 12);
    SaveFile file = new SaveFile(folder.resolve("new/folder/save.json"));
    assertFalse(file.exists());

    file.write(world.save());
    World loaded = World.restore(CONTENT, file.read(), UNLUCKY);

    assertEquals(world.save(), loaded.save());
    assertEquals(GridPos.of(1, 1), loaded.getState().getPosition());
    assertEquals(Direction.RIGHT, loaded.getState().getFacing());
    assertTrue(loaded.getState().isOn("met"));
    assertEquals(7, loaded.getState().variable("coins"));
    PartyMember same = loaded.getState().getParty().getFirst();
    assertEquals(2, same.getLevel());
    assertEquals(5, same.getExperience());
    assertEquals(30, same.getHealth());
    assertEquals(12, same.getResource());
  }

  @Test
  void savingAgainReplacesTheSaveAndLeavesNothingBehind() throws IOException {
    World world = World.newGame(CONTENT, UNLUCKY);
    SaveFile file = new SaveFile(folder.resolve("save.json"));
    file.write(world.save());
    world.step(Direction.DOWN);
    file.write(world.save());

    assertEquals(GridPos.of(0, 1), file.read().pos());
    try (Stream<Path> files = Files.list(folder)) {
      assertEquals(1, files.count());
    }
  }

  @Test
  void savesFromBeforeItemsAndMoneyStillLoad() throws IOException {
    Path path =
        Files.writeString(
            folder.resolve("save.json"),
            """
            {"version": 1, "map": "m", "pos": {"x": 1, "y": 0}, "facing": "LEFT",
             "party": [{"unit": "drainer", "level": 2, "experience": 3, "health": 9, "resource": 8}],
             "switches": ["met"], "variables": {}}
            """);

    World world = World.restore(CONTENT, new SaveFile(path).read(), UNLUCKY);

    assertEquals(9, world.getState().getParty().getFirst().getHealth());
    assertEquals(1, world.getState().getParty().getFirst().getSkillPoints());
    assertTrue(world.bag().items().isEmpty());
    assertEquals(0, world.getState().getMoney());
  }

  @Test
  void healthIsLimitedToWhatTheHeroCanHaveNow() throws IOException {
    SaveGame.Member strong = member().health(9999).resource(9999).build();

    World world = World.restore(CONTENT, save().party(List.of(strong)).build(), UNLUCKY);

    PartyMember hero = world.getState().getParty().getFirst();
    assertEquals(65, hero.getHealth());
    assertEquals(55, hero.getResource());
  }

  @Test
  void aSaveFromAMapThatMovedContinuesAtItsNewPlace() throws IOException {
    Place gate = Place.builder().map("m").pos(GridPos.of(2, 1)).build();
    GameContent changed = CONTENT.toBuilder().movedMaps(Map.of("old", gate)).build();
    SaveGame old = save().map("old").pos(GridPos.of(90, 90)).build();

    World world = World.restore(changed, old, UNLUCKY);

    assertEquals("m", world.map().id());
    assertEquals(GridPos.of(2, 1), world.getState().getPosition());
  }

  @ParameterizedTest
  @MethodSource
  void refusesASaveThatDoesNotFit(
      String problem, UnaryOperator<SaveGame.SaveGameBuilder> mistake) {
    SaveGame broken = mistake.apply(save()).build();

    String message =
        assertThrows(SaveException.class, () -> World.restore(CONTENT, broken, UNLUCKY))
            .getMessage();

    assertTrue(message.contains(problem), message);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "null", "{\"version\": 1, \"par", "{\"party\": [null]}"})
  void damagedFilesAreReportedAsReadErrors(String json) throws IOException {
    Path path = Files.writeString(folder.resolve("save.json"), json);
    SaveFile file = new SaveFile(path);

    assertThrows(IOException.class, file::read);
  }

  private static Stream<Arguments> refusesASaveThatDoesNotFit() {
    return Stream.of(
        mistake("format 2", save -> save.version(2)),
        mistake("no facing", save -> save.facing(null)),
        mistake("map gone", save -> save.map("gone")),
        mistake("can't stand", save -> save.pos(GridPos.of(3, 0))),
        mistake("can't stand", save -> save.pos(null)),
        mistake("no party", save -> save.party(null)),
        mistake("negative money", save -> save.money(-1)),
        mistake("Unknown hero ghost", save -> save.party(List.of(member().unit("ghost").build()))),
        mistake("twice", save -> save.party(List.of(member().build(), member().build()))),
        mistake("impossible level 11", save -> save.party(List.of(member().level(11).build()))),
        mistake(
            "negative experience", save -> save.party(List.of(member().experience(-1).build()))));
  }

  private static Arguments mistake(
      String problem, UnaryOperator<SaveGame.SaveGameBuilder> mistake) {
    return Arguments.of(problem, mistake);
  }

  private static SaveGame.SaveGameBuilder save() {
    return SaveGame.builder()
        .version(SaveGame.FORMAT)
        .map("m")
        .pos(GridPos.of(0, 0))
        .facing(Direction.DOWN)
        .party(List.of(member().build()));
  }

  private static SaveGame.Member.MemberBuilder member() {
    return SaveGame.Member.builder().unit("drainer").level(1).health(10).resource(10);
  }
}
