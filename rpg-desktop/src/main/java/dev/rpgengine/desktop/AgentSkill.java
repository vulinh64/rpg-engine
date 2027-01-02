package dev.rpgengine.desktop;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** The guide that teaches an AI agent to play: a folder with a SKILL.md, which many agents read. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class AgentSkill {

  /** The folder has to have the name of the skill. */
  static final String FILE = "skills/play-rpg-engine/SKILL.md";

  /** Writes the guide, over an older one, and returns where it is. */
  static Path export(Path home) throws IOException {
    Path file = home.resolve(FILE);
    try (InputStream guide = AgentSkill.class.getResourceAsStream("/" + FILE)) {
      if (guide == null) {
        throw new FileNotFoundException(FILE);
      }
      Files.createDirectories(file.getParent());
      Files.copy(guide, file, StandardCopyOption.REPLACE_EXISTING);
    }
    return file;
  }
}
