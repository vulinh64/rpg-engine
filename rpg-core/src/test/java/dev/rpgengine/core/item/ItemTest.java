package dev.rpgengine.core.item;

import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Outcome;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.save.SaveGame;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.PartyBag;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.World;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ItemTest {

  private static final ItemDefinition POTION =
      item("potion", ItemKind.CONSUMABLE).heal(20).cures(List.of("burn")).build();
  private static final ItemDefinition BOMB = item("bomb", ItemKind.BATTLE).skill("blast").build();
  private static final ItemDefinition ROOT =
      item("root", ItemKind.BOOST).bonus(Bonus.builder().health(5).build()).build();
  private static final ItemDefinition SWORD =
      item("sword", ItemKind.EQUIPMENT)
          .slot(EquipmentSlot.WEAPON)
          .users(List.of("drainer"))
          .bonus(Bonus.builder().attack(4).build())
          .build();
  private static final ItemDefinition CAP =
      item("cap", ItemKind.EQUIPMENT)
          .slot(EquipmentSlot.HEAD)
          .bonus(
              Bonus.builder().attack(1).health(10).statusResistances(Map.of("burn", 80)).build())
          .build();
  private static final ItemDefinition COAT =
      item("coat", ItemKind.EQUIPMENT)
          .slot(EquipmentSlot.BODY)
          .bonus(Bonus.builder().regen(3).statusResistances(Map.of("burn", 80)).build())
          .build();

  private static final GameContent CONTENT =
      Fixtures.content(
              List.of("........", "........", "........"),
              List.of(),
              List.of(
                  EnemyGroup.builder()
                      .id("g")
                      .pos(GridPos.of(3, 0))
                      .aggroRadius(5)
                      .level(1)
                      .units(List.of("foe"))
                      .build()))
          .toBuilder()
          .items(List.of(POTION, BOMB, ROOT, SWORD, CAP, COAT))
          .statuses(
              List.of(
                  StatusDefinition.builder()
                      .id("burn")
                      .name("Burn")
                      .turns(5)
                      .healthPercentPerTurn(-20)
                      .build()))
          .skills(
              List.of(
                  SkillDefinition.builder()
                      .id("blast")
                      .name("Blast")
                      .target(SkillTarget.ENEMY)
                      .cost(999)
                      .range(4)
                      .damage(Map.of("fire", 500))
                      .statuses(Map.of("burn", 100))
                      .build()))
          .units(
              List.of(
                  unit("drainer").canSteal(true).build(),
                  unit("slayer").build(),
                  unit("foe")
                      .carries(Loot.builder().item("potion").chance(65).build())
                      .drops(List.of(Loot.builder().item("cap").chance(100).build()))
                      .build()))
          .build();

  @Test
  void bonusesOfAllEquipmentAddUp() {
    World world = worldWith(Map.of("sword", 1, "cap", 1, "coat", 1));
    PartyMember hero = hero(world);

    world.bag().equip(SWORD, hero);
    world.bag().equip(CAP, hero);
    world.bag().equip(COAT, hero);

    assertEquals(15, hero.equipped().weaponPower());
    assertEquals(75, hero.stats().maxHealth());
    // More than full resistance has to stay full resistance.
    assertEquals(160, hero.equipped().statusResistances().get("burn"));
    assertTrue(world.bag().items().isEmpty());
  }

  @Test
  void changingEquipmentPutsTheOldPieceBack() {
    World world = worldWith(Map.of("cap", 2));
    PartyMember hero = hero(world);
    PartyBag bag = world.bag();
    bag.equip(CAP, hero);
    hero.recover(75, 0);

    bag.equip(CAP, hero);
    assertEquals(1, bag.count(CAP));
    bag.unequip(hero, EquipmentSlot.HEAD);

    assertEquals(2, bag.count(CAP));
    assertEquals(65, hero.getHealth());
  }

  @Test
  void onlyTheRightHeroCanWearASword() {
    World world = worldWith(Map.of("sword", 1));
    PartyMember other = world.getState().getParty().getLast();
    PartyBag bag = world.bag();

    assertTrue(bag.fitting(other, EquipmentSlot.WEAPON).isEmpty());
    assertThrows(IllegalArgumentException.class, () -> bag.equip(SWORD, other));
    assertEquals(1, bag.count(SWORD));
  }

  @Test
  void consumablesAreNotWastedOnTheHealthy() {
    World world = worldWith(Map.of("potion", 2));
    PartyMember hero = hero(world);
    assertFalse(world.bag().canUse(POTION, hero));
    hero.recover(50, 0);

    world.bag().use(POTION, hero);

    assertEquals(65, hero.getHealth());
    assertEquals(1, world.bag().count(POTION));
  }

  @Test
  void boostsStayForGood() throws SaveException {
    World world = worldWith(Map.of("root", 2));
    world.bag().use(ROOT, hero(world));
    world.bag().use(ROOT, hero(world));

    World loaded = World.restore(CONTENT, world.save(), UNLUCKY);

    assertEquals(75, hero(loaded).stats().maxHealth());
    assertEquals(75, hero(loaded).getHealth());
  }

  @Test
  void savesKeepItemsAndEquipment() throws SaveException {
    World world = worldWith(Map.of("sword", 1, "potion", 3));
    world.bag().equip(SWORD, hero(world));

    World loaded = World.restore(CONTENT, world.save(), UNLUCKY);

    assertEquals(world.save(), loaded.save());
    assertEquals(SWORD, hero(loaded).equipment().get(EquipmentSlot.WEAPON));
    assertEquals(3, loaded.bag().count(POTION));
  }

  @Test
  void refusesSavesWithImpossibleEquipment() {
    SaveGame save = worldWith(Map.of()).save();
    SaveGame.Member cheater =
        SaveGame.Member.builder()
            .unit("slayer")
            .level(1)
            .health(1)
            .equipment(Map.of(EquipmentSlot.WEAPON, "sword"))
            .build();
    SaveGame broken =
        SaveGame.builder()
            .version(save.version())
            .map(save.map())
            .pos(save.pos())
            .facing(save.facing())
            .party(List.of(cheater))
            .build();

    assertThrows(SaveException.class, () -> World.restore(CONTENT, broken, UNLUCKY));
  }

  @Test
  void aPotionHealsAndCuresInBattle() {
    World world = worldWith(Map.of("potion", 1, "bomb", 1));
    hero(world).recover(30, 0);
    Battle battle = world.startBattle(world.enemies().getFirst());
    Combatant hero = battle.living(Team.HEROES).getFirst();

    List<BattleEvent> events = battle.useItem(hero, POTION, hero.getPosition());

    assertEquals(List.of(Type.ITEM_USED, Type.HEALED), events.stream().map(BattleEvent::type).toList());
    assertEquals(50, hero.getHealth());
    assertFalse(hero.canAct());
    assertEquals(0, world.bag().count(POTION));
  }

  @Test
  void aBattleItemNeedsNoResourceAndAWonBattleBringsDrops() {
    World world = worldWith(Map.of("bomb", 1));
    EnemyGroup group = world.enemies().getFirst();
    Battle battle = world.startBattle(group);
    Combatant hero = battle.living(Team.HEROES).getFirst();
    Combatant foe = battle.living(Team.ENEMIES).getFirst();

    battle.useItem(hero, BOMB, foe.getPosition());

    assertEquals(Outcome.WON, battle.outcome());
    assertEquals(List.of("cap"), world.finishBattle(battle, group).items());
    assertEquals(1, world.bag().count(CAP));
  }

  @Test
  void stealingIsBestFromBehindAndWorksOnce() {
    // Dice that only grant certainties: 65 percent from the front, 100 from behind.
    World world = worldWith(Map.of());
    Battle battle = world.startBattle(world.enemies().getFirst());
    Combatant thief = battle.living(Team.HEROES).getFirst();
    Combatant foe = battle.living(Team.ENEMIES).getFirst();
    battle.move(thief, GridPos.of(2, 0));

    assertEquals(65, battle.stealChance(thief, foe));
    assertEquals(Type.STEAL_FAILED, battle.steal(thief, foe).getFirst().type());
    battle.endPhase();
    battle.face(foe, Direction.RIGHT);
    battle.endPhase();
    assertEquals(Type.STOLEN, battle.steal(thief, foe).getFirst().type());
    battle.endPhase();
    battle.endPhase();

    assertEquals(1, world.bag().count(POTION));
    assertFalse(battle.canSteal(thief, foe));
  }

  @Test
  void regenerationHealsEachTurn() {
    World world = worldWith(Map.of("coat", 1));
    world.bag().equip(COAT, hero(world));
    hero(world).recover(30, 0);
    Battle battle = world.startBattle(world.enemies().getFirst());
    battle.endPhase();
    battle.endPhase();

    assertEquals(33, battle.living(Team.HEROES).getFirst().getHealth());
  }

  @Test
  void escapingDoesNotRefillTheEnemysPockets() {
    World world = worldWith(Map.of());
    world.step(Direction.DOWN);
    EnemyGroup group = world.enemies().getFirst();
    Battle battle = world.startBattle(group);
    Combatant thief = battle.living(Team.HEROES).getFirst();
    Combatant foe = battle.living(Team.ENEMIES).getFirst();
    battle.move(thief, GridPos.of(2, 0));
    battle.endPhase();
    battle.face(foe, Direction.RIGHT);
    battle.endPhase();
    battle.steal(thief, foe);

    world.escape(battle, group);

    assertEquals(1, world.bag().count(POTION));
    assertTrue(world.startBattle(group).living(Team.ENEMIES).getFirst().isRobbed());
  }

  private static ItemDefinition.ItemDefinitionBuilder item(String id, ItemKind kind) {
    return ItemDefinition.builder().id(id).name(id).kind(kind);
  }

  private static World worldWith(Map<String, Integer> items) {
    World world = World.newGame(CONTENT, UNLUCKY);
    items.forEach(world.getState().getInventory()::add);
    return world;
  }

  private static PartyMember hero(World world) {
    return world.getState().getParty().getFirst();
  }
}
