package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

/**
 * The file that says which mods to load. Players and the installers of mods edit it, so it may hold
 * anything.
 *
 * @param ids the mods in the order they are loaded
 * @param problems what is wrong with the file, one line each
 * @param broken whether nothing could be made of the file, so that writing would destroy something
 */
@Builder
record ModList(List<String> ids, List<String> problems, boolean broken) {

  static final String FILE_NAME = "mods.json";

  ModList {
    ids = ids == null ? Collections.emptyList() : List.copyOf(ids);
    problems = problems == null ? Collections.emptyList() : List.copyOf(problems);
  }

  /** Reads the list, and creates an empty one if there is none yet. */
  static ModList read(Path folder) {
    try {
      Path file = folder.resolve(FILE_NAME);
      if (!Files.exists(file)) {
        Files.createDirectories(folder);
        Files.writeString(file, "[]\n");
      }
      return of(ContentLoader.parse(Files.readAllBytes(file)));
    } catch (IOException e) {
      return builder().problems(List.of(Json.explain(e))).broken(true).build();
    }
  }

  static void write(Path folder, List<String> ids) throws IOException {
    String lines = ids.stream().map(id -> "\n  \"" + id + '"').collect(Collectors.joining(","));
    ContentFolder.replace(
        folder.resolve(FILE_NAME), ids.isEmpty() ? "[]\n" : "[" + lines + "\n]\n");
  }

  private static ModList of(JsonNode json) {
    if (json.isMissingNode()) {
      return builder().build();
    }
    if (!(json instanceof ArrayNode entries)) {
      return builder()
          .problems(List.of("has to hold a list, such as [\"my-mod\"]"))
          .broken(true)
          .build();
    }
    List<String> ids = new ArrayList<>();
    List<String> problems = new ArrayList<>();
    for (JsonNode entry : entries) {
      if (!entry.isString() || !ModInfo.ID.matcher(entry.stringValue()).matches()) {
        problems.add(entry + " can't be the id of a mod");
      } else if (!ids.contains(entry.stringValue())) {
        ids.add(entry.stringValue());
      }
    }
    return builder().ids(ids).problems(problems).build();
  }
}
