package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.SkillPoints;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.script.Command;
import dev.rpgengine.core.script.ScriptRunner;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AilmentTest {

  private static final ItemDefinition ANTIDOTE =
      ItemDefinition.builder()
          .id("antidote")
          .name("Antidote")
          .kind(ItemKind.CONSUMABLE)
          .abilities(List.of(new Ability.Cure("venom")))
          .build();
  private static final ItemDefinition ELIXIR =
      ANTIDOTE.toBuilder().id("elixir").abilities(List.of(new Ability.Cleanse())).build();
  private static final StatusDefinition VENOM = ailment("venom", -10);
  private static final StatusDefinition FOG = ailment("fog", 0);

  @Test
  void hurtsWithEveryStepButNeverKills() {
    World world = world(Map.of());
    PartyMember hero = hero(world);
    hero.leaveBattle(Map.of(VENOM, 1, FOG, 1));
    hero.recover(3, 0);

    world.step(Direction.RIGHT);
    assertEquals(2, hero.getHealth());
    world.step(Direction.RIGHT);
    world.step(Direction.RIGHT);
    assertEquals(1, hero.getHealth());
  }

  @Test
  void lastsThroughSavesAndIntoTheNextBattle() throws SaveException {
    World world = world(Map.of());
    hero(world).leaveBattle(Map.of(VENOM, 1));

    World loaded = World.restore(world.getContent(), world.save(), UNLUCKY);
    assertEquals(Set.of(VENOM), hero(loaded).ailments());

    EnemyGroup group =
        EnemyGroup.builder()
            .id("g")
            .pos(GridPos.of(5, 0))
            .level(1)
            .units(List.of("foe"))
            .build();
    Combatant fighter = loaded.startBattle(group).living(Team.HEROES).getFirst();
    assertEquals(Map.of(VENOM, 4), fighter.statuses());
    // Cured or worn off in the battle, it is over.
    hero(loaded).leaveBattle(Map.of());
    assertFalse(hero(loaded).isAiling());
  }

  @Test
  void itemsCureWhatTheyAreMeantFor() {
    World world = world(Map.of("antidote", 2, "elixir", 1));
    PartyMember hero = hero(world);
    hero.leaveBattle(Map.of(VENOM, 1, FOG, 1));

    world.bag().use(ANTIDOTE, hero);
    assertEquals(Set.of(FOG), hero.ailments());
    assertFalse(world.bag().canUse(ANTIDOTE, hero));

    world.bag().use(ELIXIR, hero);
    assertFalse(hero.isAiling());
  }

  /** The inn charges for an ailment and ends it, and leaves buffs alone. */
  @ParameterizedTest
  @CsvSource({"false,520", "true,20"})
  void anInnChargesForAilmentsOnly(boolean buff, String price) {
    PartyMember hero =
        new PartyMember(Fixtures.unit("hero").build(), 1, Map.of(), 10, SkillPoints.DEFAULT);
    StatusDefinition status =
        StatusDefinition.builder()
            .id("s")
            .name("S")
            .turns(2)
            .buff(buff)
            .outlastsBattle(true)
            .build();
    hero.leaveBattle(Map.of(status, 1));
    GameState guests = new GameState(List.of(hero), "m", GridPos.of(0, 0));
    guests.addMoney(1000);
    Command inn =
        Command.Inn.builder()
            .text("{price}")
            .stay("Stay")
            .leave("Leave")
            .base(20)
            .ailment(500)
            .build();

    ScriptRunner runner = new ScriptRunner(List.of(inn), guests);
    assertEquals(price, ((Command.Choice) runner.next().orElseThrow()).text());
    runner.choose(0);
    runner.next();

    assertFalse(hero.isAiling());
    assertEquals(buff ? status : null, hero.getEffect());
  }

  private static World world(Map<String, Integer> items) {
    GameContent content =
        Fixtures.content(List.of("........"), List.of(), List.of()).toBuilder()
            .items(List.of(ANTIDOTE, ELIXIR))
            .statuses(List.of(VENOM, FOG))
            .heroes(List.of(Fixtures.unit("hero").build()))
            .monsters(List.of(Fixtures.unit("foe").build()))
            .start(
                GameContent.Start.builder()
                    .map("m")
                    .pos(GridPos.of(0, 0))
                    .level(1)
                    .party(List.of("hero"))
                    .items(items)
                    .build())
            .build();
    return World.newGame(content, UNLUCKY);
  }

  private static PartyMember hero(World world) {
    return world.getState().getParty().getFirst();
  }

  private static StatusDefinition ailment(String id, int healthPercent) {
    return StatusDefinition.builder()
        .id(id)
        .name(id)
        .turns(2)
        .mostTurns(4)
        .healthPercentPerTurn(healthPercent)
        .outlastsBattle(true)
        .build();
  }
}
