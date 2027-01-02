package dev.rpgengine.core.world;

import lombok.RequiredArgsConstructor;

/**
 * The switches the engine keeps for itself among those of the scripts. Saves and scripts contain
 * the prefixes, so they can't change.
 */
@RequiredArgsConstructor
enum StateKey {
  /** An enemy group was beaten at least once. Scripts ask for this one. */
  DEFEATED("defeated:"),
  /** An enemy group is off the map until it comes back. */
  GONE("gone:"),
  /** An enemy has nothing left to steal. */
  ROBBED("robbed:"),
  /** The party has been on a map that is a landmark, or inside of it. */
  VISITED("visited:"),
  QUEST_STARTED("quest:"),
  QUEST_DONE("quest-done:");

  private final String prefix;

  String of(String id) {
    return prefix + id;
  }
}
