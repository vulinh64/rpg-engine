package dev.rpgengine.editor;

import java.util.List;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.TextInputDialog;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class Dialogs {

  static void error(String title, List<String> details) {
    Alert alert = new Alert(Alert.AlertType.ERROR, String.join("\n", details));
    alert.setHeaderText(title);
    alert.setResizable(true);
    alert.showAndWait();
  }

  static Optional<String> name(String title, String suggestion) {
    TextInputDialog dialog = new TextInputDialog(suggestion);
    dialog.setTitle(title);
    dialog.setHeaderText(null);
    dialog.setGraphic(null);
    dialog.setContentText("Name");
    return dialog.showAndWait().map(String::strip).filter(name -> !name.isEmpty());
  }
}
