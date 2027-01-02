package dev.rpgengine.desktop;

import dev.rpgengine.core.json.Json;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.NoArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/** What a program and a running game say to each other: a line of JSON each. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class RemoteMessage {

  enum Action {
    LOOK,
    PRESS,
    GO_TO,
    PICTURE
  }

  /**
   * @param keys for {@link Action#PRESS}
   * @param x for {@link Action#GO_TO}
   * @param y for {@link Action#GO_TO}
   */
  @Builder
  record Request(Action action, List<String> keys, int x, int y) {
    Request {
      keys = keys == null ? Collections.emptyList() : List.copyOf(keys);
    }
  }

  /**
   * @param view what the player sees, unless a picture was asked for
   * @param error what went wrong, or null
   */
  @Builder
  record Reply(Map<String, Object> view, byte[] picture, String error) {
    Reply {
      // Not Map.copyOf: the order of the fields has to stay.
      view =
          view == null
              ? Collections.emptyMap()
              : Collections.unmodifiableMap(new LinkedHashMap<>(view));
      picture = picture == null ? NOTHING : picture;
    }
  }

  private static final byte[] NOTHING = new byte[0];
  private static final JsonMapper MAPPER = Json.builder().build();

  static void write(BufferedWriter out, Object message) throws IOException {
    out.write(MAPPER.writeValueAsString(message));
    out.newLine();
    out.flush();
  }

  /** The next message, or null if the other side has hung up. */
  static <T> T read(BufferedReader in, Class<T> type) throws IOException {
    String line = in.readLine();
    return line == null ? null : Json.read(() -> MAPPER.readValue(line, type));
  }
}
