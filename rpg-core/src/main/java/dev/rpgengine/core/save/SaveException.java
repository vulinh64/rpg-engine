package dev.rpgengine.core.save;

import java.io.IOException;

/** A saved game that can't be used, for example because the game data has changed since. */
public final class SaveException extends IOException {

  public SaveException(String message) {
    super(message);
  }
}
