package dev.rpgengine.core.content;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * A copy of the game data in a folder of the player's, who may edit it. Next to it are the files as
 * they were installed, to tell an edited copy from one that is only old.
 */
@RequiredArgsConstructor
public final class InstalledContent {

  private static final String ORIGINALS = ".original";
  private static final List<String> FILES =
      Stream.concat(
              Stream.of(ContentFile.MAIN),
              Arrays.stream(ContentFile.values()).map(ContentFile::getFileName))
          .toList();

  private final Path folder;
  private final ContentLoader.Source source;

  /** Installs the data or brings it up to date, all of it or, if any file was edited, nothing. */
  public void update() throws IOException {
    if (isEdited()) {
      return;
    }
    Files.createDirectories(folder.resolve(ORIGINALS));
    for (String name : FILES) {
      byte[] fresh;
      try (InputStream file = source.open(name)) {
        fresh = file.readAllBytes();
      }
      // The copy first: stopped in between, it looks edited and is left alone, but never lost.
      Files.write(folder.resolve(name), fresh);
      Files.write(original(name), fresh);
    }
  }

  public GameContent load() throws IOException {
    return ContentLoader.load(name -> Files.newInputStream(folder.resolve(name)));
  }

  private boolean isEdited() throws IOException {
    for (String name : FILES) {
      Path file = folder.resolve(name);
      if (Files.exists(file)
          && (!Files.exists(original(name)) || Files.mismatch(file, original(name)) >= 0)) {
        return true;
      }
    }
    return false;
  }

  private Path original(String name) {
    return folder.resolve(ORIGINALS).resolve(name);
  }
}
