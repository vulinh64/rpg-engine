package dev.rpgengine.desktop;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;

/**
 * Lets programs of the same user play a game that is already running. They come in through a file
 * and not over the network, so neither websites nor other computers can.
 */
@RequiredArgsConstructor
final class RemoteServer implements RemoteSwitch.Door {

  private final Path socket;
  private final GameControl game;
  private final Set<SocketChannel> guests = ConcurrentHashMap.newKeySet();
  private ServerSocketChannel entrance;

  @Override
  public synchronized void open() throws IOException {
    if (RemoteClient.connect(socket).map(RemoteServer::leave).isPresent()) {
      throw new IOException("it is on in another window of the game");
    }
    Files.createDirectories(socket.getParent());
    // Left behind by a game that was not closed properly.
    Files.deleteIfExists(socket);
    ServerSocketChannel opened = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
    try {
      opened.bind(UnixDomainSocketAddress.of(socket));
      if (Files.getFileAttributeView(socket, PosixFileAttributeView.class) != null) {
        Files.setPosixFilePermissions(socket, PosixFilePermissions.fromString("rw-------"));
      }
    } catch (IOException | RuntimeException e) {
      opened.close();
      throw e;
    }
    entrance = opened;
    Thread.ofVirtual().start(() -> welcome(opened));
  }

  @Override
  public synchronized void close() {
    if (entrance == null) {
      return;
    }
    try {
      entrance.close();
      for (SocketChannel guest : guests) {
        guest.close();
      }
      Files.deleteIfExists(socket);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } finally {
      entrance = null;
      guests.clear();
    }
  }

  private void welcome(ServerSocketChannel opened) {
    while (opened.isOpen()) {
      try {
        SocketChannel guest = opened.accept();
        guests.add(guest);
        Thread.ofVirtual().start(() -> serve(guest));
      } catch (IOException _) {
        // Closed in the meantime, or a guest who was gone at once.
      }
    }
  }

  private void serve(SocketChannel guest) {
    try (guest;
        BufferedReader in =
            new BufferedReader(Channels.newReader(guest, StandardCharsets.UTF_8));
        BufferedWriter out =
            new BufferedWriter(Channels.newWriter(guest, StandardCharsets.UTF_8))) {
      for (RemoteMessage.Request request = RemoteMessage.read(in, RemoteMessage.Request.class);
          request != null;
          request = RemoteMessage.read(in, RemoteMessage.Request.class)) {
        RemoteMessage.write(out, answer(request));
      }
    } catch (IOException _) {
      // The guest has left or doesn't speak the language.
    } finally {
      guests.remove(guest);
    }
  }

  private RemoteMessage.Reply answer(RemoteMessage.Request request) {
    RemoteMessage.Reply.ReplyBuilder reply = RemoteMessage.Reply.builder();
    try {
      return switch (request.action()) {
        case LOOK -> reply.view(game.look()).build();
        case PRESS -> reply.view(game.press(request.keys())).build();
        case GO_TO -> reply.view(game.goTo(request.x(), request.y())).build();
        case PICTURE -> reply.picture(game.picture()).build();
        case null -> reply.error("Nothing was asked for").build();
      };
    } catch (RuntimeException e) {
      return reply.error(String.valueOf(e.getMessage())).build();
    }
  }

  private static boolean leave(RemoteClient client) {
    client.close();
    return true;
  }
}
