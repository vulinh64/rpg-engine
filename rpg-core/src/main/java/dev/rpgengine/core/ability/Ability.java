package dev.rpgengine.core.ability;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.Collections;
import java.util.List;
import lombok.Builder;

/**
 * One thing a spell or an item does. The JSON field {@code type} selects which. Lists hold one value
 * per level, see {@link Levels}; a single number is the same at every level.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
  @JsonSubTypes.Type(value = Ability.Damage.class, name = "DAMAGE"),
  @JsonSubTypes.Type(value = Ability.Heal.class, name = "HEAL"),
  @JsonSubTypes.Type(value = Ability.Restore.class, name = "RESTORE"),
  @JsonSubTypes.Type(value = Ability.Inflict.class, name = "STATUS"),
  @JsonSubTypes.Type(value = Ability.Cure.class, name = "CURE"),
  @JsonSubTypes.Type(value = Ability.Cleanse.class, name = "CURE_ALL"),
  @JsonSubTypes.Type(value = Ability.Drain.class, name = "DRAIN"),
  @JsonSubTypes.Type(value = Ability.Leech.class, name = "LEECH"),
  @JsonSubTypes.Type(value = Ability.Dispel.class, name = "DISPEL"),
  @JsonSubTypes.Type(value = Ability.Kill.class, name = "DEATH"),
  @JsonSubTypes.Type(value = Ability.Cast.class, name = "CAST"),
  @JsonSubTypes.Type(value = Ability.Improve.class, name = "BONUS"),
  @JsonSubTypes.Type(value = Ability.Resist.class, name = "RESISTANCE"),
  @JsonSubTypes.Type(value = Ability.ResistStatus.class, name = "STATUS_RESISTANCE"),
  @JsonSubTypes.Type(value = Ability.Relieve.class, name = "STATUS_RELIEF"),
  @JsonSubTypes.Type(value = Ability.Shorten.class, name = "STATUS_TURNS"),
  @JsonSubTypes.Type(value = Ability.Expose.class, name = "WEAKNESS"),
  @JsonSubTypes.Type(value = Ability.HealMore.class, name = "HEAL_RANDOM")
})
public sealed interface Ability {

  /** Flat damage of one element. */
  @Builder
  record Damage(Element element, List<Integer> amount) implements Ability {
    public Damage {
      amount = amount == null ? Collections.emptyList() : List.copyOf(amount);
    }
  }

  /** Gives back health. */
  record Heal(List<Integer> amount) implements Ability {
    public Heal {
      amount = amount == null ? Collections.emptyList() : List.copyOf(amount);
    }
  }

  /** Gives back resource. */
  record Restore(List<Integer> amount) implements Ability {
    public Restore {
      amount = amount == null ? Collections.emptyList() : List.copyOf(amount);
    }
  }

  /**
   * Causes a status with a percent chance.
   *
   * @param chance 0 at levels that don't cause it yet
   * @param strength which level of the status; the first if empty
   */
  @Builder(toBuilder = true)
  record Inflict(String status, List<Integer> chance, List<Integer> strength) implements Ability {
    public Inflict {
      chance = chance == null ? Collections.emptyList() : List.copyOf(chance);
      strength = strength == null ? Collections.emptyList() : List.copyOf(strength);
    }
  }

  /** Ends a status. */
  record Cure(String status) implements Ability {}

  /** Gives back a random amount of health up to this, on top of {@link Heal}. */
  record HealMore(List<Integer> most) implements Ability {
    public HealMore {
      most = most == null ? Collections.emptyList() : List.copyOf(most);
    }
  }

  /** Ends all statuses that aren't buffs. */
  record Cleanse() implements Ability {}

  /** Makes weak to an element meanwhile. */
  record Expose(Element element) implements Ability {}

  /** Heals the caster by a share of the damage dealt, except from blank targets. */
  record Leech(List<Integer> percent) implements Ability {
    public Leech {
      percent = percent == null ? Collections.emptyList() : List.copyOf(percent);
    }
  }

  /** Ends all buffs. */
  record Dispel() implements Ability {}

  /** Kills at once with a percent chance, except blank and deathless units. */
  record Kill(List<Integer> chance) implements Ability {
    public Kill {
      chance = chance == null ? Collections.emptyList() : List.copyOf(chance);
    }
  }

  /** Turns a share of the damage dealt into resource, except from blank targets. */
  record Drain(List<Integer> percent) implements Ability {
    public Drain {
      percent = percent == null ? Collections.emptyList() : List.copyOf(percent);
    }
  }

  /** Sets off a spell for free, at a fixed level. */
  @Builder
  record Cast(String skill, int level) implements Ability {
    public Cast {
      level = Math.max(1, level);
    }
  }

  /** Raises an attribute: while worn, or for good. */
  @Builder
  record Improve(Attribute attribute, List<Integer> amount) implements Ability {
    public Improve {
      amount = amount == null ? Collections.emptyList() : List.copyOf(amount);
    }
  }

  /** Takes a flat amount off all damage of one element. */
  @Builder
  record Resist(Element element, List<Integer> amount) implements Ability {
    public Resist {
      amount = amount == null ? Collections.emptyList() : List.copyOf(amount);
    }
  }

  /** Blocks a status with a percent chance. */
  @Builder
  record ResistStatus(String status, List<Integer> chance) implements Ability {
    public ResistStatus {
      chance = chance == null ? Collections.emptyList() : List.copyOf(chance);
    }
  }

  /** Takes a flat amount off the health a status costs each turn. */
  @Builder
  record Relieve(String status, List<Integer> amount) implements Ability {
    public Relieve {
      amount = amount == null ? Collections.emptyList() : List.copyOf(amount);
    }
  }

  /** Makes a status end some turns earlier. It always lasts at least one. */
  @Builder
  record Shorten(String status, List<Integer> turns) implements Ability {
    public Shorten {
      turns = turns == null ? Collections.emptyList() : List.copyOf(turns);
    }
  }
}
