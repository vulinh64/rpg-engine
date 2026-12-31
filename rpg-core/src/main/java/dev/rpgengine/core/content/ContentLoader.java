package dev.rpgengine.core.content;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Reads game data from JSON (comments allowed) and refuses data with mistakes in it. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ContentLoader {

  private static final ObjectMapper MAPPER =
      JsonMapper.builder()
          .enable(JsonParser.Feature.ALLOW_COMMENTS)
          .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
          .build();

  public static GameContent load(InputStream json) throws IOException {
    GameContent content = MAPPER.readValue(json, GameContent.class);
    List<String> problems = ContentValidator.problems(content);
    if (!problems.isEmpty()) {
      throw new ContentException(problems);
    }
    return content;
  }
}
