package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstalledContentTest {

  @TempDir private Path home;

  @Test
  void installsAndFollowsNewVersions() throws IOException {
    install("one", "town", "cave");
    assertEquals("{\"title\": \"one\", \"maps\": [\"town\", \"cave\"]}", read("game.json"));
    assertEquals("one items.json", read("items.json"));
    assertEquals("one maps/cave.json", read("maps/cave.json"));

    install("two", "town", "field");
    assertEquals("two items.json", read("items.json"));
    assertEquals("two maps/town.json", read("maps/town.json"));
    assertEquals("two maps/field.json", read("maps/field.json"));
    assertFalse(Files.exists(home.resolve("data/maps/cave.json")));
  }

  @Test
  void keepsAnEditedMapThatIsNoLongerThere() throws IOException {
    install("one", "town", "cave");
    Files.writeString(home.resolve("data/maps/cave.json"), "mine");

    install("two", "town");

    assertEquals("mine", read("maps/cave.json"));
    assertEquals("one maps/town.json", read("maps/town.json"));
  }

  @Test
  void leavesEverythingAloneOnceAnythingWasEdited() throws IOException {
    install("one");
    Files.writeString(home.resolve("data/items.json"), "mine");

    install("two");

    assertEquals("mine", read("items.json"));
    assertEquals("one heroes.json", read("heroes.json"));
  }

  @Test
  void bringsBackWhatIsMissing() throws IOException {
    install("one");
    Files.delete(home.resolve("data/items.json"));

    install("one");

    assertEquals("one items.json", read("items.json"));
  }

  @Test
  void reportsFilesThatCannotBeRead() throws IOException {
    InstalledContent installed = install("not JSON:");

    assertThrows(IOException.class, () -> ContentLoader.load(installed.files()));
  }

  private InstalledContent install(String version, String... maps) throws IOException {
    String main =
        "{\"title\": \"%s\", \"maps\": [%s]}"
            .formatted(
                version,
                Stream.of(maps).map(map -> '"' + map + '"').collect(Collectors.joining(", ")));
    InstalledContent installed =
        new InstalledContent(
            home.resolve("data"),
            name ->
                new ByteArrayInputStream(
                    (name.equals("game.json") ? main : version + " " + name)
                        .getBytes(StandardCharsets.UTF_8)));
    installed.update();
    return installed;
  }

  private String read(String name) throws IOException {
    return Files.readString(home.resolve("data").resolve(name));
  }
}
