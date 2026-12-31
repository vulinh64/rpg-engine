package dev.rpgengine.core.item;

import dev.rpgengine.core.ability.Ability;
import dev.rpgengine.core.ability.Levels;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import lombok.Builder;

/**
 * An item. The kind decides when its abilities work: when it is used, for good, or while it is worn.
 *
 * @param price what it costs in a shop; 0 if it can't be traded
 * @param slot where equipment is worn
 * @param users ids of the heroes who can wear the equipment; empty for everyone
 * @param level the level a hero needs to wear it; shops don't show it before
 * @param twoHanded whether a weapon does more damage while the other hand is empty
 * @param eitherHand whether a weapon can also be the second one, in the other hand
 * @param onHit what the wearer's basic attacks do besides their usual damage
 */
@Builder(toBuilder = true)
public record ItemDefinition(
    String id,
    String name,
    ItemKind kind,
    int price,
    EquipmentSlot slot,
    List<String> users,
    int level,
    boolean twoHanded,
    boolean eitherHand,
    List<Ability> abilities,
    List<Ability> onHit) {

  /** Items have a single level. */
  private static final int LEVEL = 1;

  public ItemDefinition {
    users = users == null ? Collections.emptyList() : List.copyOf(users);
    abilities = abilities == null ? Collections.emptyList() : List.copyOf(abilities);
    onHit = onHit == null ? Collections.emptyList() : List.copyOf(onHit);
  }

  public boolean fits(String hero) {
    return kind == ItemKind.EQUIPMENT && (users.isEmpty() || users.contains(hero));
  }

  public boolean fits(EquipmentSlot place) {
    return slot == place || (eitherHand && place == EquipmentSlot.OFF_HAND);
  }

  /** Health a consumable gives back at least. */
  public int heal() {
    return only(Ability.Heal.class).stream()
        .mapToInt(heal -> Levels.at(heal.amount(), LEVEL))
        .sum();
  }

  /** Up to how much more health it gives back, at random. */
  public int healExtra() {
    return only(Ability.HealMore.class).stream()
        .mapToInt(heal -> Levels.at(heal.most(), LEVEL))
        .sum();
  }

  /** Whether a consumable ends everything that isn't a buff. */
  public boolean cleanses() {
    return !only(Ability.Cleanse.class).isEmpty();
  }

  /** Ids of the statuses a consumable causes for certain. */
  public List<String> effects() {
    return only(Ability.Inflict.class).stream().map(Ability.Inflict::status).toList();
  }

  /** Resource a consumable gives back. */
  public int restore() {
    return only(Ability.Restore.class).stream()
        .mapToInt(restore -> Levels.at(restore.amount(), LEVEL))
        .sum();
  }

  /** Ids of the statuses a consumable ends. */
  public List<String> cures() {
    return only(Ability.Cure.class).stream().map(Ability.Cure::status).toList();
  }

  /** The spell a battle item sets off. */
  public Optional<Ability.Cast> cast() {
    return only(Ability.Cast.class).stream().findFirst();
  }

  /** What equipment or a boost adds. */
  public Bonus bonus() {
    return Bonus.of(abilities, LEVEL);
  }

  private <T extends Ability> List<T> only(Class<T> type) {
    return abilities.stream().filter(type::isInstance).map(type::cast).toList();
  }
}
