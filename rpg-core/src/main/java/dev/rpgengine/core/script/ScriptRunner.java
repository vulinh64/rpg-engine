package dev.rpgengine.core.script;

import dev.rpgengine.core.world.GameState;
import dev.rpgengine.core.world.PartyMember;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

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
}
