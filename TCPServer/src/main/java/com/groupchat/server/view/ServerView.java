package com.groupchat.server.view;

import com.groupchat.server.model.ServerModel;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * ServerView — JavaFX presentation layer.
 *
 * This class only handles what the user sees and interacts with.
 * All networking lives in ServerModel; this class never opens a socket.
 *
 * UI layout (GridPane):
 * ┌─────────────────────────────────────────────────────┐
 * │  Title + status indicator                           │
 * ├──────────────────────┬──────────────────────────────┤
 * │  Connected users     │  Activity log                │
 * │  (ListView)          │  (TextArea)                  │
 * │                      │                              │
 * ├──────────────────────┴──────────────────────────────┤
 * │  [Stop Server]                                      │
 * └─────────────────────────────────────────────────────┘
 */
public class ServerView {

    // ---- UI controls ----
    private ListView<HBox> usersListView;
    private TextArea logArea;
    private Label    statusLabel;
    private Circle   statusCircle;
    private Button   stopButton;

    /** Maps username → colored badge for the ListView */
    private final Map<String, HBox>  userEntries  = new HashMap<>();
    /** Pre-defined pleasant colors for user badges */
    private static final String[]    BADGE_COLORS = {
            "#89b4fa", "#a6e3a1", "#f9e2af", "#f38ba8",
            "#cba6f7", "#94e2d5", "#fab387", "#74c7ec"
    };
    private int colorIndex = 0;

    // ---- Model reference ----
    private final ServerModel model;

    public ServerView(ServerModel model) {
        this.model = model;
    }

    /**
     * Builds the scene, wires model callbacks, and shows the window.
     */
    public void show(Stage stage, int port) {
        // ---- Create controls ----
        Label titleLabel = new Label("Group Chat Server");
        titleLabel.setId("titleLabel");

        Label subtitleLabel = new Label("Listening on port " + port);
        subtitleLabel.setId("subtitleLabel");

        statusCircle = new Circle(7);
        statusCircle.setId("statusCircle");

        statusLabel = new Label("ONLINE");
        statusLabel.setId("statusLabel");

        HBox statusBox = new HBox(8, statusCircle, statusLabel);
        statusBox.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(4, titleLabel, subtitleLabel, statusBox);
        header.setPadding(new Insets(12, 16, 12, 16));

        // ---- User list panel ----
        Label usersLabel = new Label("Connected Users");
        usersLabel.getStyleClass().add("section-label");

        usersListView = new ListView<>();
        usersListView.setId("usersListView");
        VBox.setVgrow(usersListView, Priority.ALWAYS);

        VBox usersPanel = new VBox(6, usersLabel, usersListView);
        usersPanel.setPadding(new Insets(0, 8, 0, 16));
        usersPanel.setPrefWidth(200);

        // ---- Log panel ----
        Label logLabel = new Label("Activity Log");
        logLabel.getStyleClass().add("section-label");

        logArea = new TextArea();
        logArea.setId("logArea");
        logArea.setEditable(false);
        logArea.setWrapText(true);
        VBox.setVgrow(logArea, Priority.ALWAYS);

        VBox logPanel = new VBox(6, logLabel, logArea);
        logPanel.setPadding(new Insets(0, 16, 0, 8));

        // ---- Stop button ----
        stopButton = new Button("Stop Server");
        stopButton.setId("stopButton");
        stopButton.setMaxWidth(Double.MAX_VALUE);
        stopButton.setOnAction(e -> {
            model.stop();
            statusCircle.setFill(Color.web("#f38ba8"));
            statusLabel.setText("OFFLINE");
            statusLabel.setStyle("-fx-text-fill: #f38ba8;");
            stopButton.setDisable(true);
            appendLog("[INFO] Server stopped by user.");
        });

        HBox buttonBar = new HBox(stopButton);
        buttonBar.setPadding(new Insets(10, 16, 12, 16));
        HBox.setHgrow(stopButton, Priority.ALWAYS);

        // ---- Grid layout ----
        GridPane grid = new GridPane();
        grid.setHgap(0);
        grid.setVgap(0);

        // Column constraints
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setMinWidth(200);
        col1.setPrefWidth(200);

        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);

        grid.getColumnConstraints().addAll(col1, col2);

        // Row constraints
        RowConstraints rowHeader = new RowConstraints();
        rowHeader.setVgrow(Priority.NEVER);

        RowConstraints rowContent = new RowConstraints();
        rowContent.setVgrow(Priority.ALWAYS);
        rowContent.setMinHeight(300);

        RowConstraints rowFooter = new RowConstraints();
        rowFooter.setVgrow(Priority.NEVER);

        grid.getRowConstraints().addAll(rowHeader, rowContent, rowFooter);

        // Place components
        grid.add(header,      0, 0, 2, 1); // spans 2 columns
        grid.add(usersPanel,  0, 1);
        grid.add(logPanel,    1, 1);
        grid.add(buttonBar,   0, 2, 2, 1);

        // ---- Scene + CSS ----
        Scene scene = new Scene(grid, 780, 520);
        scene.getStylesheets().add(
                getClass().getResource("/server-style.css").toExternalForm());

        // ---- Wire model callbacks (all UI updates must use Platform.runLater) ----
        model.setOnLog(message ->
                Platform.runLater(() -> appendLog(message)));

        model.setOnUserConnected(username ->
                Platform.runLater(() -> addUserToList(username)));

        model.setOnUserDisconnected(username ->
                Platform.runLater(() -> removeUserFromList(username)));

        // ---- Stage ----
        stage.setTitle("TCP Chat Server — Port " + port);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            model.stop();
            Platform.exit();
        });
        stage.show();
    }

    // ---------------------------------------------------------------- helpers

    private void appendLog(String message) {
        logArea.appendText(message + "\n");
    }

    private void addUserToList(String username) {
        // Pick a color (cycle through badge colors)
        String color = BADGE_COLORS[colorIndex % BADGE_COLORS.length];
        colorIndex++;

        // Colored circle badge
        Circle badge = new Circle(8);
        badge.setFill(Color.web(color));

        Label nameLabel = new Label(username);
        nameLabel.setStyle("-fx-text-fill: #cdd6f4; -fx-font-size: 13px;");

        HBox row = new HBox(10, badge, nameLabel);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(2, 0, 2, 4));

        userEntries.put(username, row);
        usersListView.getItems().add(row);
    }

    private void removeUserFromList(String username) {
        HBox row = userEntries.remove(username);
        if (row != null) {
            usersListView.getItems().remove(row);
        }
    }
}
