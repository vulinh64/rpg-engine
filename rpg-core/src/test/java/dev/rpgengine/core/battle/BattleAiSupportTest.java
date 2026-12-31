package dev.rpgengine.core.battle;

import static dev.rpgengine.core.Fixtures.LUCKY;
import static dev.rpgengine.core.Fixtures.UNLUCKY;
import static dev.rpgengine.core.Fixtures.fighter;
import static dev.rpgengine.core.Fixtures.unit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Element;
import dev.rpgengine.core.grid.AreaShape;
import dev.rpgengine.core.grid.Direction;
import dev.rpgengine.core.grid.Terrain;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.rules.KnownSkill;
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

/** When the computer heals, cures and strengthens its side. */
class BattleAiSupportTest {

  private static final Terrain FIELD =
      pos -> pos.x() >= 0 && pos.y() >= 0 && pos.x() < 20 && pos.y() < 10;
  private static final StatusDefinition STRONG =
      StatusDefinition.builder().id("strong").name("Strong").turns(3).buff(true).build();
  private static final StatusDefinition NULL_FIRE =
      StatusDefinition.builder()
          .id("null-fire")
          .name("Null-fire")
          .turns(3)
          .buff(true)
          .nullifies(Element.FIRE)
          .build();
  private static final StatusDefinition FROZEN =
      StatusDefinition.builder().id("frozen").name("Frozen").turns(2).preventsAction(true).build();
  private static final StatusDefinition STRONGER =
      StatusDefinition.builder()
          .id("stronger")
          .name("Stronger")
          .turns(3)
          .buff(true)
          .prevents(Set.of("strong"))
          .build();
  private static final StatusDefinition ROOTED =
      StatusDefinition.builder().id("rooted").name("Rooted").turns(2).preventsMove(true).build();
  private static final StatusDefinition BLIND =
      StatusDefinition.builder().id("blind").name("Blind").turns(2).build();
  private static final SkillDefinition CHEER = support("cheer", inflict("strong"));
  private static final SkillDefinition WARD = support("ward", inflict("null-fire"));
  private static final SkillDefinition SHAKE_OFF = support("shake-off", new Ability.Cleanse());
  private static final SkillDefinition MEND = support("mend", heal(12));
  private static final SkillDefinition MIST =
      support("mist", heal(10)).toBuilder().shape(AreaShape.BOX).size(List.of(3)).build();
  private static final SkillDefinition FLAME =
      support(
              "flame", Ability.Damage.builder().element(Element.FIRE).amount(List.of(1)).build())
          .toBuilder()
          .target(SkillTarget.ENEMY)
          .build();

  @Test
  void strengthensAnAllyOnceWhenAnOpponentIsClose() {
    Combatant caster = caster(1, "cheer");
    Combatant friend = fighter(unit("friend").build(), Team.HEROES, 3, 1, Direction.RIGHT);
    Combatant foe = foe(5);
    Battle battle = battle(LUCKY, caster, friend, foe);

    new BattleAi(FIELD, LUCKY).takeTurn(battle, caster);

    assertEquals(Set.of(STRONG), friend.statuses().keySet());
    assertTrue(caster.statuses().isEmpty());
    assertFalse(caster.canAct());
  }

  @Test
  void savesItsStrengthWhileOpponentsAreFarAwayOrTheDiceSayNo() {
    Combatant early = caster(1, "cheer");
    new BattleAi(FIELD, LUCKY).takeTurn(battle(LUCKY, early, foe(15)), early);
    assertTrue(early.statuses().isEmpty());

    Combatant unlucky = caster(1, "cheer");
    new BattleAi(FIELD, UNLUCKY).takeTurn(battle(UNLUCKY, unlucky, foe(5)), unlucky);
    assertTrue(unlucky.statuses().isEmpty());

    Combatant already = caster(1, "cheer");
    already.putStatus(STRONG, 1);
    new BattleAi(FIELD, LUCKY).takeTurn(battle(LUCKY, already, foe(5)), already);
    assertEquals(Map.of(STRONG, 1), already.statuses());
  }

  @Test
  void doesNotAddABuffThatABetterOneIncludes() {
    Combatant stronger = caster(1, "cheer");
    stronger.putStatus(STRONGER, 3);

    new BattleAi(FIELD, LUCKY).takeTurn(battle(LUCKY, stronger, foe(5)), stronger);

    assertEquals(Map.of(STRONGER, 3), stronger.statuses());
  }

  @Test
  void wardsOnlyAgainstElementsTheOpponentsHave() {
    Combatant idle = caster(1, "ward");
    new BattleAi(FIELD, LUCKY).takeTurn(battle(LUCKY, idle, foe(5)), idle);
    assertTrue(idle.statuses().isEmpty());

    Combatant warned = caster(1, "ward");
    new BattleAi(FIELD, LUCKY).takeTurn(battle(LUCKY, warned, foe(5, "flame")), warned);
    assertEquals(Set.of(NULL_FIRE), warned.statuses().keySet());
  }

  @Test
  void curesTheHelplessAndThoseWithSeveralAilments() {
    Combatant caster = caster(1, "shake-off");
    Combatant frozen = fighter(unit("a").build(), Team.HEROES, 2, 2, Direction.RIGHT);
    Combatant weary = fighter(unit("b").build(), Team.HEROES, 2, 1, Direction.RIGHT);
    frozen.putStatus(FROZEN, 2);
    weary.putStatus(BLIND, 2);
    Battle battle = battle(UNLUCKY, caster, frozen, weary, foe(12));

    new BattleAi(FIELD, UNLUCKY).takeTurn(battle, caster);
    assertTrue(frozen.statuses().isEmpty());

    Combatant second = caster(1, "shake-off");
    new BattleAi(FIELD, UNLUCKY).takeTurn(battle(UNLUCKY, second, weary, foe(12)), second);
    assertEquals(Set.of(BLIND), weary.statuses().keySet());

    weary.putStatus(ROOTED, 2);
    Combatant third = caster(1, "shake-off");
    new BattleAi(FIELD, UNLUCKY).takeTurn(battle(UNLUCKY, third, weary, foe(12)), third);
    assertTrue(weary.statuses().isEmpty());
  }

  /** Intelligence adds 5 to each heal. */
  @Test
  void healsAnAreaWhenThatHelpsMoreThanOneBigHeal() {
    Combatant caster = caster(1, "mend", "mist");
    Combatant one = hurt("a", 3, 1);
    Combatant other = hurt("b", 3, 2);
    new BattleAi(FIELD, UNLUCKY)
        .takeTurn(battle(UNLUCKY, caster, one, other, foe(12)), caster);
    assertEquals(16, one.getHealth());
    assertEquals(16, other.getHealth());

    Combatant second = caster(1, "mend", "mist");
    Combatant alone = hurt("a", 3, 1);
    new BattleAi(FIELD, UNLUCKY).takeTurn(battle(UNLUCKY, second, alone, foe(12)), second);
    assertEquals(18, alone.getHealth());
  }

  private static Combatant hurt(String id, int x, int y) {
    Combatant ally = fighter(unit(id).build(), Team.HEROES, x, y, Direction.RIGHT);
    ally.changeHealth(1 - ally.getHealth());
    return ally;
  }

  private static Combatant caster(int x, String... skills) {
    return fighter(knowing("caster", skills), Team.HEROES, x, 1, Direction.RIGHT);
  }

  private static Combatant foe(int x, String... skills) {
    return fighter(knowing("foe", skills), Team.ENEMIES, x, 1, Direction.LEFT);
  }

  private static UnitDefinition knowing(String id, String... skills) {
    return unit(id)
        .skills(
            Stream.of(skills)
                .map(skill -> KnownSkill.builder().skill(skill).level(1).build())
                .toList())
        .build();
  }

  private static SkillDefinition support(String id, Ability ability) {
    return SkillDefinition.builder()
        .id(id)
        .name(id)
        .target(SkillTarget.ALLY)
        .range(List.of(4))
        .abilities(List.of(ability))
        .build();
  }

  private static Ability inflict(String status) {
    return Ability.Inflict.builder().status(status).chance(List.of(100)).build();
  }

  private static Ability heal(int amount) {
    return new Ability.Heal(List.of(amount));
  }

  private static Battle battle(Dice dice, Combatant... units) {
    return Battle.builder()
        .terrain(FIELD)
        .units(List.of(units))
        .statuses(
            Stream.of(STRONG, NULL_FIRE, FROZEN, ROOTED, BLIND)
                .collect(Collectors.toMap(StatusDefinition::id, Function.identity())))
        .skills(
            Stream.of(CHEER, WARD, SHAKE_OFF, MEND, MIST, FLAME)
                .collect(Collectors.toMap(SkillDefinition::id, Function.identity())))
        .dice(dice)
        .build();
  }
}
