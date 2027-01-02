package dev.rpgengine.desktop;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Plays a game that runs in another process, in which the player has turned that on. */
public final class RemoteClient implements GameControl {

  private final SocketChannel channel;
  private final BufferedReader in;
  private final BufferedWriter out;

  private RemoteClient(SocketChannel channel) {
    this.channel = channel;
    this.in = new BufferedReader(Channels.newReader(channel, StandardCharsets.UTF_8));
    this.out = new BufferedWriter(Channels.newWriter(channel, StandardCharsets.UTF_8));
  }

  /** The game the player has open, if there is one and programs may play it. */
  public static Optional<RemoteClient> toPlayersGame() {
    return connect(DesktopLauncher.SOCKET);
  }

  static Optional<RemoteClient> connect(Path socket) {
    if (!Files.exists(socket)) {
      return Optional.empty();
    }
    try {
      SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
      try {
        channel.connect(UnixDomainSocketAddress.of(socket));
        return Optional.of(new RemoteClient(channel));
      } catch (IOException _) {
        channel.close();
        return Optional.empty();
      }
    } catch (IOException _) {
      return Optional.empty();
    }
  }

  @Override
  public Map<String, Object> look() {
    return ask(RemoteMessage.Request.builder().action(RemoteMessage.Action.LOOK).build()).view();
  }

  @Override
  public Map<String, Object> press(List<String> keys) {
    return ask(
            RemoteMessage.Request.builder()
                .action(RemoteMessage.Action.PRESS)
                .keys(keys)
                .build())
        .view();
  }

  @Override
  public Map<String, Object> goTo(int x, int y) {
    return ask(
            RemoteMessage.Request.builder()
                .action(RemoteMessage.Action.GO_TO)
                .x(x)
                .y(y)
                .build())
        .view();
  }

  @Override
  public byte[] picture() {
    return ask(RemoteMessage.Request.builder().action(RemoteMessage.Action.PICTURE).build())
        .picture();
  }

  @Override
  public boolean isClosed() {
    return !channel.isOpen();
  }

  /** Leaves the game to the player. */
  @Override
  public void close() {
    try {
      channel.close();
    } catch (IOException _) {
      // Nothing is left to be lost.
    }
  }

  private synchronized RemoteMessage.Reply ask(RemoteMessage.Request request) {
    RemoteMessage.Reply reply;
    try {
      RemoteMessage.write(out, request);
      reply = RemoteMessage.read(in, RemoteMessage.Reply.class);
    } catch (IOException _) {
      reply = null;
    }
    if (reply == null) {
      close();
      throw new IllegalStateException(
          "The player has closed the game or turned MCP off. Ask them before you go on: the next "
              + "call opens a game of your own");
    }
    if (reply.error() != null) {
      throw new IllegalStateException(reply.error());
    }
    return reply;
  }
}
