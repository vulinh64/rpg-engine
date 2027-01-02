package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class McpSetupTest {

  @TempDir private Path project;

  @Test
  void theSetupSurvivesPathsFromWindows() {
    String command = "C:\\Games\\my games\\runtime\\bin\\java";
    List<String> arguments = List.of("-jar", "C:\\Games\\my games\\app\\rpg-mcp.jar");

    assertEquals(
        Map.of(
            "mcpServers",
            Map.of("rpg-engine", Map.of("command", command, "args", arguments))),
        JsonMapper.shared().readValue(McpSetup.json(command, arguments), Map.class));
  }

  @Test
  void findsTheServerFromAnywhereInTheProject() throws Exception {
    Path classes = Files.createDirectories(project.resolve("rpg-desktop/target/classes"));
    assertEquals(Optional.empty(), McpSetup.server(classes));

    Path jar = project.resolve("rpg-mcp/target/app/rpg-mcp.jar");
    Files.createDirectories(jar.getParent());
    Files.writeString(jar, "");

    assertEquals(Optional.of(jar.toAbsolutePath()), McpSetup.server(classes));
  }

  @Test
  void thePackagedGameIsItsOwnServer() {
    Path packaged = project.resolve("app/rpg-mcp.jar");

    assertEquals(Optional.of(packaged), McpSetup.server(packaged));
  }
}
