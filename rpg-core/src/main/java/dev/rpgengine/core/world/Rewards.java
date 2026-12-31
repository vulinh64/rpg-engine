package dev.rpgengine.core.world;

import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * What a won battle brought.
 *
 * @param items names of the items the enemies left behind
 */
@Builder
public record Rewards(int experience, int money, List<LevelUp> levelUps, List<String> items) {

  public Rewards {
    levelUps = levelUps == null ? Collections.emptyList() : List.copyOf(levelUps);
    items = items == null ? Collections.emptyList() : List.copyOf(items);
  }
}
