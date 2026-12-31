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
        case Command.Inn inn -> push(List.of(offer(inn, bill(inn, state.getParty()))));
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
  private static Command.Choice offer(Command.Inn inn, List<Charge> bill) {
    int price = bill.stream().mapToInt(Charge::amount).sum();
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
        .bill(bill)
        .build();
  }

  /** Everything the inn asks money for, also what there is none of. */
  private static List<Charge> bill(Command.Inn inn, List<PartyMember> party) {
    int level = party.stream().mapToInt(PartyMember::getLevel).max().orElse(0);
    int health = 0;
    int resource = 0;
    for (PartyMember member : party) {
      Stats stats = member.stats();
      health += stats.maxHealth() - member.getHealth();
      resource += stats.maxResource() - member.getResource();
    }
    int ailing = party.stream().anyMatch(PartyMember::isAiling) ? 1 : 0;
    int freeUntil = level < inn.freeUntil() ? inn.freeUntil() : 0;
    return Stream.of(
            charge(Charge.Kind.NIGHT, 1, inn.base()),
            charge(Charge.Kind.LEVEL, level, inn.perLevel()),
            charge(Charge.Kind.HEALTH, health, inn.perHealth()).toBuilder()
                .freeUntil(freeUntil)
                .build(),
            charge(Charge.Kind.RESOURCE, resource, inn.perResource()).toBuilder()
                .freeUntil(freeUntil)
                .build(),
            charge(Charge.Kind.AILMENT, ailing, inn.ailment()))
        .filter(charge -> charge.each() > 0)
        .toList();
  }

  private static Charge charge(Charge.Kind kind, int count, int each) {
    return Charge.builder().kind(kind).count(count).each(each).build();
  }
}
