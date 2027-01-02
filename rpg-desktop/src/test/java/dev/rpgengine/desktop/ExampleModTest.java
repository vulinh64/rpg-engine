package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.content.Mods;
import dev.rpgengine.core.world.Npc;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The mod the README shows has to work with the game as it is. */
class ExampleModTest {

  @TempDir private Path mods;

  @Test
  void theExampleAddsToTheGame() throws IOException {
    DemoContent.installMods(Path.of(".."), mods);
    Files.writeString(mods.resolve("mods.json"), "[\"new-crypt\"]");
    TileSet tileSet;
    try (var tiles = DemoContent.open("tiles/tiles.json")) {
      tileSet = TileSet.load(tiles);
    }

    Mods.Result loaded = new Mods(mods, tileSet::problems).load(DemoContent::open);

    assertEquals(List.of(), loaded.rejected());
    assertEquals(List.of("new-crypt"), loaded.active());
    GameContent game = loaded.content();
    GameContent before = DemoContent.load();
    assertEquals(20, game.itemsById().get("tonic").price());
    assertEquals(
        before.itemsById().get("tonic").abilities(), game.itemsById().get("tonic").abilities());
    assertEquals(
        Stream.concat(before.shop("merchant").stock().stream(), Stream.of("strong-tonic")).toList(),
        game.shop("merchant").stock());
    assertEquals(before.maps().size() + 1, game.maps().size());
    assertEquals(
        List.of("ferryman", "village-chest", "crypt-stairs"),
        game.map("field").npcs().stream().map(Npc::id).toList());
    assertEquals(before.map("field").rows(), game.map("field").rows());
    assertTrue(game.map("crypt").enemies().getFirst().units().contains("crypt-guard"));
  }
}
