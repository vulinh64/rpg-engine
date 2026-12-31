package dev.rpgengine.core.quest;

import java.util.Collections;
import java.util.Map;
import lombok.Builder;

/**
 * @param experience for every hero
 * @param items item id to how many of them
 */
@Builder
public record QuestReward(int money, int experience, Map<String, Integer> items) {

  public static final QuestReward NONE = builder().build();

  public QuestReward {
    items = items == null ? Collections.emptyMap() : Map.copyOf(items);
  }
}
