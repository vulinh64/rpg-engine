package dev.rpgengine.core.quest;

import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * Something the party can do for somebody.
 *
 * @param main whether it belongs to the main story
 * @param level the level it is meant for
 * @param giver id of the character who gives it and takes it back
 * @param steps what to do, one after the other
 */
@Builder(toBuilder = true)
public record QuestDefinition(
    String id,
    String title,
    boolean main,
    int level,
    String giver,
    List<QuestStep> steps,
    QuestReward reward) {

  public QuestDefinition {
    steps = steps == null ? Collections.emptyList() : List.copyOf(steps);
    reward = reward == null ? QuestReward.NONE : reward;
  }
}
