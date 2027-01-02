package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RemoteServerTest {

  /** Answers with what it was asked. */
  private static final class Echo implements GameControl {

    @Override
    public Map<String, Object> look() {
      Map<String, Object> view = new LinkedHashMap<>();
      view.put("screen", "World");
      view.put("at", "1 2");
      view.put("party", List.of(Map.of("name", "Ü", "level", 3)));
      return view;
    }

    @Override
    public Map<String, Object> press(List<String> keys) {
      if (keys.isEmpty()) {
        throw new IllegalArgumentException("No keys");
      }
      return Map.of("keys", keys);
    }

    @Override
    public Map<String, Object> goTo(int x, int y) {
      return Map.of("sum", x + y);
    }

    @Override
    public byte[] picture() {
      return new byte[] {1, 2, 3};
    }

    @Override
    public boolean isClosed() {
      return false;
    }

    @Override
    public void close() {
      throw new IllegalStateException("A guest can't close the player's game");
    }
  }

  @TempDir private Path folder;
  private Path socket;
  private RemoteSwitch power;

  @BeforeEach
  void turnOn() {
    socket = folder.resolve("game").resolve("mcp.sock");
    power = new RemoteSwitch();
    power.setDoor(new RemoteServer(socket, new Echo()));
    power.flip();
    assertTrue(power.isOn());
  }

  @AfterEach
  void turnOff() {
    if (power.isOn()) {
      power.flip();
    }
  }

  @Test
  void aProgramPlaysThroughTheSocket() {
    RemoteClient client = RemoteClient.connect(socket).orElseThrow();

    assertEquals(new Echo().look(), client.look());
    assertEquals(List.of("screen", "at", "party"), List.copyOf(client.look().keySet()));
    assertEquals(Map.of("keys", List.of("Up*2")), client.press(List.of("Up*2")));
    assertEquals(Map.of("sum", 7), client.goTo(3, 4));
    assertArrayEquals(new byte[] {1, 2, 3}, client.picture());
    List<String> none = List.of();
    assertEquals(
        "No keys",
        assertThrows(IllegalStateException.class, () -> client.press(none)).getMessage());
    assertFalse(client.isClosed());
  }

  @Test
  void turningItOffSendsProgramsAway() {
    RemoteClient client = RemoteClient.connect(socket).orElseThrow();
    client.look();

    power.flip();

    assertThrows(IllegalStateException.class, client::look);
    assertTrue(client.isClosed());
    assertFalse(Files.exists(socket));
    assertEquals(Optional.empty(), RemoteClient.connect(socket));

    power.flip();
    assertEquals("World", RemoteClient.connect(socket).orElseThrow().look().get("screen"));
  }

  @Test
  void onlyOneGameCanBeOn() {
    RemoteSwitch other = new RemoteSwitch();
    other.setDoor(new RemoteServer(socket, new Echo()));

    assertEquals(
        "MCP can't be turned on: it is on in another window of the game", other.flip());
    assertFalse(other.isOn());
    assertTrue(RemoteClient.connect(socket).isPresent());
  }

  @Test
  void aSocketLeftBehindIsReplaced() throws Exception {
    power.flip();
    Files.writeString(socket, "");

    power.flip();

    assertTrue(power.isOn());
    assertTrue(RemoteClient.connect(socket).isPresent());
  }
}
