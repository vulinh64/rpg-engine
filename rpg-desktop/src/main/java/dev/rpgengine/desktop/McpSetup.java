package dev.rpgengine.desktop;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/** What an AI agent has to be told to find the game's MCP server on this computer. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class McpSetup {

  private static final Path SERVER = Path.of("rpg-mcp", "target", "app", "rpg-mcp.jar");

  /** The setup as JSON, or nothing if the server wasn't built. */
  static Optional<String> find() {
    String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    return program()
        .flatMap(McpSetup::server)
        .map(jar -> json(java, List.of("-jar", jar.toString())));
  }

  /**
   * The server's jar: the program itself in the packaged game, or else the one in the project that
   * the program belongs to.
   */
  static Optional<Path> server(Path program) {
    if (program.endsWith(SERVER.getFileName())) {
      return Optional.of(program);
    }
    return Stream.iterate(program.toAbsolutePath(), Objects::nonNull, Path::getParent)
        .map(folder -> folder.resolve(SERVER))
        .filter(Files::isRegularFile)
        .findFirst();
  }

  static String json(String command, List<String> arguments) {
    Map<String, Object> server = new LinkedHashMap<>();
    server.put("command", command);
    server.put("args", arguments);
    return JsonMapper.shared()
        .writerWithDefaultPrettyPrinter()
        .writeValueAsString(Map.of("mcpServers", Map.of("rpg-engine", server)));
  }

  private static Optional<Path> program() {
    try {
      return Optional.of(
          Path.of(McpSetup.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
    } catch (URISyntaxException _) {
      return Optional.empty();
    }
  }
}
