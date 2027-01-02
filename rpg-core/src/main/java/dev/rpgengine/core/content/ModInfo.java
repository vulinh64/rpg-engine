package dev.rpgengine.core.content;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import lombok.Builder;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** What a mod says about itself. */
@Builder
record ModInfo(String id, String description) {

  static final String FILE_NAME = "mod-info.json";
  static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]+");

  /** Later versions may know more fields. */
  private static final JsonMapper MAPPER =
      Json.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

  static ModInfo read(Path folder) throws IOException {
    Path file = folder.resolve(FILE_NAME);
    if (!Files.exists(file)) {
      throw new IOException("has no " + FILE_NAME);
    }
    byte[] json = Files.readAllBytes(file);
    ModInfo info;
    try {
      info = Json.read(() -> MAPPER.readValue(json, ModInfo.class));
    } catch (IOException e) {
      throw new IOException(FILE_NAME + ": " + Json.explain(e), e);
    }
    if (info == null || info.id() == null || !ID.matcher(info.id()).matches()) {
      throw new IOException(FILE_NAME + " needs an \"id\" of letters, digits, - and _");
    }
    if (info.description() == null || info.description().isBlank()) {
      throw new IOException(FILE_NAME + " needs a \"description\"");
    }
    return info;
  }
}
