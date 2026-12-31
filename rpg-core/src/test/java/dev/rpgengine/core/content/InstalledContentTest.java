package dev.rpgengine.core.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstalledContentTest {

  @TempDir private Path home;

  @Test
  void installsAndFollowsNewVersions() throws IOException {
    install("one");
    assertEquals("one game.json", read("game.json"));
    assertEquals("one items.json", read("items.json"));

    install("two");
    assertEquals("two game.json", read("game.json"));
    assertEquals("two items.json", read("items.json"));
  }

  @Test
  void leavesEverythingAloneOnceAnythingWasEdited() throws IOException {
    install("one");
    Files.writeString(home.resolve("data/items.json"), "mine");

    install("two");

    assertEquals("mine", read("items.json"));
    assertEquals("one game.json", read("game.json"));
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

    assertThrows(IOException.class, installed::load);
  }

  private InstalledContent install(String version) throws IOException {
    InstalledContent installed =
        new InstalledContent(
            home.resolve("data"),
            name ->
                new ByteArrayInputStream(
                    (version + " " + name).getBytes(StandardCharsets.UTF_8)));
    installed.update();
    return installed;
  }

  private String read(String name) throws IOException {
    return Files.readString(home.resolve("data").resolve(name));
  }
}
