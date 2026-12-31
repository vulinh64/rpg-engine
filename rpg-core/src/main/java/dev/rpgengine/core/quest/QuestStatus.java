package dev.rpgengine.core.quest;

/** How far a quest has come. */
public enum QuestStatus {
  /** Not accepted yet. */
  NEW,
  ACTIVE,
  /** Everything is done but handing it in. */
  READY,
  DONE
}
