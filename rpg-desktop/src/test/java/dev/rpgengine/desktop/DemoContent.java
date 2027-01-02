package dev.rpgengine.desktop;

import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class DemoContent {

  static GameContent load() throws IOException {
    return ContentLoader.load(DemoContent::open);
  }

  static InputStream open(String name) {
    return DemoContent.class.getResourceAsStream("/demo/" + name);
  }

  /** Puts the example mods from the project's folder into that of a player. */
  static void installMods(Path project, Path mods) throws IOException {
    Path examples = project.resolve("example-mods");
    try (Stream<Path> files = Files.walk(examples)) {
      for (Path file : files.filter(Files::isRegularFile).toList()) {
        Path target = mods.resolve(examples.relativize(file).toString());
        Files.createDirectories(target.getParent());
        Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
      }
    }
  }
}
