package dev.rpgengine.desktop;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The ways an attack can land, each with its own look. */
@Getter
@RequiredArgsConstructor
enum Impact {
  HIT(0.2f),
  CRITICAL(0.45f),
  MAGIC(0.15f);

  /** How far the target is knocked back, in tiles. */
  private final float recoil;
}
