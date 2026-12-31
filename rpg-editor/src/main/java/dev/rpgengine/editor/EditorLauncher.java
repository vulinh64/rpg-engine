package dev.rpgengine.editor;

import javafx.application.Application;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Java refuses to start a class that extends Application from a plain jar, so this isn't one. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class EditorLauncher {

  public static void main(String[] args) {
    Application.launch(EditorApp.class, args);
  }
}
