package dev.rpgengine.core.content;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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

  private final Path folder;
  private final ContentLoader.Source source;

  /** Installs the data or brings it up to date, all of it or, if any file was edited, nothing. */
  public void update() throws IOException {
    List<String> names = ContentLoader.fileNames(source);
    List<String> installed = installed();
    if (isEdited(names) || isEdited(installed)) {
      return;
    }
    for (String name : names) {
      byte[] fresh;
      try (InputStream file = source.open(name)) {
        fresh = file.readAllBytes();
      }
      // The copy first: stopped in between, it looks edited and is left alone, but never lost.
      write(folder.resolve(name), fresh);
      write(original(name), fresh);
    }
    for (String name : installed) {
      if (!names.contains(name)) {
        Files.deleteIfExists(folder.resolve(name));
        Files.deleteIfExists(original(name));
      }
    }
  }

  public GameContent load() throws IOException {
    return ContentLoader.load(name -> Files.newInputStream(folder.resolve(name)));
  }

  /** The names of the files from the last time, which may have been others than now. */
  private List<String> installed() throws IOException {
    Path originals = folder.resolve(ORIGINALS);
    if (!Files.exists(originals)) {
      return List.of();
    }
    try (Stream<Path> files = Files.walk(originals)) {
      return files
          .filter(Files::isRegularFile)
          .map(file -> originals.relativize(file).toString().replace('\\', '/'))
          .toList();
    }
  }

  private boolean isEdited(List<String> names) throws IOException {
    for (String name : names) {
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

  private static void write(Path file, byte[] content) throws IOException {
    Files.createDirectories(file.getParent());
    Files.write(file, content);
  }
}
