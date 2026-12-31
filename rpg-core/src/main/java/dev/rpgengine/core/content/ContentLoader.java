package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Reads game data from JSON (comments allowed) and refuses data with mistakes in it. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ContentLoader {

  /** Opens the data files by name, wherever they are. */
  @FunctionalInterface
  public interface Source {

    InputStream open(String fileName) throws IOException;
  }

  private static final JsonMapper MAPPER =
      Json.builder().enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY).build();

  public static GameContent load(InputStream json) throws IOException {
    return checked(Json.read(() -> MAPPER.readValue(json, GameContent.class)));
  }

  /** Loads a game whose data is split into a main file and one per {@link ContentFile}. */
  public static GameContent load(Source source) throws IOException {
    return checked(read(source));
  }

  /** Everything wrong with the content, one line each. */
  public static List<String> problems(GameContent content) {
    return ContentValidator.problems(content);
  }

  static GameContent read(Source source) throws IOException {
    JsonNode main = tree(source, ContentFile.MAIN);
    if (!(main instanceof ObjectNode game)) {
      throw new IOException(ContentFile.MAIN + " has to hold an object");
    }
    for (ContentFile file : ContentFile.values()) {
      game.set(file.getField(), tree(source, file.getFileName()));
    }
    return Json.read(() -> MAPPER.treeToValue(game, GameContent.class));
  }

  private static JsonNode tree(Source source, String fileName) throws IOException {
    try (InputStream json = source.open(fileName)) {
      if (json == null) {
        throw new IOException(fileName + " is missing");
      }
      return Json.read(() -> MAPPER.readTree(json));
    }
  }

  private static GameContent checked(GameContent content) {
    List<String> problems = problems(content);
    if (!problems.isEmpty()) {
      throw new ContentException(problems);
    }
    return content;
  }
}
