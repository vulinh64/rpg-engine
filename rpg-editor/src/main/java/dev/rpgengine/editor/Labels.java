package dev.rpgengine.editor;

import java.util.Locale;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Labels {

  /** Turns {@code CRIT_CHANCE} into "Crit chance". */
  static String of(Enum<?> value) {
    if (value == null) {
      return "";
    }
    String words = value.name().replace('_', ' ');
    return words.charAt(0) + words.substring(1).toLowerCase(Locale.ROOT);
  }
}
