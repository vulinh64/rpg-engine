package dev.rpgengine.core.json;

import java.io.IOException;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

/** How all of the game's JSON is read and written. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Json {

  /**
   * Comments are allowed, a misspelt field is a mistake, a number or a yes/no that is left out is 0
   * or no, and fields are written in the order of the record.
   */
  public static JsonMapper.Builder builder() {
    return JsonMapper.builder()
        .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS)
        .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY);
  }

  /** Reports unreadable JSON like any other file that can't be read, so callers can't miss it. */
  public static <T> T read(Supplier<T> reading) throws IOException {
    try {
      return reading.get();
    } catch (JacksonException e) {
      throw new IOException(e.getMessage(), e);
    }
  }

  /** What is wrong with a file, without the details only a programmer of the engine needs. */
  public static String explain(IOException problem) {
    return switch (problem.getCause()) {
      case UnrecognizedPropertyException unknown ->
          "there is no field \"" + unknown.getPropertyName() + "\"";
      case JacksonException json when json.getLocation() != null
          && json.getLocation().getLineNr() > 0 ->
          "line " + json.getLocation().getLineNr() + ": " + json.getOriginalMessage();
      case JacksonException json -> json.getOriginalMessage();
      case null, default -> problem.toString();
    };
  }
}
