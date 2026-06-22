package com.groupchat.client.app;

import com.groupchat.client.model.ClientModel;
import com.groupchat.client.view.ClientView;
import javafx.application.Application;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * TCPClient — application entry point.
 *
 * Usage:
 *   java -jar TCPClient.jar <ServerIPAddress> <PortNumber>
 *   java -jar TCPClient.jar localhost 3000
 *
 * If arguments are omitted, falls back to client.properties defaults.
 *
 * Architecture:
 *   TCPClient (JavaFX Application)
 *     └── creates ClientModel  (networking)
 *     └── creates ClientView   (UI)
 *     └── view wires to model, user interactions drive model.connect() / model.send()
 */
public class TCPClient extends Application {

    private String serverIp   = "localhost";
    private int    serverPort = 3000;

    @Override
    public void init() {
        // 1. Try loading defaults from client.properties
        Properties props = new Properties();
        try (InputStream is = getClass().getResourceAsStream("/client.properties")) {
            if (is != null) {
                props.load(is);
                serverIp   = props.getProperty("server.ip",   "localhost");
                serverPort = Integer.parseInt(props.getProperty("server.port", "3000"));
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("[Config] Could not load client.properties, using defaults.");
        }

        // 2. Command-line arguments override the config file
        //    Usage: java TCPClient <ServerIPAddress> <PortNumber>
        Parameters params = getParameters();
        if (params != null) {
            var raw = params.getRaw();
            if (raw.size() >= 1) {
                serverIp = raw.get(0);
            }
            if (raw.size() >= 2) {
                try {
                    serverPort = Integer.parseInt(raw.get(1));
                } catch (NumberFormatException e) {
                    System.err.println("[Args] Invalid port number: " + raw.get(1) + ". Using default.");
                }
            }
        }

        System.out.println("[Config] Connecting to " + serverIp + ":" + serverPort);
    }

    @Override
    public void start(Stage primaryStage) {
        // 1. Create model (pure networking)
        ClientModel model = new ClientModel();

        // 2. Create view, wiring it to the model
        ClientView view = new ClientView(model, serverIp, serverPort);
        view.show(primaryStage);
    }

    @Override
    public void stop() {
        // JavaFX cleanup — model cleanup is handled in view's onCloseRequest
    }

    public static void main(String[] args) {
        launch(args);
    }
}
