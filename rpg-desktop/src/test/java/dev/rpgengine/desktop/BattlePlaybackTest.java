package dev.rpgengine.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rpgengine.core.battle.Battle;
import dev.rpgengine.core.battle.BattleEvent;
import dev.rpgengine.core.battle.BattleEvent.Type;
import dev.rpgengine.core.battle.Combatant;
import dev.rpgengine.core.battle.Team;
import dev.rpgengine.core.content.ContentLoader;
import dev.rpgengine.core.rules.Dice;
import dev.rpgengine.core.world.Arena;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BattlePlaybackTest {

  private BattlePlayback playback;
  private Combatant hero;
  private Combatant enemy;

  @BeforeEach
  void startBattle() throws IOException {
    try (var json = BattlePlaybackTest.class.getResourceAsStream("/demo/game.json")) {
      Arena.Setup setup =
          Arena.Setup.builder()
              .map("village")
              .partyLevel(1)
              .enemyLevel(1)
              .units(List.of("beast"))
              .build();
      Battle battle =
          Arena.prepare(ContentLoader.load(json), setup, Dice.random()).startBattle();
      hero = battle.living(Team.HEROES).getFirst();
      enemy = battle.living(Team.ENEMIES).getFirst();
      playback = new BattlePlayback(battle, _ -> {});
    }
  }

  @Test
  void aHitShowsOnTheTargetAndPasses() {
    playback.play(List.of(attack(Type.HIT), damage(null)));

    assertEquals(Impact.HIT, playback.figure(enemy).getImpact());
    assertTrue(playback.figure(enemy).isFlashing());
    assertNull(playback.figure(hero).getImpact());
    assertEquals(0, playback.shake());

    playback.update(0.4f);
    assertNull(playback.figure(enemy).getImpact());
  }

  @Test
  void onlyACriticalHitShakesTheScreen() {
    playback.play(List.of(attack(Type.CRITICAL_HIT), damage(null)));

    assertEquals(Impact.CRITICAL, playback.figure(enemy).getImpact());
    assertTrue(playback.shake() > 0);
  }

  @Test
  void skillsLandAsMagic() {
    playback.play(List.of(attack(Type.SKILL_USED), damage(null)));
    playback.update(0.36f);

    assertEquals(Impact.MAGIC, playback.figure(enemy).getImpact());
  }

  @Test
  void damageFromAStatusIsNoHit() {
    playback.play(List.of(damage("Burning")));

    assertNull(playback.figure(enemy).getImpact());
  }

  private BattleEvent attack(Type type) {
    return BattleEvent.builder().type(type).actor(hero.getId()).target(enemy.getId()).build();
  }

  private BattleEvent damage(String status) {
    return BattleEvent.builder()
        .type(Type.DAMAGED)
        .actor(enemy.getId())
        .amount(5)
        .detail(status)
        .build();
  }
}
