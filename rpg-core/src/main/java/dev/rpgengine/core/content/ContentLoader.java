package dev.rpgengine.core.content;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Reads game data from JSON (comments allowed) and refuses data with mistakes in it. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ContentLoader {

  /** Opens the data files by name, wherever they are. */
  @FunctionalInterface
  public interface Source {

    InputStream open(String fileName) throws IOException;
  }

  private static final ObjectMapper MAPPER =
      JsonMapper.builder()
          .enable(JsonParser.Feature.ALLOW_COMMENTS)
          .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
          .build();

  public static GameContent load(InputStream json) throws IOException {
    return checked(MAPPER.readValue(json, GameContent.class));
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
    return MAPPER.treeToValue(game, GameContent.class);
  }

  private static JsonNode tree(Source source, String fileName) throws IOException {
    try (InputStream json = source.open(fileName)) {
      if (json == null) {
        throw new IOException(fileName + " is missing");
      }
      return MAPPER.readTree(json);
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
