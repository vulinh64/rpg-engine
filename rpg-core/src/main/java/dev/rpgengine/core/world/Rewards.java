package dev.rpgengine.core.world;

import java.util.Collections;
import java.util.List;
import lombok.Builder;

/** What a won battle brought. */
@Builder
public record Rewards(int experience, List<String> levelUps) {

  public Rewards {
    levelUps = levelUps == null ? Collections.emptyList() : List.copyOf(levelUps);
  }
}
