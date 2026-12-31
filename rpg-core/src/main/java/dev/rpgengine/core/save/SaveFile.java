package dev.rpgengine.core.save;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.RequiredArgsConstructor;

/** One saved game on disk, stored as JSON. */
@RequiredArgsConstructor
public final class SaveFile {

  private static final ObjectMapper MAPPER =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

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
    SaveGame save = MAPPER.readValue(Files.readAllBytes(path), SaveGame.class);
    if (save == null) {
      throw new SaveException("The save is empty");
    }
    return save;
  }
}
