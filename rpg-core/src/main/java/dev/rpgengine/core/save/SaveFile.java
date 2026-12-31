package dev.rpgengine.core.save;

import dev.rpgengine.core.json.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** One saved game on disk, stored as JSON. */
@RequiredArgsConstructor
public final class SaveFile {

  private static final JsonMapper MAPPER =
      Json.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

  private final Path path;

  public boolean exists() {
    return Files.exists(path);
  }

  /** Replaces the save in one step, so a crash while writing can't destroy the previous one. */
  public void write(SaveGame save) throws IOException {
    Path target = path.toAbsolutePath();
    Files.createDirectories(target.getParent());
    Path draft = target.resolveSibling(target.getFileName() + ".tmp");
    Files.write(draft, MAPPER.writeValueAsBytes(save));
    Files.move(
        draft, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
  }

  public SaveGame read() throws IOException {
    byte[] json = Files.readAllBytes(path);
    SaveGame save = Json.read(() -> MAPPER.readValue(json, SaveGame.class));
    if (save == null) {
      throw new SaveException("The save is empty");
    }
    return save;
  }
}
