package dev.rpgengine.core.ability;

import dev.rpgengine.core.item.Bonus;
import java.util.function.ObjIntConsumer;
import lombok.RequiredArgsConstructor;

/** What an {@link Ability.Improve} can raise. */
@RequiredArgsConstructor
public enum Attribute {
  STRENGTH(Bonus.BonusBuilder::strength),
  INTELLIGENCE(Bonus.BonusBuilder::intelligence),
  VITALITY(Bonus.BonusBuilder::vitality),
  SPEED(Bonus.BonusBuilder::speed),
  /** Maximum health. */
  HEALTH(Bonus.BonusBuilder::health),
  /** Maximum resource. */
  RESOURCE(Bonus.BonusBuilder::resource),
  ATTACK(Bonus.BonusBuilder::attack),
  ARMOR(Bonus.BonusBuilder::armor),
  ACCURACY(Bonus.BonusBuilder::accuracy),
  EVASION(Bonus.BonusBuilder::evasion),
  CRIT_CHANCE(Bonus.BonusBuilder::critChance),
  CRIT_BONUS(Bonus.BonusBuilder::critBonus),
  MOVE(Bonus.BonusBuilder::move),
  /** Health gained each turn in battle. */
  REGEN(Bonus.BonusBuilder::regen);

  private final ObjIntConsumer<Bonus.BonusBuilder> setter;

  public Bonus of(int amount) {
    Bonus.BonusBuilder bonus = Bonus.builder();
    setter.accept(bonus, amount);
    return bonus.build();
  }
}
