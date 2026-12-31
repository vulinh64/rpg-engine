package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.rules.Property;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.world.GameMap;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentFolderTest {

  @TempDir private Path path;
  private ContentFolder folder;

  @BeforeEach
  void writeFiles() throws IOException {
    Files.writeString(path.resolve("game.json"), "// kept\n{\"title\": \"T\", \"levelCap\": 5}");
    for (ContentFile file : ContentFile.values()) {
      Files.writeString(path.resolve(file.getFileName()), "[]");
    }
    Files.writeString(
        path.resolve("items.json"),
        "[{\"id\": \"salve\", \"kind\": \"CONSUMABLE\", \"abilities\": [{\"type\": \"HEAL\", \"amount\": 5}]}]");
    folder = new ContentFolder(path);
  }

  @Test
  void writesOnlyWhatChanged() throws IOException {
    GameContent content = folder.read();
    ItemDefinition salve = content.items().getFirst().toBuilder().price(9).build();

    folder.write(content.toBuilder().items(List.of(salve)).build());

    assertEquals(
        """
        [
          {"id": "salve", "kind": "CONSUMABLE", "price": 9, "abilities": [{"type": "HEAL", "amount": 5}]}
        ]
        """,
        Files.readString(path.resolve("items.json")));
    assertEquals("[]", Files.readString(path.resolve("spells.json")));
    assertTrue(Files.readString(path.resolve("game.json")).startsWith("// kept"));
    assertEquals(9, new ContentFolder(path).read().items().getFirst().price());
  }

  @Test
  void doesNotOverwriteWhatSomebodyElseChanged() throws IOException {
    GameContent content = folder.read();
    Files.writeString(path.resolve("items.json"), "[ ]");
    GameContent edited = content.toBuilder().items(List.of()).build();

    assertThrows(IOException.class, () -> folder.write(edited));

    assertEquals("[ ]", Files.readString(path.resolve("items.json")));
  }

  @Test
  void alwaysWritesSetsAndMapsInTheSameOrder() {
    StatusDefinition ward =
        StatusDefinition.builder().id("ward").prevents(Set.of("d", "b", "a", "c")).build();
    UnitDefinition unit =
        UnitDefinition.builder()
            .id("u")
            .weaknesses(Set.of(Element.HOLY, Element.FIRE, Element.ICE))
            .properties(Set.of(Property.BLANK, Property.UNDEAD, Property.STEEL))
            .statusResistances(Map.of("c", 3, "a", 1, "b", 2))
            .build();

    assertEquals(
        """
        [
          {"id": "ward", "prevents": ["a", "b", "c", "d"], "levels": 1},
          {
            "id": "u",
            "statusResistances": {"a": 1, "b": 2, "c": 3},
            "weaknesses": ["FIRE", "ICE", "HOLY"],
            "properties": ["UNDEAD", "STEEL", "BLANK"]
          }
        ]
        """,
        ContentWriter.write(List.of(ward, unit)));
  }

  @Test
  void mapsHaveFilesOfTheirOwn() throws IOException {
    Files.writeString(
        path.resolve("game.json"),
        "{\"maps\": [\"town\", {\"id\": \"inside\", \"rows\": [\".\"]}]}");
    assertEquals(
        "maps/town.json is missing",
        assertThrows(IOException.class, folder::read).getMessage());
    Files.createDirectory(path.resolve("maps"));
    Files.writeString(
        path.resolve("maps/town.json"), "// note\n{\"name\": \"Town\", \"rows\": [\"..\"]}");

    GameContent content = folder.read();

    assertEquals(
        List.of("town", "inside"), content.maps().stream().map(GameMap::id).toList());
    assertEquals("Town", content.map("town").name());
  }

  @Test
  void aMapCannotLeaveItsFolder() throws IOException {
    Files.writeString(path.resolve("game.json"), "{\"maps\": [\"../items\"]}");

    assertTrue(
        assertThrows(IOException.class, folder::read).getMessage().contains("can't be called"));
  }
}
