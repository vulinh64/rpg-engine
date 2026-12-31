package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.item.ItemDefinition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
}
