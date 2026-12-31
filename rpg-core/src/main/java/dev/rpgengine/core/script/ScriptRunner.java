package dev.rpgengine.core.script;

import dev.rpgengine.core.rules.Stats;
import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.PartyMember;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Runs a script up to the next command that needs the player or the client. Call {@link #next()}
 * for each prompt until it returns empty, and {@link #choose(int)} to answer a choice.
 */
public final class ScriptRunner {

  private final GameState state;
  private final Deque<Command> pending = new ArrayDeque<>();
  private Command.Choice openChoice;

  public ScriptRunner(List<Command> commands, GameState state) {
    this.state = state;
    push(commands);
  }

  public Optional<Command.Prompt> next() {
    if (openChoice != null) {
      throw new IllegalStateException("A choice is still waiting for an answer");
    }
    while (!pending.isEmpty()) {
      switch (pending.pop()) {
        case Command.Prompt prompt -> {
          openChoice = prompt instanceof Command.Choice choice ? choice : null;
          return Optional.of(prompt);
        }
        case Command.SetSwitch set -> state.setSwitch(set.name(), set.on());
        case Command.AddVariable add -> state.addVariable(add.name(), add.amount());
        case Command.Give give -> state.getInventory().add(give.item(), give.count());
        case Command.Pay pay -> state.addMoney(-pay.amount());
        case Command.Heal _ -> state.getParty().forEach(PartyMember::rest);
        case Command.Inn inn -> push(List.of(offer(inn, price(inn, state.getParty()))));
        case Command.Teach teach ->
            state.getParty().stream()
                .filter(
                    member ->
                        teach.hero() == null || teach.hero().equals(member.getDefinition().id()))
                .forEach(member -> member.learn(teach.skill()));
        case Command.Branch branch ->
            push(branch.when().test(state) ? branch.then() : branch.otherwise());
      }
    }
    return Optional.empty();
  }

  public void choose(int option) {
    if (openChoice == null) {
      throw new IllegalStateException("No choice is open");
    }
    List<Command> chosen = openChoice.options().get(option).then();
    openChoice = null;
    push(chosen);
  }

  private void push(List<Command> commands) {
    commands.reversed().forEach(pending::push);
  }

  /** The choice whether to stay, with the price settled. */
  private static Command.Choice offer(Command.Inn inn, int price) {
    Command night =
        Command.Branch.builder()
            .when(Condition.builder().moneyAtLeast(price).build())
            .then(
                Stream.concat(
                        Stream.of(new Command.Pay(price), new Command.Heal()), inn.then().stream())
                    .toList())
            .otherwise(inn.otherwise())
            .build();
    return Command.Choice.builder()
        .text(inn.text().replace("{price}", "%,d".formatted(price)))
        .options(
            List.of(
                Command.Option.builder().text(inn.stay()).then(List.of(night)).build(),
                Command.Option.builder().text(inn.leave()).build()))
        .build();
  }

  private static int price(Command.Inn inn, List<PartyMember> party) {
    int price = inn.base();
    price += inn.perLevel() * party.stream().mapToInt(PartyMember::getLevel).max().orElse(0);
    for (PartyMember member : party) {
      Stats stats = member.stats();
      price += inn.perHealth() * (stats.maxHealth() - member.getHealth());
      price += inn.perResource() * (stats.maxResource() - member.getResource());
    }
    return party.stream().anyMatch(PartyMember::isAiling) ? price + inn.ailment() : price;
  }
}
