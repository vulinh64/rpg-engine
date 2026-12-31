package dev.rpgengine.core.rules;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;

/**
 * How many skill points heroes get for reaching a level.
 *
 * @param strong points for reaching one of the {@code strongLevels}, instead of {@code perLevel}
 */
@Builder
public record SkillPoints(int perLevel, int strong, List<Integer> strongLevels) {

  public static final SkillPoints DEFAULT =
      builder().perLevel(1).strong(10).strongLevels(List.of(10, 20, 30)).build();

  public SkillPoints {
    strongLevels = strongLevels == null ? Collections.emptyList() : List.copyOf(strongLevels);
  }

  public int forReaching(int level) {
    return strongLevels.contains(level) ? strong : perLevel;
  }

  /** Everything a hero of the level has got so far. Level 1 brings none. */
  public int upTo(int level) {
    return IntStream.rangeClosed(2, level).map(this::forReaching).sum();
  }
}
