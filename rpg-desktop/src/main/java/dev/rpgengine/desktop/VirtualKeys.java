package dev.rpgengine.desktop;

import com.badlogic.gdx.Input;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/** Keys pressed by a program, beside those of the keyboard. */
final class VirtualKeys {

  private static final int NONE = -1;

  private int key = NONE;

  /** Whether the keyboard counts. */
  private boolean listening = true;

  void press(int pressed) {
    key = pressed;
  }

  void release() {
    key = NONE;
  }

  /**
   * The keyboard says the same for a whole picture. When several moments of the game pass in one,
   * it may only count in the first.
   */
  void listen(boolean toKeyboard) {
    listening = toKeyboard;
  }

  /** Everything else comes from the real input. */
  Input over(Input real) {
    return (Input)
        Proxy.newProxyInstance(
            Input.class.getClassLoader(),
            new Class<?>[] {Input.class},
            (_, method, args) -> {
              boolean asksForKey =
                  method.getName().equals("isKeyPressed")
                      || method.getName().equals("isKeyJustPressed");
              if (asksForKey && (!listening || (key != NONE && args[0].equals(key)))) {
                return key != NONE && args[0].equals(key);
              }
              try {
                return method.invoke(real, args);
              } catch (InvocationTargetException e) {
                throw e.getCause();
              }
            });
  }
}
