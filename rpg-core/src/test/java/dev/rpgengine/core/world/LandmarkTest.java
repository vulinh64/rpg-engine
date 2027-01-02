package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.save.SaveException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LandmarkTest {

  private static final GameMap TOWN = map("m", 0);
  private static final GameMap HOUSE =
      GameMap.builder().id("house").rows(List.of("..")).within("m").build();
  private static final GameMap CAVE = map("cave", 1);
  private static final GameMap SECRET =
      GameMap.builder().id("secret").rows(List.of("..")).build();
  private static final GameContent CONTENT = content(TOWN, HOUSE, CAVE, SECRET);

  @Test
  void knowsWhereThePartyIsAndWhereItHasBeen() throws SaveException {
    World world = World.newGame(CONTENT, UNLUCKY);
    assertEquals(Optional.of(TOWN), world.landmark());
    assertTrue(world.visited(TOWN));
    assertFalse(world.visited(CAVE));

    world.warp("house", GridPos.of(0, 0));
    assertEquals(Optional.of(TOWN), world.landmark());
    world.warp("cave", GridPos.of(0, 0));
    assertEquals(Optional.of(CAVE), world.landmark());
    world.warp("secret", GridPos.of(0, 0));
    assertEquals(Optional.empty(), world.landmark());

    World loaded = World.restore(CONTENT, world.save(), UNLUCKY);
    assertTrue(loaded.visited(CAVE));
  }

  @Test
  void twoLandmarksNeedTwoPlaces() {
    assertEquals(
        List.of("map other: its landmark is where that of cave is"),
        ContentLoader.problems(content(TOWN, CAVE, map("other", 1))).stream()
            .filter(problem -> problem.contains("landmark"))
            .toList());
  }

  private static GameMap map(String id, int x) {
    return GameMap.builder()
        .id(id)
        .rows(List.of(".."))
        .landmark(Landmark.builder().pos(GridPos.of(x, 0)).kind(Landmark.Kind.TOWN).build())
        .build();
  }

  private static GameContent content(GameMap... maps) {
    return Fixtures.content(List.of(".."), List.of(), List.of()).toBuilder()
        .maps(List.of(maps))
        .world(GameMap.builder().rows(List.of("...")).build())
        .build();
  }
}
