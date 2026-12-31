package dev.rpgengine.core.script;

import dev.rpgengine.core.quest.QuestStatus;
import dev.rpgengine.core.world.GameState;
import lombok.Builder;

/**
 * A test on the game state. Parts left null always hold, so an empty condition is always true.
 *
 * @param atLeast lowest value {@code variable} may have
 * @param moneyAtLeast how much money the party has to have
 * @param quest id of a quest that has to be {@code questIs}
 */
@Builder
public record Condition(
    String switchOn,
    String switchOff,
    String variable,
    Integer atLeast,
    Integer moneyAtLeast,
    String quest,
    QuestStatus questIs) {

  public boolean test(GameState state) {
    return (switchOn == null || state.isOn(switchOn))
        && (switchOff == null || !state.isOn(switchOff))
        && (variable == null || atLeast == null || state.variable(variable) >= atLeast)
        && (moneyAtLeast == null || state.getMoney() >= moneyAtLeast)
        && (quest == null || state.getQuests().status(quest) == questIs);
  }
}
