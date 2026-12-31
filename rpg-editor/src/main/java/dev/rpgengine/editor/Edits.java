package dev.rpgengine.editor;

import java.util.function.UnaryOperator;

/** Changes one part of the entry in a form. */
@FunctionalInterface
interface Edits<V> {

  /**
   * @param field id of the control the change comes from
   * @param change gets the part as it is now, which may be newer than what the control was made from
   */
  void apply(String field, UnaryOperator<V> change);
}
