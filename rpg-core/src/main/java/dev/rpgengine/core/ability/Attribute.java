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
  /** Like evasion, but against attacks from the side as well. */
  ELUSION(Bonus.BonusBuilder::elusion),
  CRIT_CHANCE(Bonus.BonusBuilder::critChance),
  /** Extra damage of a critical hit, in percent of the attack before the target's defence. */
  CRIT_BONUS(Bonus.BonusBuilder::critBonus),
  MOVE(Bonus.BonusBuilder::move),
  /** Health gained each turn in battle, and for a while of walking. */
  REGEN(Bonus.BonusBuilder::regen),
  /** How much more damage spells do, in percent, before the target's resistance. */
  SPELL_DAMAGE(Bonus.BonusBuilder::spellDamage),
  /** How much less spells cost, in percent. */
  SPELL_SAVING(Bonus.BonusBuilder::spellSaving),
  /** Percent chance to stop a basic attack from the front or the side. */
  BLOCK(Bonus.BonusBuilder::block),
  /** Taken off the defence of whom one hits, in percent of one's own strength. */
  PENETRATION(Bonus.BonusBuilder::penetration),
  /** Percent of the attacks that would miss which don't; they can still be evaded. */
  STEADY_AIM(Bonus.BonusBuilder::steadyAim),
  /** Up to this much more health with each regeneration, at random. */
  REGEN_RANDOM(Bonus.BonusBuilder::regenExtra);

  private final ObjIntConsumer<Bonus.BonusBuilder> setter;

  public Bonus of(int amount) {
    Bonus.BonusBuilder bonus = Bonus.builder();
    setter.accept(bonus, amount);
    return bonus.build();
  }
}
