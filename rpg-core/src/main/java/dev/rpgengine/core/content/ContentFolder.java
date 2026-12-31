package dev.rpgengine.core.content;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * A game's data on disk, for editing. Writing never touches the main file, nor a file that somebody
 * else has changed since it was read.
 */
@RequiredArgsConstructor
public final class ContentFolder {

  @Getter private final Path path;

  /** The files as they were last read or written. */
  private final Map<ContentFile, String> known = new EnumMap<>(ContentFile.class);

  private GameContent saved;

  /** Reads everything, with or without mistakes; see {@link ContentLoader#problems}. */
  public GameContent read() throws IOException {
    GameContent content = ContentLoader.read(name -> Files.newInputStream(path.resolve(name)));
    for (ContentFile file : ContentFile.values()) {
      known.put(file, Files.readString(path.resolve(file.getFileName())));
    }
    saved = content;
    return content;
  }

  /** Writes the files whose content is different from what they had when read. */
  public void write(GameContent content) throws IOException {
    Map<ContentFile, String> changed = new EnumMap<>(ContentFile.class);
    for (ContentFile file : ContentFile.values()) {
      if (!file.getEntries().apply(content).equals(file.getEntries().apply(saved))) {
        changed.put(file, ContentWriter.write(file.getEntries().apply(content)));
      }
    }
    for (ContentFile file : changed.keySet()) {
      if (!Files.readString(path.resolve(file.getFileName())).equals(known.get(file))) {
        throw new IOException(
            file.getFileName() + " was changed by something else since it was opened");
      }
    }
    for (Map.Entry<ContentFile, String> file : changed.entrySet()) {
      replace(path.resolve(file.getKey().getFileName()), file.getValue());
      known.put(file.getKey(), file.getValue());
    }
    saved = content;
  }

  /** A crash halfway through leaves the old file in place. */
  private static void replace(Path file, String text) throws IOException {
    Path fresh = file.resolveSibling(file.getFileName() + ".tmp");
    Files.writeString(fresh, text);
    Files.move(
        fresh, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
  }
}
