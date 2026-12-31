package dev.rpgengine.core.script;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.rpgengine.core.grid.GridPos;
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
  @JsonSubTypes.Type(value = Command.Teach.class, name = "teach"),
  @JsonSubTypes.Type(value = Command.Shop.class, name = "shop"),
  @JsonSubTypes.Type(value = Command.Colosseum.class, name = "colosseum"),
  @JsonSubTypes.Type(value = Command.Branch.class, name = "if")
})
public sealed interface Command {

  /** A command the client has to show or carry out before the script goes on. */
  sealed interface Prompt extends Command {}

  @Builder
  record Say(String speaker, String text) implements Prompt {}

  @Builder
  record Choice(String text, List<Option> options) implements Prompt {
    public Choice {
      options = options == null ? Collections.emptyList() : List.copyOf(options);
    }
  }

  @Builder
  record Option(String text, List<Command> then) {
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

  /** Puts items into the party's inventory. */
  @Builder
  record Give(String item, int count) implements Command {}

  /** Takes money from the party. Check first that it has enough: money stops at zero. */
  @Builder
  record Pay(int amount) implements Command {}

  /** Restores the health and resource of the whole party. */
  record Heal() implements Command {}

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
