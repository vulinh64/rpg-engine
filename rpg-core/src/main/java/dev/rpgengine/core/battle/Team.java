package dev.rpgengine.core.battle;

public enum Team {
  HEROES,
  ENEMIES;

  public Team opponent() {
    return this == HEROES ? ENEMIES : HEROES;
  }
}
