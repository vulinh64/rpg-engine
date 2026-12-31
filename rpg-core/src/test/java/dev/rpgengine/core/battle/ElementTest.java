package dev.rpgengine.core.battle;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.fighter;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Attribute;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.GridPos;
import dev.rpgengine.core.grid.Terrain;
import dev.rpgengine.core.item.Inventory;
import dev.rpgengine.core.item.ItemDefinition;
import dev.rpgengine.core.item.ItemKind;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.KnownSkill;
import dev.rpgengine.core.rules.Skill;
import dev.rpgengine.core.rules.SkillDefinition;
import dev.rpgengine.core.rules.SkillTarget;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Elements, status effects and buffs. */
class ElementTest {

  private static final Terrain FIELD =
      pos -> pos.x() >= 0 && pos.y() >= 0 && pos.x() < 10 && pos.y() < 10;
  private static final StatusDefinition BLAZING =
      StatusDefinition.builder().id("blazing").name("Blazing").turns(3).healthPercentPerTurn(-10).build();
  private static final StatusDefinition FROZEN =
      StatusDefinition.builder()
          .id("frozen")
          .name("Frozen")
          .turns(1)
          .healthPercentPerTurn(-10)
          .preventsAction(true)
          .build();
  private static final StatusDefinition BLIND =
      StatusDefinition.builder().id("blind").name("Blind").turns(2).missesUnlessBehind(true).build();
  private static final StatusDefinition SILENCED =
      StatusDefinition.builder().id("silenced").name("Silenced").turns(2).preventsCasting(true).build();
  private static final StatusDefinition ENFEEBLED =
      StatusDefinition.builder()
          .id("enfeebled")
          .name("Enfeeble")
          .turns(1)
          .abilities(List.of(improve(Attribute.STRENGTH, -2), improve(Attribute.VITALITY, -4)))
          .build();
  private static final StatusDefinition ENLIGHTENED =
      StatusDefinition.builder()
          .id("enlightened")
          .name("Enlightened")
          .turns(1)
          .abilities(List.of(improve(Attribute.INTELLIGENCE, 6)))
          .build();
  private static final StatusDefinition BRITTLE =
      StatusDefinition.builder()
          .id("brittle")
          .name("Brittle")
          .turns(3)
          .levels(3)
          .abilities(
              List.of(
                  Ability.Improve.builder()
                      .attribute(Attribute.STRENGTH)
                      .amount(List.of(-1, -2, -4))
                      .build()))
          .build();
  private static final StatusDefinition NULL_FIRE =
      StatusDefinition.builder()
          .id("null-fire")
          .name("Null-fire")
          .buff(true)
          .turns(3)
          .nullifies(Element.FIRE)
          .prevents(Set.of("blazing"))
          .build();
  private static final SkillDefinition FIREBALL =
      SkillDefinition.builder()
          .id("fireball")
          .name("Fireball")
          .target(SkillTarget.ENEMY)
          .range(List.of(9))
          .abilities(
              List.of(
                  Ability.Damage.builder().element(Element.FIRE).amount(List.of(10)).build(),
                  Ability.Inflict.builder().status("blazing").chance(List.of(100)).build()))
          .build();
  private static final ItemDefinition FLASK =
      ItemDefinition.builder()
          .id("flask")
          .name("Flask")
          .kind(ItemKind.BATTLE)
          .abilities(List.of(Ability.Cast.builder().skill("fireball").build()))
          .build();

  @ParameterizedTest
  @CsvSource({
    // 40 damage against a resistance of 10 to every element but LIFE.
    "FIRE,'',30",
    "FIRE,FIRE,50",
    "FIRE,ICE,30",
    "OMNI,'',30",
    "OMNI,ICE,50",
    "LIFE,HOLY,40"
  })
  void aWeaknessAddsHalfOfTheUnreducedDamage(Element element, String weakness, int expected) {
    Set<Element> weaknesses = weakness.isEmpty() ? Set.of() : Set.of(Element.valueOf(weakness));
    Map<Element, Integer> resistances =
        Stream.of(Element.values()).collect(Collectors.toMap(Function.identity(), _ -> 10));
    Combatant foe = foe(unit("foe").weaknesses(weaknesses).resistances(resistances));

    assertEquals(expected, damage(element, foe));
  }

  @Test
  void lifeDoesNothingToBlankUnits() {
    Combatant foe = foe(unit("foe").blank(true));

    assertEquals(0, damage(Element.LIFE, foe));
    assertEquals(40, damage(Element.FIRE, foe));
  }

  @Test
  void intelligenceStrengthensSpellsButNotItems() {
    Combatant hero = hero();
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero, foe);

    assertEquals(10 + 5, battle.skillDamage(battle.skillsOf(hero).getFirst(), foe));
    hero.putStatus(ENLIGHTENED, 1);
    assertEquals(10 + 5 + 6, battle.skillDamage(battle.skillsOf(hero).getFirst(), foe));
    assertEquals(10, battle.skillDamage(battle.skillOf(FLASK), foe));
  }

  @Test
  void aNullBuffStopsTheDamageAndTheStatusOfItsElement() {
    Combatant hero = hero();
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero, foe);
    foe.putStatus(NULL_FIRE, 3);
    Skill fireball = battle.skillsOf(hero).getFirst();
    assertEquals(Map.of("Blazing", 0), battle.statusChances(fireball, foe));

    battle.cast(hero, fireball, foe.getPosition());

    assertEquals(65, foe.getHealth());
    assertEquals(Set.of(NULL_FIRE), foe.statuses().keySet());
    assertEquals(40, damage(Element.ICE, foe));
  }

  @Test
  void aNullBuffEndsTheStatusItPrevents() {
    SkillDefinition ward =
        SkillDefinition.builder()
            .id("fireball")
            .name("Ward")
            .target(SkillTarget.SELF)
            .abilities(
                List.of(Ability.Inflict.builder().status("null-fire").chance(List.of(100)).build()))
            .build();
    Combatant hero = hero();
    Battle battle = battle(UNLUCKY, hero, foe(unit("foe")));
    hero.putStatus(BLAZING, 3);

    battle.cast(hero, ward.at(1), hero.getPosition());

    assertEquals(Set.of(NULL_FIRE), hero.statuses().keySet());
  }

  @ParameterizedTest
  @CsvSource({"RIGHT,100,HIT", "UP,0,MISSED", "LEFT,0,MISSED"})
  void aBlindUnitOnlyHitsFromBehind(Direction targetFacing, int chance, Type expected) {
    Combatant hero = hero();
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 2, 1, targetFacing);
    Battle battle = battle(LUCKY, hero, foe);
    hero.putStatus(BLIND, 2);

    assertEquals(chance, battle.hitChance(hero, foe));
    assertEquals(expected, battle.attack(hero, foe).getFirst().type());
  }

  @Test
  void aFrozenUnitLosesItsTurnAndSomeHealth() {
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero(), foe);
    foe.putStatus(FROZEN, 1);

    battle.endPhase();

    assertFalse(foe.canAct());
    assertFalse(foe.canMove());
    assertEquals(65 - 6, foe.getHealth());
  }

  @Test
  void enfeebleLowersStatsUntilItEnds() {
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero(), foe);
    int attack = foe.getStats().attack();
    int defence = foe.getStats().defence();
    foe.putStatus(ENFEEBLED, 1);

    assertEquals(attack - 2 * 3, foe.getStats().attack());
    assertEquals(defence - 2, foe.getStats().defence());
    assertEquals(65, foe.getMaxHealth());
    for (int i = 0; i < 4; i++) {
      battle.endPhase();
    }

    assertTrue(foe.statuses().isEmpty());
    assertEquals(attack, foe.getStats().attack());
  }

  @Test
  void aSilencedUnitCanStillUseItems() {
    Combatant hero = hero();
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero, foe);
    hero.putStatus(SILENCED, 2);
    Skill fireball = battle.skillsOf(hero).getFirst();
    GridPos aim = foe.getPosition();

    assertThrows(IllegalArgumentException.class, () -> battle.cast(hero, fireball, aim));
    battle.useItem(hero, FLASK, aim);

    assertEquals(65 - 10, foe.getHealth());
  }

  @Test
  void aStrongerStatusReplacesTheWeakerOne() {
    Combatant hero = hero();
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero, foe);
    SkillDefinition chill =
        spell(
            Ability.Inflict.builder()
                .status("brittle")
                .chance(List.of(100))
                .strength(List.of(1, 3))
                .build());
    int strength = foe.getStats().strength();

    battle.cast(hero, chill.at(1), foe.getPosition());
    assertEquals(strength - 1, foe.getStats().strength());
    battle.endPhase();
    battle.endPhase();
    battle.cast(hero, chill.toBuilder().levels(2).build().at(2).toBuilder().level(1).build(),
        foe.getPosition());

    assertEquals(1, foe.statuses().size());
    assertEquals(strength - 4, foe.getStats().strength());
  }

  @Test
  void dispellingEndsBuffsOnly() {
    Combatant hero = hero();
    Combatant foe = foe(unit("foe"));
    Battle battle = battle(UNLUCKY, hero, foe);
    foe.putStatus(NULL_FIRE, 3);
    foe.putStatus(SILENCED, 3);

    battle.cast(hero, spell(new Ability.Dispel()).at(1), foe.getPosition());

    assertEquals(Set.of(SILENCED), foe.statuses().keySet());
  }

  @ParameterizedTest
  @CsvSource({"false,false,10,0", "true,false,0,65", "false,true,0,65"})
  void deathSparesBlankAndDeathlessUnits(
      boolean blank, boolean deathless, int chance, int healthLeft) {
    Combatant hero = hero();
    Combatant foe = foe(unit("foe").blank(blank).deathless(deathless));
    Battle battle = battle(LUCKY, hero, foe);
    Skill death = spell(new Ability.Kill(List.of(10))).at(1);
    assertEquals(chance, battle.deathChance(death, foe));

    battle.cast(hero, death, foe.getPosition());

    assertEquals(healthLeft, foe.getHealth());
    assertEquals(healthLeft == 0 ? Outcome.WON : Outcome.ONGOING, battle.outcome());
  }

  @Test
  void aChanceOfZeroLeavesTheStatusOutAtThatLevel() {
    SkillDefinition curse =
        spell(Ability.Inflict.builder().status("blind").chance(List.of(0, 20)).build())
            .toBuilder()
            .levels(2)
            .build();

    assertEquals(Map.of(), curse.at(1).statuses());
    assertEquals(Map.of("blind", 20), curse.at(2).statuses());
  }

  private static SkillDefinition spell(Ability ability) {
    return FIREBALL.toBuilder().abilities(List.of(ability)).build();
  }

  @ParameterizedTest
  @CsvSource({"false,65,25", "false,20,24", "true,65,20"})
  void leechingHealsByAShareOfTheHealthLost(boolean blank, int foeHealth, int expected) {
    KnownSkill known = KnownSkill.builder().skill("fireball").level(1).build();
    Combatant hero =
        Combatant.builder()
            .id("hero")
            .definition(unit("hero").skills(List.of(known)).build())
            .team(Team.HEROES)
            .stats(foe(unit("foe")).getStats())
            .position(GridPos.of(1, 1))
            .facing(Direction.RIGHT)
            .health(20)
            .build();
    Combatant foe = foe(unit("foe").blank(blank));
    foe.changeHealth(foeHealth - 65);
    SkillDefinition leech =
        FIREBALL.toBuilder()
            .abilities(
                List.of(
                    Ability.Damage.builder().element(Element.FIRE).amount(List.of(25)).build(),
                    new Ability.Leech(List.of(20))))
            .build();

    battle(UNLUCKY, hero, foe).cast(hero, leech.at(1), foe.getPosition());

    assertEquals(expected, hero.getHealth());
  }

  private static int damage(Element element, Combatant target) {
    Skill skill = Skill.builder().damage(Map.of(element, 40)).build();
    return battle(UNLUCKY, hero(), target).skillDamage(skill, target);
  }

  @Test
  void theComputerStepsCloserToHitWithASpellAroundItself() {
    SkillDefinition circle =
        FIREBALL.toBuilder().range(List.of(0)).shape(AreaShape.BOX).size(List.of(3)).build();
    KnownSkill known = KnownSkill.builder().skill("fireball").level(1).build();
    Combatant caster =
        fighter(
            unit("caster").skills(List.of(known)).build(), Team.HEROES, 1, 1, Direction.RIGHT);
    Combatant foe = fighter(unit("foe").build(), Team.ENEMIES, 4, 1, Direction.LEFT);
    Battle battle =
        Battle.builder()
            .terrain(FIELD)
            .units(List.of(caster, foe))
            .statuses(Map.of("blazing", BLAZING))
            .skills(Map.of("fireball", circle))
            .dice(LUCKY)
            .build();

    new BattleAi(FIELD, LUCKY).takeTurn(battle, caster);

    assertTrue(circle.at(1).area(caster.getPosition(), caster.getPosition()).contains(foe.getPosition()));
    assertEquals(65 - 15, foe.getHealth());
    assertEquals(Set.of(BLAZING), foe.statuses().keySet());
  }

  private static Combatant hero() {
    KnownSkill fireball = KnownSkill.builder().skill("fireball").level(1).build();
    return fighter(
        unit("hero").skills(List.of(fireball)).build(), Team.HEROES, 1, 1, Direction.RIGHT);
  }

  private static Combatant foe(UnitDefinition.UnitDefinitionBuilder definition) {
    return fighter(definition.build(), Team.ENEMIES, 2, 1, Direction.LEFT);
  }

  private static Ability improve(Attribute attribute, int amount) {
    return Ability.Improve.builder().attribute(attribute).amount(List.of(amount)).build();
  }

  private static Battle battle(Dice dice, Combatant... units) {
    Inventory inventory = new Inventory();
    inventory.add("flask", 1);
    return Battle.builder()
        .terrain(FIELD)
        .units(List.of(units))
        .statuses(
            Stream.of(
                    BLAZING, FROZEN, BLIND, SILENCED, ENFEEBLED, ENLIGHTENED, NULL_FIRE, BRITTLE)
                .collect(Collectors.toMap(StatusDefinition::id, Function.identity())))
        .skills(Map.of("fireball", FIREBALL))
        .items(Map.of("flask", FLASK))
        .inventory(inventory)
        .dice(dice)
        .build();
  }
}
