package dev.rpgengine.core.script;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.quest.QuestDefinition;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/** One step of an event script. The JSON field {@code do} selects the type. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "do")
@JsonSubTypes({
  @JsonSubTypes.Type(value = Command.Say.class, name = "say"),
  @JsonSubTypes.Type(value = Command.Choice.class, name = "choice"),
  @JsonSubTypes.Type(value = Command.Warp.class, name = "warp"),
  @JsonSubTypes.Type(value = Command.SetSwitch.class, name = "switch"),
  @JsonSubTypes.Type(value = Command.AddVariable.class, name = "add"),
  @JsonSubTypes.Type(value = Command.Give.class, name = "give"),
  @JsonSubTypes.Type(value = Command.Pay.class, name = "pay"),
  @JsonSubTypes.Type(value = Command.Heal.class, name = "heal"),
  @JsonSubTypes.Type(value = Command.Inn.class, name = "inn"),
  @JsonSubTypes.Type(value = Command.Teach.class, name = "teach"),
  @JsonSubTypes.Type(value = Command.Shop.class, name = "shop"),
  @JsonSubTypes.Type(value = Command.Colosseum.class, name = "colosseum"),
  @JsonSubTypes.Type(value = Command.QuestOffer.class, name = "quest-offer"),
  @JsonSubTypes.Type(value = Command.QuestStart.class, name = "quest-start"),
  @JsonSubTypes.Type(value = Command.QuestFinish.class, name = "quest-finish"),
  @JsonSubTypes.Type(value = Command.Branch.class, name = "if")
})
public sealed interface Command {

  /** A command the client has to show or carry out before the script goes on. */
  sealed interface Prompt extends Command {}

  @Builder
  record Say(String speaker, String text) implements Prompt {}

  /**
   * Lets the player pick an answer.
   *
   * @param bill what the first answer costs in detail; only inns have one
   * @param quest what the first answer accepts; only quest offers have one
   */
  @Builder(toBuilder = true)
  record Choice(
      String text,
      List<Option> options,
      @JsonIgnore List<Charge> bill,
      @JsonIgnore QuestDefinition quest)
      implements Prompt {
    public Choice {
      options = options == null ? Collections.emptyList() : List.copyOf(options);
      bill = bill == null ? Collections.emptyList() : List.copyOf(bill);
    }
  }

  /**
   * @param when the answer is only there while this holds; null means always
   */
  @Builder
  record Option(Condition when, String text, List<Command> then) {
    public Option {
      then = then == null ? Collections.emptyList() : List.copyOf(then);
    }
  }

  @Builder
  record Warp(String map, GridPos pos) implements Prompt {}

  /**
   * Lets the party trade. The script goes on when it is done.
   *
   * @param stock ids of the items for sale
   */
  @Builder
  record Shop(List<String> stock) implements Prompt {
    public Shop {
      stock = stock == null ? Collections.emptyList() : List.copyOf(stock);
    }
  }

  @Builder
  record SetSwitch(String name, boolean on) implements Command {}

  /**
   * Lets the party pick opponents and fight them on this map.
   *
   * @param ticket what each fight costs
   * @param extraPercent added to the experience and the money of a victory
   * @param mostUnits how many opponents there can be at once
   * @param pos where they stand
   */
  @Builder
  record Colosseum(int ticket, int extraPercent, int mostUnits, GridPos pos) implements Prompt {}

  @Builder
  record AddVariable(String name, int amount) implements Command {}

  /**
   * Asks whether the party accepts a quest, and shows what it is about.
   *
   * @param accept the answer that accepts it
   * @param decline the answer that doesn't
   * @param then what happens after accepting
   * @param otherwise what happens after declining
   */
  @Builder
  record QuestOffer(
      String quest,
      String text,
      String accept,
      String decline,
      List<Command> then,
      List<Command> otherwise)
      implements Command {
    public QuestOffer {
      then = then == null ? Collections.emptyList() : List.copyOf(then);
      otherwise = otherwise == null ? Collections.emptyList() : List.copyOf(otherwise);
    }
  }

  /** Hands in a quest and tells what it brought. Does nothing unless the quest is ready. */
  @Builder
  record QuestFinish(String quest) implements Command {}

  /** Accepts a quest without asking. */
  @Builder
  record QuestStart(String quest) implements Command {}

  /**
   * Tells what a finished quest has brought. Comes from {@link QuestFinish}, never from a file.
   *
   * @param levelUps names of the heroes who have reached a new level
   */
  @Builder
  record QuestDone(QuestDefinition quest, List<String> levelUps) implements Prompt {
    public QuestDone {
      levelUps = levelUps == null ? Collections.emptyList() : List.copyOf(levelUps);
    }
  }

  /** Puts items into the party's inventory. */
  @Builder
  record Give(String item, int count) implements Command {}

  /** Takes money from the party. Check first that it has enough: money stops at zero. */
  @Builder
  record Pay(int amount) implements Command {}

  /** Restores the health and resource of the whole party. */
  record Heal() implements Command {}

  /**
   * Offers the party a night that restores everyone, for a price that depends on their condition.
   *
   * @param text the offer, with {@code {price}} where the price goes
   * @param stay the answer that takes the offer
   * @param leave the answer that doesn't
   * @param base what a night costs at least
   * @param perLevel added for each level of the highest hero
   * @param perHealth added for each point of health the party is missing
   * @param perResource added for each point of resource the party is missing
   * @param freeUntil the level of the highest hero from which on missing health and resource cost
   *     anything; 0 for always
   * @param ailment added once if anyone has a status that isn't a buff
   * @param then what happens after the night
   * @param otherwise what happens if the party can't pay
   */
  @Builder
  record Inn(
      String text,
      String stay,
      String leave,
      int base,
      int perLevel,
      int perHealth,
      int perResource,
      int freeUntil,
      int ailment,
      List<Command> then,
      List<Command> otherwise)
      implements Command {
    public Inn {
      then = then == null ? Collections.emptyList() : List.copyOf(then);
      otherwise = otherwise == null ? Collections.emptyList() : List.copyOf(otherwise);
    }
  }

  /**
   * Teaches a skill for free, also one that skill points can't buy.
   *
   * @param hero id of the hero who learns it, or null for the whole party
   */
  @Builder
  record Teach(String skill, String hero) implements Command {}

  @Builder
  record Branch(Condition when, List<Command> then, List<Command> otherwise) implements Command {
    public Branch {
      then = then == null ? Collections.emptyList() : List.copyOf(then);
      otherwise = otherwise == null ? Collections.emptyList() : List.copyOf(otherwise);
    }
  }
}
