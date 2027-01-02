package dev.rpgengine.mcp;

import dev.toonformat.jtoon.JToon;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Content;
import io.modelcontextprotocol.spec.McpSchema.ImageContent;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;

/** What a program can do with the game. */
@RequiredArgsConstructor
final class GameTools {

  static final String INSTRUCTIONS =
      """
      Plays a role-playing game as a person would: with keys. If the user has the game open with MCP turned on in its \
      main menu, you play that game together with them, and look says so: it is their save, so ask before you replace \
      it with F5 or start a new game. Otherwise a window of your own opens, with a save of your own.

      look, press and go_to answer in TOON, with what is on the screen. text has it line by line; a star marks what is \
      chosen or stands out. rows is the map, one character per tile; x counts to the right (a is 10, b is 20 in the \
      row "x") and y down. # can't be walked on. Walking: N people and things, E enemies, X ways out; the party is \
      where at says; while talking is true, Enter goes on and nobody can walk. Battle: A-Z heroes, a-z enemies, \
      + tiles that can be picked. To be short, press and go_to leave \
      out tables that are the same as before; look tells everything.

      Start: the main menu comes first; Enter starts the game. F1 shows all keys.
      Walking: go_to walks to a tile or next to a person or thing and looks at it, Enter then talks or opens. \
      I items, K skills, J quests, M map of the world, F5 saves, F9 loads.
      Battle: go_to puts the cursor on a hero, Enter picks it, go_to one of the + tiles, Enter walks there and opens \
      the menu. Up and Down choose, Enter confirms, Escape goes back. When aiming, go_to the target and press Enter. \
      Every hero can walk and then act once per turn. Tab ends the turn for all. Attacks from behind always hit.
      """;

  private final GameHost host;

  List<SyncToolSpecification> all() {
    return List.of(
        tool(
            "look",
            "Tells all that is on the screen now. Joins the user's game or opens one if needed.",
            schema(Collections.emptyMap()),
            _ -> look()),
        tool(
            "press",
            "Presses keys one after the other and tells what is on the screen then. Waits after each until the game "
                + "needs the player again. Keys: Up, Down, Left, Right, Enter, Escape, Tab, letters, F1 to F12. "
                + "\"Down*3\" presses a key three times; that ends early if another screen comes up, such as a battle.",
            schema(
                Map.of(
                    "keys",
                    Map.of(
                        "type", "array",
                        "items", Map.of("type", "string"),
                        "description", "For example [\"Down*2\", \"Enter\"]"))),
            arguments -> toon(host.game().press(strings(arguments.get("keys"))))),
        tool(
            "go_to",
            "When walking: goes to a tile, around enemies if possible, or next to the person or thing there, and looks "
                + "at it. In battle: puts the cursor on the tile. Tells what is on the screen then.",
            schema(
                Map.of("x", Map.of("type", "integer"), "y", Map.of("type", "integer"))),
            arguments ->
                toon(host.game().goTo(number(arguments.get("x")), number(arguments.get("y"))))),
        tool(
            "picture",
            "Takes a picture of the screen, to see how it looks.",
            schema(Collections.emptyMap()),
            _ -> image(host.game().picture())),
        tool(
            "close",
            "Closes your game; what wasn't saved with F5 is lost. Leaves the user's game open.",
            schema(Collections.emptyMap()),
            _ -> {
              host.close();
              return text("Closed");
            }));
  }

  private Content look() {
    Map<String, Object> view = new LinkedHashMap<>(host.game().look());
    if (host.isPlayers()) {
      view.put("game", "the user's own, with their save");
    }
    return toon(view);
  }

  private SyncToolSpecification tool(
      String name,
      String description,
      Map<String, Object> schema,
      Function<Map<String, Object>, Content> action) {
    return SyncToolSpecification.builder()
        .tool(Tool.builder(name, schema).description(description).build())
        .callHandler((_, request) -> call(action, request.arguments()))
        .build();
  }

  /** One at a time: two calls at once would press keys into each other's menus. */
  private synchronized CallToolResult call(
      Function<Map<String, Object>, Content> action, Map<String, Object> arguments) {
    try {
      Map<String, Object> given = arguments == null ? Collections.emptyMap() : arguments;
      return CallToolResult.builder(List.of(action.apply(given))).isError(false).build();
    } catch (IllegalArgumentException | IllegalStateException e) {
      return CallToolResult.builder(List.of(text(e.getMessage()))).isError(true).build();
    } catch (RuntimeException | LinkageError e) {
      // Without an answer the other side would wait forever.
      return CallToolResult.builder(List.of(text("Failed: " + e))).isError(true).build();
    }
  }

  /** TOON writes the names of the fields once per table, which saves a model many tokens. */
  private static Content toon(Map<String, Object> view) {
    return text(JToon.encode(view));
  }

  private static Content text(String text) {
    return TextContent.builder(text).build();
  }

  private static Content image(byte[] png) {
    return ImageContent.builder(Base64.getEncoder().encodeToString(png), "image/png").build();
  }

  /** All properties are required. */
  private static Map<String, Object> schema(Map<String, Object> properties) {
    return Map.of(
        "type", "object",
        "properties", properties,
        "required", properties.keySet().stream().sorted().toList());
  }

  private static List<String> strings(Object value) {
    if (value instanceof List<?> list) {
      return list.stream().map(String::valueOf).toList();
    }
    throw new IllegalArgumentException("keys has to be a list");
  }

  private static int number(Object value) {
    if (value instanceof Number number) {
      return number.intValue();
    }
    throw new IllegalArgumentException("x and y have to be numbers");
  }
}
