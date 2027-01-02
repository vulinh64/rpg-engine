package dev.rpgengine.core.quest;

import lombok.Builder;

/**
 * One thing to do for a quest. It has at most one goal; a last step without any is to report back.
 *
 * @param text what to do, for the player
 * @param defeat id of an enemy group to beat, also if that was before the quest
 * @param switchOn name of a switch that has to be on
 * @param item id of an item to bring; only in the last step, and handed over at the end
 * @param count how many of the item
 * @param map id of the map where it can be done, if the goal doesn't say; null for anywhere. An
 *     enemy group and whoever takes the quest back are found without it
 */
@Builder
public record QuestStep(
    String text, String defeat, String switchOn, String item, int count, String map) {

  public boolean hasGoal() {
    return defeat != null || switchOn != null || item != null;
  }
}
