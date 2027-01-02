package dev.rpgengine.desktop;

import java.io.IOException;
import lombok.Getter;
import lombok.Setter;

/** Whether programs may play the game. The player turns it on and off in the main menu. */
final class RemoteSwitch {

  /** Lets programs in from outside while the switch is on. */
  interface Door {

    void open() throws IOException;

    void close();
  }

  /** Read by the threads of the programs. */
  @Getter private volatile boolean on;

  /** Null if there is no way in from outside. */
  @Setter private Door door;

  /** Returns what to tell the player. */
  String flip() {
    if (on) {
      on = false;
      if (door != null) {
        door.close();
      }
      return "Only you can play now";
    }
    try {
      if (door != null) {
        door.open();
      }
      on = true;
      return "AI agents can play this game now, with your save. Your keys still work";
    } catch (IOException e) {
      return "MCP can't be turned on: " + e.getMessage();
    }
  }
}
