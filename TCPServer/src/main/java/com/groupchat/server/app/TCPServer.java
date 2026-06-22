package com.groupchat.server.app;

import com.groupchat.server.model.ServerModel;
import com.groupchat.server.view.ServerView;
import javafx.application.Application;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * TCPServer — application entry point.
 *
 * Usage:
 *   java -jar TCPServer.jar                    (uses server.properties defaults)
 *
 * Configuration is loaded from server.properties on the classpath.
 * Port and thread-pool size can be overridden there without recompiling.
 *
 * Architecture:
 *   TCPServer (JavaFX Application)
 *     └── creates ServerModel  (networking)
 *     └── creates ServerView   (UI)
 *     └── starts model, passes it to the view
 */
public class TCPServer extends Application {

    /** Loaded from server.properties */
    private int    serverPort       = 3000;
    private int    threadPoolSize   = 20;

    @Override
    public void init() {
        // Load configuration before the UI starts
        Properties props = new Properties();
        try (InputStream is = getClass().getResourceAsStream("/server.properties")) {
            if (is != null) {
                props.load(is);
                serverPort     = Integer.parseInt(props.getProperty("server.port",     "3000"));
                threadPoolSize = Integer.parseInt(props.getProperty("server.thread.pool.size", "20"));
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("[Config] Could not load server.properties, using defaults. " + e.getMessage());
        }
    }

    @Override
    public void start(Stage primaryStage) {
        // 1. Create the model (pure networking — no JavaFX)
        ServerModel model = new ServerModel();

        // 2. Create the view and wire it to the model
        ServerView view = new ServerView(model);
        view.show(primaryStage, serverPort);

        // 3. Start the server (callbacks are already set up by the view)
        model.start(serverPort, threadPoolSize);
    }

    @Override
    public void stop() {
        // Called by JavaFX when the window closes
    }

    /**
     * Main method — required for executable JAR launch.
     * JavaFX requires Application.launch() to be called from a class
     * that does NOT extend Application when using modules; this workaround
     * works for non-modular (classpath) projects.
     */
    public static void main(String[] args) {
        launch(args);
    }
}
