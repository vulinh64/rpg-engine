package dev.rpgengine.core.world;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.item.Loot;
import dev.rpgengine.core.script.Command;
import java.util.List;
import org.junit.jupiter.api.Test;

class ColosseumTest {

  private static final Loot POTION = Loot.builder().item("potion").chance(100).build();
  private static final Command.Colosseum RULES =
      Command.Colosseum.builder()
          .ticket(100)
          .extraPercent(50)
          .mostUnits(2)
          .pos(GridPos.of(1, 0))
          .build();

  @Test
  void aTicketRestoresThePartyAndCostsMoney() {
    World world = world(1);
    world.getState().addMoney(150);
    PartyMember hero = world.getState().getParty().getFirst();
    hero.recover(1, 0);
    Colosseum colosseum = world.colosseum(RULES);

    EnemyGroup group = colosseum.enter(List.of("foe", "foe"), 1);

    assertEquals(50, world.getState().getMoney());
    assertEquals(hero.stats().maxHealth(), hero.getHealth());
    assertFalse(world.canEscape(group));
    // The rest of the money doesn't pay for another one.
    assertFalse(colosseum.canEnter(List.of("foe"), 1));
    assertThrows(IllegalArgumentException.class, () -> colosseum.enter(List.of("foe"), 1));
  }

  @Test
  void opponentsAreNeitherTooManyNorAboveTheParty() {
    World world = world(1);
    world.getState().addMoney(1000);
    Colosseum colosseum = world.colosseum(RULES);

    assertEquals(1, colosseum.highestLevel());
    assertTrue(colosseum.canEnter(List.of("foe", "foe"), 1));
    assertFalse(colosseum.canEnter(List.of(), 1));
    assertFalse(colosseum.canEnter(List.of("foe", "foe", "foe"), 1));
    assertFalse(colosseum.canEnter(List.of("foe"), 2));
  }

  @Test
  void aVictoryBringsHalfAsMuchAgainButNoLoot() {
    World world = world(1);
    world.getState().addMoney(100);
    Colosseum colosseum = world.colosseum(RULES);
    EnemyGroup group = colosseum.enter(List.of("foe"), 1);
    Battle battle = world.startBattle(group);
    Combatant foe = battle.living(Team.ENEMIES).getFirst();
    assertTrue(foe.isRobbed());
    Combatant hero = battle.living(Team.HEROES).getFirst();
    battle.attack(hero, foe);
    assertEquals(Outcome.WON, battle.outcome());

    Rewards rewards = world.finishBattle(battle, group);

    assertEquals(60, rewards.money());
    assertEquals(30, rewards.experience());
    assertEquals(60, colosseum.money(List.of("foe"), 1));
    assertEquals(30, colosseum.experience(List.of("foe"), 1));
    assertEquals(List.of(), rewards.items());
    assertFalse(world.getState().isOn("defeated:colosseum"));
  }

  @Test
  void theGameGoesOnAfterADefeat() {
    World world = world(1000);
    world.getState().addMoney(100);
    EnemyGroup group = world.colosseum(RULES).enter(List.of("foe"), 1);
    Battle battle = world.startBattle(group);
    assertThrows(IllegalStateException.class, () -> world.loseExhibition(battle, group));
    battle.endPhase();
    Combatant foe = battle.living(Team.ENEMIES).getFirst();
    battle.attack(foe, battle.living(Team.HEROES).getFirst());
    assertEquals(Outcome.LOST, battle.outcome());

    world.loseExhibition(battle, group);

    assertEquals(1, world.getState().getParty().getFirst().getHealth());
  }

  /** The keeper stands right where the foe is to appear. */
  @Test
  void theKeeperLeavesTheRingToTheFighters() {
    GameContent empty = world(1).getContent();
    Npc keeper = Npc.builder().id("keeper").name("Keeper").pos(RULES.pos()).build();
    GameMap ring = empty.maps().getFirst().toBuilder().npcs(List.of(keeper)).build();
    World world = World.newGame(empty.toBuilder().maps(List.of(ring)).build(), LUCKY);
    world.getState().addMoney(100);
    EnemyGroup group = world.colosseum(RULES).enter(List.of("foe"), 1);

    Battle battle = world.startBattle(group);

    assertEquals(RULES.pos(), battle.living(Team.ENEMIES).getFirst().getPosition());
    assertEquals(List.of(), world.bystanders(group));
    assertEquals(List.of(keeper), world.npcs());
  }

  /** A lone hero who kills with one hit, and so do foes with enough power. */
  private static World world(int foePower) {
    GameContent plain = Fixtures.content(List.of("........"), List.of(), List.of());
    GameContent content =
        plain.toBuilder()
            .items(
                List.of(
                    ItemDefinition.builder()
                        .id("potion")
                        .name("Potion")
                        .kind(ItemKind.CONSUMABLE)
                        .abilities(List.of(new Ability.Heal(List.of(5))))
                        .build()))
            .start(
                GameContent.Start.builder()
                    .map("m")
                    .pos(GridPos.of(0, 0))
                    .level(1)
                    .party(List.of("hero"))
                    .build())
            .heroes(List.of(unit("hero").weaponPower(1000).build()))
            .monsters(
                List.of(
                    unit("foe")
                        .weaponPower(foePower)
                        .evasion(0)
                        .money(40)
                        .carries(POTION)
                        .drops(List.of(POTION))
                        .build()))
            .build();
    // The foe has nothing to evade with, but the hero's own evasion must not save it.
    return World.newGame(content, percent -> percent != 10 && percent != 12 && LUCKY.chance(percent));
  }
}
