package dev.rpgengine.core.content;

import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.quest.QuestStep;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.GameMap;
import dev.rpgengine.core.world.Npc;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds quests that nobody could finish. */
final class QuestCheck {

  private final Set<String> groups;
  private final Set<String> characters;
  private final Set<String> items;
  private final Set<String> maps;
  private final Consumer<String> problems;

  QuestCheck(GameContent content, Consumer<String> problems) {
    this.groups =
        content.maps().stream()
            .flatMap(map -> map.enemies().stream())
            .map(EnemyGroup::id)
            .collect(Collectors.toSet());
    this.characters =
        content.maps().stream()
            .flatMap(map -> map.npcs().stream())
            .map(Npc::id)
            .collect(Collectors.toSet());
    this.items = content.items().stream().map(ItemDefinition::id).collect(Collectors.toSet());
    this.maps = content.maps().stream().map(GameMap::id).collect(Collectors.toSet());
    this.problems = problems;
  }

  void quest(QuestDefinition quest) {
    String where = "quest " + quest.id();
    require(quest.title() != null && !quest.title().isBlank(), where + ": has no title");
    require(characters.contains(quest.giver()), where + ": unknown giver " + quest.giver());
    require(!quest.steps().isEmpty(), where + ": has no steps");
    for (int i = 0; i < quest.steps().size(); i++) {
      step(where + " step " + (i + 1), quest.steps().get(i), i == quest.steps().size() - 1);
    }
    require(
        quest.reward().money() >= 0 && quest.reward().experience() >= 0,
        where + ": the reward is negative");
    quest
        .reward()
        .items()
        .forEach(
            (item, count) -> {
              require(items.contains(item), where + ": unknown item " + item);
              require(count > 0, where + ": gives no " + item);
            });
  }

  private void step(String where, QuestStep step, boolean last) {
    require(step.text() != null && !step.text().isBlank(), where + ": has no text");
    long goals =
        Stream.of(step.defeat(), step.switchOn(), step.item()).filter(Objects::nonNull).count();
    require(goals <= 1, where + ": has several goals");
    require(last || goals == 1, where + ": only the last step can be without a goal");
    require(
        step.defeat() == null || groups.contains(step.defeat()),
        where + ": unknown enemy group " + step.defeat());
    require(step.map() == null || maps.contains(step.map()), where + ": unknown map " + step.map());
    if (step.item() != null) {
      require(last, where + ": only the last step can ask for items");
      require(items.contains(step.item()), where + ": unknown item " + step.item());
      require(step.count() > 0, where + ": asks for no " + step.item());
    }
  }

  private void require(boolean valid, String problem) {
    if (!valid) {
      problems.accept(problem);
    }
  }
}
