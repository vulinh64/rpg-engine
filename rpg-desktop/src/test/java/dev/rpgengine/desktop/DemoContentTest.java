package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Pathfinder;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.world.Arena;
import dev.rpgengine.core.world.Encounter;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.Place;
import dev.rpgengine.core.world.Training;
import dev.rpgengine.core.world.Trial;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Lets the computer play both sides of the demo's battles, with a party of the encounter's level.
 */
class DemoContentTest {

  private static final int BATTLES = 300;

  private static GameContent content;

  @BeforeAll
  static void load() throws IOException {
    content = DemoContent.load();
  }

  @Test
  void everyEncounterHasATarget() {
    assertEquals(
        List.of(
            "beasts", "nest", "ritual", "boss", "swarm", "den", "circle", "pack", "cabal", "brood",
            "coven", "horde", "warden"),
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

  @Test
  void everythingOnAMapCanBeReachedFromWhereThePartyArrives() {
    for (Place arrival : arrivals()) {
      GameMap map = content.map(arrival.map());
      Set<GridPos> reached =
          Pathfinder.reachable(
                  arrival.pos(),
                  map.width() * map.height(),
                  pos ->
                      map.walkable(pos)
                          && map.npcs().stream().noneMatch(npc -> npc.pos().equals(pos)))
              .keySet();

      map.exits().forEach(exit -> assertTrue(reached.contains(exit.pos()), "exit " + exit));
      map.enemies()
          .forEach(group -> assertTrue(reached.contains(group.pos()), "enemies " + group.id()));
      map.npcs().forEach(npc -> assertTrue(canTalkTo(npc, map, reached), "npc " + npc.id()));
    }
  }

  /** Groups come back, so one may be waiting at every arrival. Bosses are beaten by then. */
  @Test
  void nobodyAttacksWhereThePartyArrives() {
    World world = World.newGame(content, _ -> false);
    for (Place arrival : arrivals()) {
      world.warp(arrival.map(), arrival.pos());
      assertTrue(world.attacker().filter(group -> !group.once()).isEmpty(), "at " + arrival);
    }
  }

  @ParameterizedTest
  @CsvSource({
    "beasts,BEGINNER,83,97",
    "nest,BEGINNER,83,97",
    "ritual,BEGINNER,83,97",
    "boss,BEGINNER,50,70",
    "swarm,POINTS_SPENT,83,97",
    "den,POINTS_SPENT,83,97",
    "circle,POINTS_SPENT,83,97",
    "pack,POINTS_SPENT,83,97",
    "cabal,POINTS_SPENT,83,97",
    "brood,POINTS_SPENT,83,97",
    "coven,POINTS_SPENT,83,97",
    "horde,POINTS_SPENT,83,97",
    "warden,POINTS_SPENT,50,70"
  })
  void encountersAreAsHardAsIntended(String id, Training training, int leastWon, int mostWon) {
    Encounter encounter =
        Encounter.all(content).stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();

    Trial trial =
        Trial.run(
            content,
            Arena.Setup.builder()
                .map(encounter.map())
                .partyLevel(encounter.level())
                .enemyLevel(encounter.level())
                .units(encounter.units())
                .training(training)
                .build(),
            BATTLES);

    assertEquals(0, trial.undecided(), id + " never ended");
    int percent = trial.percentWon();
    System.out.printf(
        "%s: %d%% won, %.1f rounds; after a victory %.0f%% health left and %.1f heroes down%n",
        id,
        percent, trial.rounds(), trial.healthLeft(), trial.fallen());
    assertTrue(percent >= leastWon && percent <= mostWon, id + ": " + percent + "% won");
  }

  /** Everywhere the start, an exit or a character's script can put the party. */
  private static List<Place> arrivals() {
    Stream<Place> exits =
        content.maps().stream()
            .flatMap(map -> map.exits().stream())
            .map(exit -> place(exit.map(), exit.to()));
    Stream<Place> warps =
        content.maps().stream()
            .flatMap(map -> map.npcs().stream())
            .flatMap(npc -> npc.pages().stream())
            .flatMap(page -> warps(page.commands()));
    return Stream.of(
            Stream.of(place(content.start().map(), content.start().pos())), exits, warps)
        .flatMap(Function.identity())
        .toList();
  }

  private static Stream<Place> warps(List<Command> commands) {
    return commands.stream()
        .flatMap(
            command ->
                switch (command) {
                  case Command.Warp warp -> Stream.of(place(warp.map(), warp.pos()));
                  case Command.Choice choice ->
                      choice.options().stream().flatMap(option -> warps(option.then()));
                  case Command.Branch branch ->
                      Stream.concat(warps(branch.then()), warps(branch.otherwise()));
                  default -> Stream.empty();
                });
  }

  private static Place place(String map, GridPos pos) {
    return Place.builder().map(map).pos(pos).build();
  }

  private static boolean canTalkTo(Npc npc, GameMap map, Set<GridPos> reached) {
    return Stream.of(Direction.values())
        .anyMatch(
            side -> {
              GridPos next = npc.pos().step(side);
              return reached.contains(map.isCounter(next) ? next.step(side) : next);
            });
  }
}
