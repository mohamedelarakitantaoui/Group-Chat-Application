package com.groupchat.client.view;

import com.groupchat.client.model.ClientModel;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

/**
 * ClientView — JavaFX presentation layer for the chat client.
 *
 * Two panes managed by a StackPane:
 *  1. loginPane  — username entry + connect / read-only buttons
 *  2. chatPane   — header, scrollable message area, input bar
 *
 * The view wires itself to ClientModel via callbacks.
 * It never opens a socket or knows about TCP directly.
 */
public class ClientView {

    // ---- controls ----
    private StackPane rootStack;
    private VBox      loginPane;
    private VBox      chatPane;

    // Login pane
    private TextField usernameField;

    // Chat pane
    private TextArea  messagesArea;
    private TextField messageField;
    private Button    sendButton;
    private Label     usernameDisplayLabel;
    private Label     readOnlyBadge;
    private Circle    statusCircle;
    private Label     statusLabel;

    // ---- model reference ----
    private final ClientModel model;
    private final String      serverIp;
    private final int         serverPort;

    public ClientView(ClientModel model, String serverIp, int serverPort) {
        this.model      = model;
        this.serverIp   = serverIp;
        this.serverPort = serverPort;
    }

    /**
     * Builds the scene and wires all callbacks. Call from JavaFX Application thread.
     */
    public void show(Stage stage) {
        // ============================================================ LOGIN PANE
        Label loginTitle = new Label("Group Chat");
        loginTitle.setId("loginTitleLabel");

        Label loginSub = new Label("Connect to " + serverIp + ":" + serverPort);
        loginSub.setId("loginSubLabel");

        usernameField = new TextField();
        usernameField.setId("usernameField");
        usernameField.setPromptText("Enter your username...");
        usernameField.setMaxWidth(320);

        Button connectButton = new Button("JOIN CHAT");
        connectButton.setId("connectButton");
        connectButton.setMaxWidth(320);
        connectButton.setDefaultButton(true);

        Button readonlyButton = new Button("Connect as read-only observer");
        readonlyButton.setId("readonlyButton");
        readonlyButton.setMaxWidth(320);

        VBox loginForm = new VBox(14,
                loginTitle, loginSub,
                new Separator(),
                usernameField, connectButton, readonlyButton);
        loginForm.setAlignment(Pos.CENTER);
        loginForm.setMaxWidth(360);
        loginForm.setPadding(new Insets(32));
        loginForm.setId("loginPane");

        // Center the form in a padded container
        loginPane = new VBox(loginForm);
        loginPane.setAlignment(Pos.CENTER);

        // Login button action — connect with username
        connectButton.setOnAction(e -> attemptConnect(usernameField.getText().trim()));

        // Read-only connect — send empty username
        readonlyButton.setOnAction(e -> attemptConnect(""));

        // Allow Enter key in usernameField
        usernameField.setOnAction(e -> attemptConnect(usernameField.getText().trim()));

        // ============================================================ CHAT PANE

        // ---- Header bar ----
        Label appTitle = new Label("Group Chat");
        appTitle.setId("appTitleLabel");

        usernameDisplayLabel = new Label("");
        usernameDisplayLabel.setId("usernameDisplayLabel");

        statusCircle = new Circle(6);
        statusCircle.setId("statusCircle");
        statusCircle.setFill(Color.web("#a6e3a1"));

        statusLabel = new Label("Online");
        statusLabel.setId("statusLabel");

        readOnlyBadge = new Label("READ-ONLY");
        readOnlyBadge.setId("readOnlyBadge");
        readOnlyBadge.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox statusBox = new HBox(6, statusCircle, statusLabel, readOnlyBadge);
        statusBox.setAlignment(Pos.CENTER_LEFT);

        Button disconnectButton = new Button("Disconnect");
        disconnectButton.setId("disconnectButton");
        disconnectButton.setOnAction(e -> {
            model.disconnect();
            showLoginPane();
        });

        HBox headerBar = new HBox(12,
                appTitle, usernameDisplayLabel, spacer, statusBox, disconnectButton);
        headerBar.setAlignment(Pos.CENTER_LEFT);
        headerBar.setId("headerBar");

        // ---- Messages area ----
        messagesArea = new TextArea();
        messagesArea.setId("messagesArea");
        messagesArea.setEditable(false);
        messagesArea.setWrapText(true);
        VBox.setVgrow(messagesArea, Priority.ALWAYS);

        // ---- Input bar ----
        messageField = new TextField();
        messageField.setId("messageField");
        messageField.setPromptText("Type a message... (or 'allUsers' / 'end')");
        HBox.setHgrow(messageField, Priority.ALWAYS);

        sendButton = new Button("SEND");
        sendButton.setId("sendButton");

        HBox inputBar = new HBox(10, messageField, sendButton);
        inputBar.setAlignment(Pos.CENTER);
        inputBar.setId("inputBar");

        // Send on button click or Enter
        sendButton.setOnAction(e -> sendMessage());
        messageField.setOnAction(e -> sendMessage());

        chatPane = new VBox(headerBar, messagesArea, inputBar);
        VBox.setVgrow(messagesArea, Priority.ALWAYS);

        // ============================================================ ROOT

        rootStack = new StackPane(loginPane, chatPane);
        showLoginPane(); // start with login visible

        Scene scene = new Scene(rootStack, 860, 580);
        scene.getStylesheets().add(
                getClass().getResource("/client-style.css").toExternalForm());

        // ============================================================ MODEL CALLBACKS

        model.setOnConnected(() -> Platform.runLater(() -> {
            usernameDisplayLabel.setText(
                    model.isReadOnly() ? "(observer)" : model.getUsername());
            readOnlyBadge.setVisible(model.isReadOnly());
            messageField.setDisable(model.isReadOnly());
            sendButton.setDisable(model.isReadOnly());
            showChatPane();
            appendMessage("[System] Connected to server as "
                    + (model.isReadOnly() ? "read-only observer" : model.getUsername()));
        }));

        model.setOnMessageReceived(message ->
                Platform.runLater(() -> appendMessage(message)));

        model.setOnDisconnected(reason -> Platform.runLater(() -> {
            appendMessage("[System] " + reason);
            statusCircle.setFill(Color.web("#f38ba8"));
            statusLabel.setText("Offline");
            statusLabel.setStyle("-fx-text-fill: #f38ba8;");
        }));

        model.setOnStatusMessage(msg ->
                Platform.runLater(() -> appendMessage("[Status] " + msg)));

        // ============================================================ STAGE

        stage.setTitle("TCP Group Chat Client");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            model.disconnect();
            Platform.exit();
        });
        stage.show();
    }

    // ---------------------------------------------------------------- helpers

    private void attemptConnect(String username) {
        // Basic validation
        if (username == null) username = "";
        model.connect(serverIp, serverPort, username);
    }

    private void sendMessage() {
        String text = messageField.getText().trim();
        if (text.isEmpty()) return;

        messageField.clear();

        // Show own message locally in the chat area
        appendMessage("You: " + text);
        model.send(text);
    }

    private void appendMessage(String message) {
        messagesArea.appendText(message + "\n");
    }

    private void showLoginPane() {
        loginPane.setVisible(true);
        loginPane.setManaged(true);
        chatPane.setVisible(false);
        chatPane.setManaged(false);
    }

    private void showChatPane() {
        loginPane.setVisible(false);
        loginPane.setManaged(false);
        chatPane.setVisible(true);
        chatPane.setManaged(true);
    }
}
