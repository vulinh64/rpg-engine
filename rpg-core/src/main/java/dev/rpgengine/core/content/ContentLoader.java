package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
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

  /** The field of the main file with the ids of the maps, and the folder of their files. */
  static final String MAPS = "maps";

  static final Pattern MAP_ID = Pattern.compile("[A-Za-z0-9_-]+");

  public static GameContent load(InputStream json) throws IOException {
    return checked(Json.read(() -> MAPPER.readValue(json, GameContent.class)));
  }

  /**
   * Loads a game whose data is split into a main file, one per {@link ContentFile} and one per map.
   */
  public static GameContent load(Source source) throws IOException {
    return checked(read(source));
  }

  /** Everything wrong with the content, one line each. */
  public static List<String> problems(GameContent content) {
    return ContentValidator.problems(content);
  }

  static GameContent read(Source source) throws IOException {
    return convert(join(source));
  }

  /** Puts the files together to one object with everything in it. */
  static ObjectNode join(Source source) throws IOException {
    ObjectNode game = mainFile(source);
    for (ContentFile file : ContentFile.values()) {
      game.set(file.getField(), tree(source, file.getFileName()));
    }
    if (game.get(MAPS) instanceof ArrayNode maps) {
      for (int i = 0; i < maps.size(); i++) {
        if (maps.get(i).isString()) {
          maps.set(i, map(source, maps.get(i).stringValue()));
        }
      }
    }
    return game;
  }

  static GameContent convert(ObjectNode game) throws IOException {
    return Json.read(() -> MAPPER.treeToValue(game, GameContent.class));
  }

  static JsonNode parse(byte[] json) throws IOException {
    return Json.read(() -> MAPPER.readTree(json));
  }

  /** The names of all files the game's data is split into. */
  static List<String> fileNames(Source source) throws IOException {
    List<String> names = new ArrayList<>();
    names.add(ContentFile.MAIN);
    for (ContentFile file : ContentFile.values()) {
      names.add(file.getFileName());
    }
    if (mainFile(source).get(MAPS) instanceof ArrayNode maps) {
      for (JsonNode map : maps) {
        if (map.isString()) {
          names.add(mapFile(map.stringValue()));
        }
      }
    }
    return List.copyOf(names);
  }

  private static ObjectNode mainFile(Source source) throws IOException {
    if (tree(source, ContentFile.MAIN) instanceof ObjectNode game) {
      return game;
    }
    throw new IOException(ContentFile.MAIN + " has to hold an object");
  }

  /** A map is called like its file. */
  private static ObjectNode map(Source source, String id) throws IOException {
    if (tree(source, mapFile(id)) instanceof ObjectNode map) {
      return map.put("id", id);
    }
    throw new IOException(mapFile(id) + " has to hold an object");
  }

  private static String mapFile(String id) throws IOException {
    if (!MAP_ID.matcher(id).matches()) {
      throw new IOException("A map can't be called \"" + id + "\": use letters, digits, - and _");
    }
    return MAPS + "/" + id + ".json";
  }

  private static JsonNode tree(Source source, String fileName) throws IOException {
    try (InputStream json = source.open(fileName)) {
      if (json == null) {
        throw new IOException(fileName + " is missing");
      }
      return Json.read(() -> MAPPER.readTree(json));
    } catch (NoSuchFileException e) {
      throw new IOException(fileName + " is missing", e);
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
