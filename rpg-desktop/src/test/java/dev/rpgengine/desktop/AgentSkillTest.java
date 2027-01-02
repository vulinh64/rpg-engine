package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentSkillTest {

  @TempDir private Path home;

  @Test
  void writesAGuideThatAgentsCanFind() throws Exception {
    Path file = AgentSkill.export(home);

    assertEquals(home.resolve("skills/play-rpg-engine/SKILL.md"), file);
    List<String> lines = Files.readAllLines(file);
    assertEquals("---", lines.get(0));
    assertEquals("name: " + file.getParent().getFileName(), lines.get(1));
    assertTrue(lines.get(2).startsWith("description: "));
    // The most that the format allows.
    assertTrue(lines.get(2).length() <= "description: ".length() + 1024);
    assertEquals("---", lines.get(3));
  }

  @Test
  void replacesAnOlderGuide() throws Exception {
    Path file = AgentSkill.export(home);
    String guide = Files.readString(file);
    Files.writeString(file, "old");

    AgentSkill.export(home);

    assertEquals(guide, Files.readString(file));
  }
}
