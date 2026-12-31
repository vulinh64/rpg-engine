package dev.rpgengine.core.content;

import java.util.List;

/** The game data is unusable; the message lists every problem found. */
public final class ContentException extends RuntimeException {

  public ContentException(List<String> problems) {
    super("Invalid game content:\n- " + String.join("\n- ", problems));
  }
}
