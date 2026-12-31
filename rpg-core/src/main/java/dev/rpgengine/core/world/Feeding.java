package dev.rpgengine.core.world;

import dev.rpgengine.core.rules.ResourceSource;
import java.util.List;

/**
 * The party draining a character. The life taken is split among the feeding heroes; anything beyond
 * what they can hold is lost, and the victim still pays for it.
 */
public final class Feeding {

  private final Npc victim;
  private final GameState state;

  Feeding(Npc victim, GameState state) {
    this.victim = victim;
    this.state = state;
  }

  public Npc victim() {
    return victim;
  }

  public int lifeLeft() {
    return Math.max(0, victim.life() - state.variable(World.drainedKey(victim)));
  }

  public boolean victimAlive() {
    return lifeLeft() > 0;
  }

  /** Takes up to {@code amount} life. Killing the victim raises notoriety and feeds slayers. */
  public void drain(int amount) {
    int taken = Math.min(amount, lifeLeft());
    if (taken <= 0) {
      return;
    }
    state.addVariable(World.drainedKey(victim), taken);
    List<PartyMember> feeders = members(ResourceSource.FEEDING);
    for (int i = 0; i < feeders.size(); i++) {
      int extra = i < taken % feeders.size() ? 1 : 0;
      feeders.get(i).addResource(taken / feeders.size() + extra);
    }
    if (!victimAlive()) {
      state.setSwitch(World.deadKey(victim), true);
      state.addVariable(GameState.NOTORIETY, 1);
      members(ResourceSource.SLAYING).forEach(member -> member.addResource(victim.life()));
    }
  }

  private List<PartyMember> members(ResourceSource source) {
    return state.getParty().stream()
        .filter(member -> member.getDefinition().resourceSource() == source)
        .toList();
  }
}
