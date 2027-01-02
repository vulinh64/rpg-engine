package dev.rpgengine.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Lets an AI agent play the game over the Model Context Protocol, on standard input and output.
 * Arguments: {@code --hidden} plays without showing the window; anything else is the folder for the
 * save, instead of {@code ~/.my-rpg-agent}.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class McpLauncher {

  /** Tells when the other side has hung up. */
  private static final class Watched extends FilterInputStream {

    private final Runnable ended;

    private Watched(InputStream in, Runnable ended) {
      super(in);
      this.ended = ended;
    }

    @Override
    public int read() throws IOException {
      return watch(super.read());
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
      return watch(super.read(bytes, offset, length));
    }

    private int watch(int result) {
      if (result < 0) {
        ended.run();
      }
      return result;
    }
  }

  private static final String HIDDEN = "--hidden";

  public static void main(String[] args) throws InterruptedException {
    List<String> options = List.of(args);
    Path home =
        options.stream()
            .filter(option -> !option.equals(HIDDEN))
            .findFirst()
            .map(Path::of)
            .orElse(Path.of(System.getProperty("user.home"), ".my-rpg-agent"));
    GameHost host = new GameHost(home, options.contains(HIDDEN));

    // Only messages may go to the output; what the game logs would break them.
    PrintStream messages = System.out;
    System.setOut(System.err);
    McpServer.sync(
            new StdioServerTransportProvider(
                McpJsonDefaults.getMapper(), new Watched(System.in, host::end), messages))
        .serverInfo("rpg-engine", "0.1.0")
        .instructions(GameTools.INSTRUCTIONS)
        .capabilities(ServerCapabilities.builder().tools(false).build())
        .tools(new GameTools(host).all())
        .build();
    host.run();
    System.exit(0);
  }
}
