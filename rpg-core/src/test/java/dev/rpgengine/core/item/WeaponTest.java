package dev.rpgengine.core.item;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.fighter;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.Fixtures;
import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.GameContent;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import dev.rpgengine.core.save.SaveException;
import dev.rpgengine.core.world.Arena;
import dev.rpgengine.core.world.EnemyGroup;
import dev.rpgengine.core.world.Gear;
import dev.rpgengine.core.world.PartyMember;
import dev.rpgengine.core.world.World;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Weapons in one hand, both hands and each hand, shields, and gear that needs a level. */
class WeaponTest {

  private static final StatusDefinition POISON =
      StatusDefinition.builder().id("poison").name("Poison").turns(2).build();
  private static final ItemDefinition SWORD =
      weapon("sword").twoHanded(true).abilities(List.of(improve(Attribute.ATTACK, 4))).build();
  private static final ItemDefinition KNIFE =
      weapon("knife")
          .eitherHand(true)
          .abilities(List.of(improve(Attribute.ATTACK, 2), improve(Attribute.HEALTH, 10)))
          .build();
  private static final ItemDefinition FANG =
      weapon("fang")
          .eitherHand(true)
          .abilities(List.of(improve(Attribute.ATTACK, 6), improve(Attribute.CRIT_CHANCE, 100)))
          .onHit(List.of(Ability.Inflict.builder().status("poison").chance(List.of(40)).build()))
          .build();
  private static final ItemDefinition SHIELD =
      weapon("shield")
          .slot(EquipmentSlot.OFF_HAND)
          .abilities(List.of(improve(Attribute.BLOCK, 20)))
          .build();
  private static final ItemDefinition GREATSWORD =
      weapon("greatsword").level(5).abilities(List.of(improve(Attribute.ATTACK, 30))).build();
  private static final GameContent CONTENT =
      Fixtures.content(List.of("...."), List.of(), List.of()).toBuilder()
          .statuses(List.of(POISON))
          .items(List.of(SWORD, KNIFE, FANG, SHIELD, GREATSWORD))
          .build();

  /** Attack 5*3 + 10 and the weapon's, against defence 7. */
  @Test
  void bothHandsOnASwordAddHalfUnlessTheOtherHoldsAShield() {
    PartyMember hero = wearing(Map.of(EquipmentSlot.WEAPON, SWORD));
    assertEquals(22 * 3 / 2, damage(hero.equipped()));

    PartyMember guarded =
        wearing(Map.of(EquipmentSlot.WEAPON, SWORD, EquipmentSlot.OFF_HAND, SHIELD));
    assertEquals(22, damage(guarded.equipped()));
    assertEquals(20, guarded.equipped().block());
  }

  @Test
  void twoKnivesStrikeOneAfterTheOtherEachWithItsOwnStrength() {
    UnitDefinition both =
        wearing(Map.of(EquipmentSlot.WEAPON, KNIFE, EquipmentSlot.OFF_HAND, FANG)).equipped();
    Combatant hero = fighter(both, Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = foe(unit("foe").build(), Direction.RIGHT);
    Battle battle = battle(UNLUCKY, hero, foe);
    // 75% of 27 - 7 and 50% of 31 - 7.
    assertEquals(15 + 12, battle.basicDamage(hero, foe));
    assertEquals(Map.of("Poison", 40), battle.statusChances(hero, foe));

    List<BattleEvent> events = battle.attack(hero, foe);

    // Only the second knife always hits critically. Without a bonus that adds nothing.
    assertEquals(
        List.of(Type.HIT, Type.DAMAGED, Type.CRITICAL_HIT, Type.DAMAGED),
        events.stream().map(BattleEvent::type).toList());
    assertEquals(65 - 27, foe.getHealth());
  }

  @Test
  void theSecondBlowSparesTheDead() {
    UnitDefinition both =
        wearing(Map.of(EquipmentSlot.WEAPON, KNIFE, EquipmentSlot.OFF_HAND, KNIFE)).equipped();
    Combatant hero = fighter(both, Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe =
        Combatant.builder()
            .id("foe")
            .definition(unit("foe").build())
            .team(Team.ENEMIES)
            .stats(unit("foe").build().growth().at(1, 10))
            .position(GridPos.of(2, 1))
            .facing(Direction.RIGHT)
            .health(3)
            .build();

    List<BattleEvent> events = battle(UNLUCKY, hero, foe).attack(hero, foe);

    assertEquals(1, events.stream().filter(event -> event.type() == Type.HIT).count());
  }

  @ParameterizedTest
  @CsvSource({"RIGHT,HIT,100", "UP,BLOCKED,80", "LEFT,BLOCKED,80"})
  void aShieldStopsAttacksExceptFromBehind(Direction facing, Type expected, int chance) {
    Combatant hero = fighter(unit("hero").accuracy(100).build(), Team.HEROES, 1, 1, Direction.UP);
    Combatant foe = foe(unit("foe").evasion(0).block(20).build(), facing);
    Battle battle = battle(LUCKY, hero, foe);

    assertEquals(chance, battle.hitChance(hero, foe));
    assertEquals(expected, battle.attack(hero, foe).getFirst().type());
  }

  /** 25 attack against 7 defence and 10 armor; strength is 5. */
  @ParameterizedTest
  @CsvSource({"0,8", "60,11", "1000,25"})
  void piercingTakesAShareOfTheStrengthOffTheDefence(int penetration, int expected) {
    Combatant hero =
        fighter(
            unit("hero").penetration(penetration).build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = foe(unit("foe").armor(10).build(), Direction.RIGHT);

    assertEquals(expected, battle(UNLUCKY, hero, foe).basicDamage(hero, foe));
  }

  /** The accuracy is 80 and the evasion 10, which only counts from the front. */
  @ParameterizedTest
  @CsvSource({"0,LEFT,70", "50,LEFT,80", "100,LEFT,90", "100,UP,100"})
  void aSteadyAimOnlyLeavesWhatTheTargetEvades(int steadyAim, Direction facing, int expected) {
    Combatant hero =
        fighter(unit("hero").steadyAim(steadyAim).build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = foe(unit("foe").build(), facing);

    assertEquals(expected, battle(UNLUCKY, hero, foe).hitChance(hero, foe));
  }

  @Test
  void shopsHideGearUntilSomebodyHasTheLevelForIt() {
    World world = World.newGame(CONTENT, UNLUCKY);
    world.getState().getInventory().add("greatsword", 1);
    PartyMember hero = hero(world);
    assertEquals(List.of(SWORD), world.shop(List.of("sword", "greatsword")).stock());
    assertTrue(world.bag().fitting(hero, EquipmentSlot.WEAPON).isEmpty());
    assertThrows(IllegalArgumentException.class, () -> world.bag().equip(GREATSWORD, hero));

    hero.gainExperience(1_000_000, CONTENT.experience());

    assertEquals(List.of(SWORD, GREATSWORD), world.shop(List.of("sword", "greatsword")).stock());
    world.bag().equip(GREATSWORD, hero);
    assertEquals(GREATSWORD, hero.equipment().get(EquipmentSlot.WEAPON));
  }

  @Test
  void theSecondWeaponIsSavedInItsHand() throws SaveException {
    World world = World.newGame(CONTENT, UNLUCKY);
    world.getState().getInventory().add("knife", 2);
    world.bag().equip(KNIFE, hero(world));
    world.bag().equip(KNIFE, hero(world), EquipmentSlot.OFF_HAND);
    assertThrows(
        IllegalArgumentException.class,
        () -> world.bag().equip(SWORD, hero(world), EquipmentSlot.OFF_HAND));

    PartyMember loaded = hero(World.restore(CONTENT, world.save(), UNLUCKY));

    assertEquals(
        Map.of(EquipmentSlot.WEAPON, KNIFE, EquipmentSlot.OFF_HAND, KNIFE), loaded.equipment());
    assertFalse(loaded.equipped().strikes().isEmpty());
    // What isn't about blows counts for the hero as a whole.
    assertEquals(65 + 20, loaded.stats().maxHealth());
  }

  private static PartyMember wearing(Map<EquipmentSlot, ItemDefinition> items) {
    World world = World.newGame(CONTENT, UNLUCKY);
    items.forEach(
        (slot, item) -> {
          world.getState().getInventory().add(item.id(), 1);
          world.bag().equip(item, hero(world), slot);
        });
    return hero(world);
  }

  /** The party's first hero can use both, and starts with nothing. */
  @ParameterizedTest
  @CsvSource({
    "STARTING,4,'','',''", "BOTH_HANDS,4,a,a,''", "BOTH_HANDS,5,b,a,''", "ONE_WEAPON,5,b,'',''",
    "EVERYTHING,5,b,a,c"
  })
  void theArenaHandsOutTheLatestGear(
      Gear gear, int level, String weapon, String other, String cap) {
    List<String> users = List.of("drainer");
    ItemDefinition early = KNIFE.toBuilder().id("a").level(1).users(users).build();
    ItemDefinition late = SWORD.toBuilder().id("b").level(5).users(users).build();
    ItemDefinition armor = weapon("c").slot(EquipmentSlot.HEAD).level(2).build();
    EnemyGroup group =
        EnemyGroup.builder().id("g").pos(GridPos.of(3, 0)).level(1).units(List.of("foe")).build();
    GameContent content =
        Fixtures.content(List.of("........"), List.of(), List.of(group)).toBuilder()
            .items(List.of(early, late, armor))
            .build();

    Arena arena =
        Arena.prepare(
            content,
            Arena.Setup.builder()
                .map("m")
                .partyLevel(level)
                .enemyLevel(1)
                .units(List.of("foe"))
                .gear(gear)
                .build(),
            UNLUCKY);

    Map<EquipmentSlot, ItemDefinition> held = hero(arena.world()).equipment();
    assertEquals(weapon, id(held.get(EquipmentSlot.WEAPON)));
    assertEquals(other, id(held.get(EquipmentSlot.OFF_HAND)));
    assertEquals(cap, id(held.get(EquipmentSlot.HEAD)));
  }

  private static String id(ItemDefinition item) {
    return item == null ? "" : item.id();
  }

  private static PartyMember hero(World world) {
    return world.getState().getParty().getFirst();
  }

  private static int damage(UnitDefinition definition) {
    Combatant hero = fighter(definition, Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = foe(unit("foe").build(), Direction.RIGHT);
    return battle(UNLUCKY, hero, foe).basicDamage(hero, foe);
  }

  private static Combatant foe(UnitDefinition definition, Direction facing) {
    return fighter(definition, Team.ENEMIES, 2, 1, facing);
  }

  private static Battle battle(Dice dice, Combatant... units) {
    return Battle.builder()
        .terrain(_ -> true)
        .units(List.of(units))
        .statuses(Map.of("poison", POISON))
        .dice(dice)
        .build();
  }

  private static ItemDefinition.ItemDefinitionBuilder weapon(String id) {
    return ItemDefinition.builder()
        .id(id)
        .name(id)
        .kind(ItemKind.EQUIPMENT)
        .slot(EquipmentSlot.WEAPON);
  }

  private static Ability improve(Attribute attribute, int amount) {
    return Ability.Improve.builder().attribute(attribute).amount(List.of(amount)).build();
  }
}
