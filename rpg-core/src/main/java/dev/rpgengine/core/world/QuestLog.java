package dev.rpgengine.core.world;

import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.quest.QuestDefinition;
import dev.rpgengine.core.quest.QuestReward;
import dev.rpgengine.core.quest.QuestStatus;
import dev.rpgengine.core.quest.QuestStep;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The party's quests. Only whether one was accepted and finished is kept; how far it has come
 * follows from what the party has done.
 */
@RequiredArgsConstructor
public final class QuestLog {

  /**
   * How far a quest is, to notice when that changes.
   *
   * @param step index of the step to do now
   */
  @Builder
  public record Stage(QuestDefinition quest, int step, QuestStatus status) {}

  private final GameContent content;
  private final GameState state;

  public QuestDefinition definition(String id) {
    return content.quest(id);
  }

  public QuestStatus status(String id) {
    if (state.isOn(StateKey.QUEST_DONE.of(id))) {
      return QuestStatus.DONE;
    }
    if (!state.isOn(StateKey.QUEST_STARTED.of(id))) {
      return QuestStatus.NEW;
    }
    QuestDefinition quest = content.quest(id);
    int step = step(quest);
    boolean last = step == quest.steps().size() - 1;
    return last && (!quest.steps().get(step).hasGoal() || isMet(quest.steps().get(step)))
        ? QuestStatus.READY
        : QuestStatus.ACTIVE;
  }

  /** Index of the first step that is not done, or of the last one. */
  public int step(QuestDefinition quest) {
    int last = quest.steps().size() - 1;
    for (int i = 0; i < last; i++) {
      if (!isMet(quest.steps().get(i))) {
        return i;
      }
    }
    return last;
  }

  /** How many of the items to bring the party has, at most as many as it needs. */
  public int collected(QuestStep step) {
    return Math.min(step.count(), state.getInventory().count(step.item()));
  }

  /** Accepted quests that aren't finished, those of the main story first. */
  public List<Stage> open() {
    return stages()
        .filter(
            stage -> stage.status() == QuestStatus.ACTIVE || stage.status() == QuestStatus.READY)
        .toList();
  }

  public List<Stage> finished() {
    return stages().filter(stage -> stage.status() == QuestStatus.DONE).toList();
  }

  /** Whether the character has a quest to give, or one to take back that is ready. */
  public boolean concerns(Npc npc) {
    return stages()
        .filter(stage -> npc.id().equals(stage.quest().giver()))
        .anyMatch(
            stage -> stage.status() == QuestStatus.NEW || stage.status() == QuestStatus.READY);
  }

  /** The map where the quest goes on, if that is a certain one. */
  public Optional<GameMap> place(Stage stage) {
    QuestStep step = stage.quest().steps().get(stage.step());
    if (stage.status() == QuestStatus.READY) {
      return mapWith(
          map -> map.npcs().stream().anyMatch(npc -> npc.id().equals(stage.quest().giver())));
    }
    if (step.map() != null) {
      return Optional.of(content.map(step.map()));
    }
    return mapWith(
        map -> map.enemies().stream().anyMatch(group -> group.id().equals(step.defeat())));
  }

  public void start(String id) {
    state.setSwitch(StateKey.QUEST_STARTED.of(definition(id).id()), true);
  }

  /**
   * Hands in a quest that is ready: takes the items it asked for and gives the reward.
   *
   * @return the names of the heroes who have reached a new level
   */
  public List<String> finish(String id) {
    if (status(id) != QuestStatus.READY) {
      throw new IllegalStateException("Quest " + id + " is not ready");
    }
    QuestDefinition quest = content.quest(id);
    QuestStep last = quest.steps().getLast();
    if (last.item() != null) {
      for (int i = 0; i < last.count(); i++) {
        state.getInventory().removeOne(last.item());
      }
    }
    state.setSwitch(StateKey.QUEST_DONE.of(id), true);
    QuestReward reward = quest.reward();
    state.addMoney(reward.money());
    reward.items().forEach(state.getInventory()::add);
    return state.getParty().stream()
        .filter(member -> member.gainExperience(reward.experience(), content.experience()) > 0)
        .map(member -> member.getDefinition().name())
        .toList();
  }

  private Optional<GameMap> mapWith(Predicate<GameMap> condition) {
    return content.maps().stream().filter(condition).findFirst();
  }

  private Stream<Stage> stages() {
    return content.quests().stream()
        .sorted(Comparator.comparing(quest -> !quest.main()))
        .map(
            quest ->
                Stage.builder()
                    .quest(quest)
                    .step(step(quest))
                    .status(status(quest.id()))
                    .build());
  }

  private boolean isMet(QuestStep step) {
    if (step.defeat() != null) {
      return state.isOn(StateKey.DEFEATED.of(step.defeat()));
    }
    if (step.switchOn() != null) {
      return state.isOn(step.switchOn());
    }
    return step.item() != null && collected(step) == step.count();
  }
}
