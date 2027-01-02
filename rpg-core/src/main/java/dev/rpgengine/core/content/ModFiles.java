package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/** Puts the files of a mod together to one object, laid out like that of the whole game. */
@RequiredArgsConstructor
final class ModFiles {

  private static final String EXTENSION = ".json";
  private static final String MAP_FOLDER = ContentLoader.MAPS + "/";
  private static final Map<String, ContentFile> LISTS =
      Arrays.stream(ContentFile.values())
          .collect(Collectors.toUnmodifiableMap(ContentFile::getFileName, Function.identity()));

  private final Path folder;
  private final Consumer<String> problems;
  private final ObjectNode mod = JsonNodeFactory.instance.objectNode();

  ObjectNode read() throws IOException {
    for (String name : names()) {
      if (name.equals(ModInfo.FILE_NAME)) {
        continue;
      }
      try {
        add(name, ContentLoader.parse(Files.readAllBytes(folder.resolve(name))));
      } catch (IOException e) {
        problems.accept(name + ": " + Json.explain(e));
      }
    }
    return mod;
  }

  /** Hidden files and folders belong to other programs. */
  private List<String> names() throws IOException {
    try (Stream<Path> files = Files.walk(folder)) {
      return files
          .filter(Files::isRegularFile)
          .map(file -> folder.relativize(file).toString().replace('\\', '/'))
          .filter(name -> name.toLowerCase(Locale.ROOT).endsWith(EXTENSION))
          .filter(name -> !name.startsWith(".") && !name.contains("/."))
          .sorted()
          .toList();
    }
  }

  private void add(String name, JsonNode json) {
    if (name.equals(ContentFile.MAIN)) {
      addSettings(name, json);
    } else if (LISTS.containsKey(name)) {
      addList(name, json);
    } else if (name.startsWith(MAP_FOLDER)) {
      addMap(name, json);
    } else {
      problems.accept(name + ": the game has no such file");
    }
  }

  private void addSettings(String name, JsonNode json) {
    if (!(json instanceof ObjectNode settings)) {
      problems.accept(name + ": has to hold an object");
      return;
    }
    for (Map.Entry<String, JsonNode> setting : settings.properties()) {
      String field = setting.getKey();
      if (field.equals(ContentLoader.MAPS)) {
        problems.accept(name + ": maps are added as files in the folder " + MAP_FOLDER);
      } else if (LISTS.values().stream().anyMatch(list -> list.getField().equals(field))) {
        problems.accept(name + ": \"" + field + "\" belongs in a file of its own");
      } else {
        mod.set(field, setting.getValue());
      }
    }
  }

  private void addList(String name, JsonNode json) {
    if (json instanceof ArrayNode entries
        && StreamSupport.stream(entries.spliterator(), false).allMatch(ModMerge::hasId)) {
      mod.set(LISTS.get(name).getField(), entries);
    } else {
      problems.accept(name + ": has to hold a list, and every entry needs an \"id\"");
    }
  }

  private void addMap(String name, JsonNode json) {
    String id = name.substring(MAP_FOLDER.length(), name.length() - EXTENSION.length());
    if (!name.endsWith(EXTENSION) || !ContentLoader.MAP_ID.matcher(id).matches()) {
      problems.accept(name + ": a map's file is called with letters, digits, - and _");
    } else if (json instanceof ObjectNode map) {
      mod.withArray(ContentLoader.MAPS).add(map.put(ModMerge.ID, id));
    } else {
      problems.accept(name + ": has to hold an object");
    }
  }
}
