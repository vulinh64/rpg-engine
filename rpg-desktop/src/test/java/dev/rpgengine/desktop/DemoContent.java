package dev.rpgengine.desktop;

import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.content.GameContent;
import java.io.IOException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class DemoContent {

  static GameContent load() throws IOException {
    return ContentLoader.load(name -> DemoContent.class.getResourceAsStream("/demo/" + name));
  }
}
