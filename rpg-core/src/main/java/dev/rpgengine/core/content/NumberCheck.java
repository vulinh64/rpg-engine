package dev.rpgengine.core.content;

import dev.rpgengine.core.item.Loot;
import dev.rpgengine.core.rules.Growth;
import dev.rpgengine.core.rules.StatCurve;
import dev.rpgengine.core.rules.StatusDefinition;
import dev.rpgengine.core.rules.UnitDefinition;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/** Checks that the numbers of units and statuses are possible. */
@RequiredArgsConstructor
final class NumberCheck {

  private static final int MAX_CURVE = 200;

  private final Consumer<String> problems;

  void status(StatusDefinition status) {
    String where = "status " + status.id();
    percent(where, "endsOnHitPercent", status.endsOnHitPercent());
    between(where, "healthPercentPerTurn", status.healthPercentPerTurn(), -100, 100);
  }

  void unit(UnitDefinition unit) {
    String where = "unit " + unit.id();
    growth(where, unit.growth());
    between(where, "attackRange", unit.attackRange(), 1, Integer.MAX_VALUE);
    notNegative(where, "weaponPower", unit.weaponPower());
    notNegative(where, "armor", unit.armor());
    percent(where, "accuracy", unit.accuracy());
    percent(where, "evasion", unit.evasion());
    percent(where, "critChance", unit.critChance());
    notNegative(where, "critBonus", unit.critBonus());
    percent(where, "regenPercent", unit.regenPercent());
    percent(where, "tramplePercent", unit.tramplePercent());
    notNegative(where, "experience", unit.experience());
    notNegative(where, "slayReward", unit.slayReward());
    notNegative(where, "money", unit.money());
    unit.drops().forEach(loot -> loot(where, loot));
    if (unit.carries() != null) {
      loot(where, unit.carries());
    }
  }

  private void growth(String where, Growth growth) {
    if (growth == null
        || Stream.of(growth.strength(), growth.intelligence(), growth.vitality(), growth.speed())
            .anyMatch(Objects::isNull)) {
      problems.accept(where + ": growth needs all four stats");
      return;
    }
    curve(where, "strength", growth.strength());
    curve(where, "intelligence", growth.intelligence());
    curve(where, "vitality", growth.vitality());
    curve(where, "speed", growth.speed());
    if (growth.health() != null) {
      curve(where, "health", growth.health());
    }
  }

  private void curve(String where, String stat, StatCurve curve) {
    notNegative(where, stat + " start", curve.start());
    notNegative(where, stat + " target", curve.target());
    between(where, stat + " curve", curve.curve(), 0, MAX_CURVE);
  }

  private void loot(String where, Loot loot) {
    between(where, "the chance of " + loot.item(), loot.chance(), 1, 100);
  }

  private void percent(String where, String what, int value) {
    between(where, what, value, 0, 100);
  }

  private void notNegative(String where, String what, int value) {
    if (value < 0) {
      problems.accept("%s: %s can't be negative".formatted(where, what));
    }
  }

  private void between(String where, String what, int value, int least, int most) {
    if (value < least || value > most) {
      problems.accept(
          most == Integer.MAX_VALUE
              ? "%s: %s has to be at least %d".formatted(where, what, least)
              : "%s: %s has to be from %d to %d".formatted(where, what, least, most));
    }
  }
}
