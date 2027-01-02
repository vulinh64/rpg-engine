package dev.rpgengine.desktop;

import java.util.List;
import java.util.Map;

/**
 * How a program plays the game. What it asks for wrongly is an {@link IllegalArgumentException} or
 * an {@link IllegalStateException}, with a message for whoever plays.
 */
public interface GameControl {

  /** All a player sees now: the text on the screen, the map and everyone on it. */
  Map<String, Object> look();

  /**
   * Presses keys one after the other. {@code Up*3} is three times up, and ends early, with all that
   * follows, if another screen comes up.
   *
   * @return what the player sees then, without the tables that are still the same
   */
  Map<String, Object> press(List<String> keys);

  /**
   * Walks to a tile, or next to whoever or whatever stands on it, and looks at it. In battle, moves
   * the cursor there.
   *
   * @return the same as {@link #press}
   */
  Map<String, Object> goTo(int x, int y);

  /** The picture on the screen as a PNG file. */
  byte[] picture();

  /** Whether nothing of this works any more. */
  boolean isClosed();

  /** Ends playing. */
  void close();
}
