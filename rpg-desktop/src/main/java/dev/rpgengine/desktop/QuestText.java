package dev.rpgengine.desktop;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.quest.QuestReward;
import dev.rpgengine.core.quest.QuestStatus;
import dev.rpgengine.core.world.QuestLog;
import java.util.ArrayList;
import java.util.List;

/** Says what quests are about. */
final class QuestText {

  private final GameContent content;
  private final ItemText itemText;

  QuestText(GameContent content) {
    this.content = content;
    this.itemText = new ItemText(content);
  }

  static String kind(QuestDefinition quest) {
    return "%s quest, level %d".formatted(quest.main() ? "Main" : "Side", quest.level());
  }

  static String news(QuestLog.Stage stage) {
    String what = stage.status() == QuestStatus.READY ? "Report back: " : "New goal: ";
    return what + stage.quest().title();
  }

  /** One line for each thing the quest brings. */
  List<String> reward(QuestReward reward) {
    List<String> lines = new ArrayList<>();
    if (reward.money() > 0) {
      lines.add(itemText.money(reward.money()));
    }
    if (reward.experience() > 0) {
      lines.add("%,d experience".formatted(reward.experience()));
    }
    content.items().stream()
        .filter(item -> reward.items().containsKey(item.id()))
        .forEach(item -> lines.add(reward.items().get(item.id()) + " x " + item.name()));
    return lines;
  }
}
