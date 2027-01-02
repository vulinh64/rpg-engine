package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.Input;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import dev.rpgengine.core.world.World;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What works without a window. */
class RemoteGameTest {

  @Test
  void keysCanBeRepeated() {
    RemoteGame.KeyPress up = RemoteGame.KeyPress.parse("up*3");
    assertEquals(Input.Keys.UP, up.key());
    assertEquals(3, up.times());
    assertEquals(Input.Keys.F5, RemoteGame.KeyPress.parse("F5").key());
    assertEquals(1, RemoteGame.KeyPress.parse(" Enter ").times());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "Jump", "Up*", "Up*x", "Up*0"})
  void unknownKeysAreRefused(String text) {
    assertThrows(IllegalArgumentException.class, () -> RemoteGame.KeyPress.parse(text));
  }

  @Test
  void theWayLeadsToATileOrNextToWhoeverStandsThere() throws IOException {
    World world = World.newGame(DemoContent.load(), _ -> false);
    Npc guard = npc(world, "guard");

    List<GridPos> path = RemoteGame.plan(world, guard.pos()).orElseThrow();

    assertEquals(1, path.getLast().distanceTo(guard.pos()));
    assertEquals(
        path.getLast(), RemoteGame.plan(world, path.getLast()).orElseThrow().getLast());
  }

  @Test
  void theWayGoesAroundEnemies() throws IOException {
    World world = World.newGame(DemoContent.load(), _ -> false);
    world.warp("cave", GridPos.of(11, 3));

    // Straight on, the spiders of the nest would attack.
    for (GridPos pos : RemoteGame.plan(world, GridPos.of(12, 5)).orElseThrow()) {
      world.warp("cave", pos);
      assertTrue(world.attacker().isEmpty(), "at " + pos);
    }
  }

  @Test
  void textIsReadLineByLineFromLeftToRight() {
    assertEquals(
        List.of("Title", "Attack / *Fireball", "Spell"),
        ScreenReader.lines(
            List.of(
                text("Spell", 10, 60, false),
                text("Fireball", 90, 42, true),
                text("Attack", 10, 40, false),
                text("", 10, 50, false),
                text("Title", 10, 10, false))));
  }

  @Test
  void mapsAreShownWithCoordinates() {
    GameMap map = GameMap.builder().id("m").rows(List.of("..#", "...")).solid("#").build();

    assertEquals(
        List.of(
            Map.of("tiles", "012", "y", "x"),
            Map.of("tiles", "@.#", "y", 0),
            Map.of("tiles", "..+", "y", 1)),
        ScreenReader.grid(
            map, Map.of(GridPos.of(0, 0), '@'), pos -> pos.equals(GridPos.of(2, 1))));
  }

  private static Npc npc(World world, String id) {
    return world.npcs().stream().filter(npc -> npc.id().equals(id)).findFirst().orElseThrow();
  }

  private static Canvas.Text text(String text, float x, float y, boolean marked) {
    return Canvas.Text.builder().text(text).x(x).y(y).marked(marked).build();
  }
}
