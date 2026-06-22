package com.groupchat.server.model;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * ServerModel — pure networking logic, no JavaFX dependency.
 *
 * Responsibilities:
 *  - Accept incoming client TCP connections via a thread pool
 *  - Maintain a live map of connected clients (username → handler)
 *  - Broadcast messages to all connected clients
 *  - Handle "allUsers" query and disconnect commands ("end", "bye")
 *
 * The View layer (ServerView) attaches callbacks to receive UI updates.
 * This class never imports or references JavaFX.
 */
public class ServerModel {

    // ------------------------------------------------------------------ fields

    private ServerSocket serverSocket;
    private ExecutorService threadPool;

    /** username → their handler thread */
    private final Map<String, ClientHandler> connectedClients = new ConcurrentHashMap<>();

    /** Time formatter for message timestamps */
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    // ---- Callbacks set by the View ----

    /** Called when a log message should appear in the server UI */
    private Consumer<String> onLog;

    /** Called when a user connects: (username) → update ListView */
    private Consumer<String> onUserConnected;

    /** Called when a user disconnects: (username) → remove from ListView */
    private Consumer<String> onUserDisconnected;

    // ---------------------------------------------------------------- public API

    /**
     * Registers a callback for log messages (called from any thread).
     */
    public void setOnLog(Consumer<String> onLog) {
        this.onLog = onLog;
    }

    public void setOnUserConnected(Consumer<String> onUserConnected) {
        this.onUserConnected = onUserConnected;
    }

    public void setOnUserDisconnected(Consumer<String> onUserDisconnected) {
        this.onUserDisconnected = onUserDisconnected;
    }

    /**
     * Starts the server: binds to the given port and spawns threads from a pool.
     *
     * @param port     port to listen on
     * @param poolSize maximum number of simultaneous client threads
     */
    public void start(int port, int poolSize) {
        threadPool = Executors.newFixedThreadPool(poolSize);

        // Accept-loop runs on its own daemon thread so it doesn't block the UI
        Thread acceptThread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(port);
                log("Server started on port " + port);
                log("Waiting for clients...");

                while (!serverSocket.isClosed()) {
                    Socket clientSocket = serverSocket.accept();
                    // Delegate handling to the thread pool
                    ClientHandler handler = new ClientHandler(clientSocket);
                    threadPool.execute(handler);
                }
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    log("Server error: " + e.getMessage());
                }
            }
        }, "ServerAcceptThread");

        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    /**
     * Gracefully stops the server and disconnects all clients.
     */
    public void stop() {
        try {
            for (ClientHandler handler : connectedClients.values()) {
                handler.sendMessage("[SERVER] Server is shutting down.");
                handler.close();
            }
            connectedClients.clear();
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            if (threadPool != null) {
                threadPool.shutdown();
            }
            log("Server stopped.");
        } catch (IOException e) {
            log("Error stopping server: " + e.getMessage());
        }
    }

    /**
     * Returns the list of usernames currently connected.
     */
    public List<String> getConnectedUsernames() {
        return new ArrayList<>(connectedClients.keySet());
    }

    // ---------------------------------------------------------------- helpers

    /** Broadcasts a formatted message to every connected client. */
    private void broadcast(String message, String senderUsername) {
        String timestamp = LocalTime.now().format(TIME_FMT);
        String formatted = "[" + timestamp + "] " + senderUsername + ": " + message;
        for (ClientHandler handler : connectedClients.values()) {
            handler.sendMessage(formatted);
        }
        log(formatted);
    }

    /** Sends a private message only to one specific client. */
    private void sendPrivate(String username, String message) {
        ClientHandler handler = connectedClients.get(username);
        if (handler != null) {
            handler.sendMessage(message);
        }
    }

    /** Fires the log callback (thread-safe; View must use Platform.runLater). */
    private void log(String message) {
        if (onLog != null) {
            onLog.accept(message);
        }
    }

    // ============================================================ ClientHandler

    /**
     * ClientHandler — one instance per connected client, runs on a pool thread.
     *
     * Protocol:
     *  1. First line received = username (or empty → read-only)
     *  2. "allUsers"          → server sends back list of active users
     *  3. "end" or "bye"      → graceful disconnect
     *  4. Anything else       → broadcast to all
     */
    private class ClientHandler implements Runnable {

        private final Socket socket;
        private DataInputStream  in;
        private DataOutputStream out;
        private String username;
        private boolean readOnly = false;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in  = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));

                // --- Handshake: receive username ---
                username = in.readUTF().trim();

                if (username.isEmpty()) {
                    username = "Guest-" + socket.getPort();
                    readOnly = true;
                    sendMessage("[SERVER] Connected in READ-ONLY MODE. You cannot send messages.");
                }

                // Register this client
                connectedClients.put(username, this);
                log("Welcome " + username + " (" + socket.getInetAddress() + ")");

                // Notify the view to update the user list
                if (onUserConnected != null) {
                    onUserConnected.accept(username);
                }

                // Announce to the group
                broadcast("[SERVER] " + username + " has joined the chat!", "SERVER");

                // --- Message loop ---
                String message;
                while (true) {
                    message = in.readUTF().trim();

                    if (message.equalsIgnoreCase("end") || message.equalsIgnoreCase("bye")) {
                        // Graceful disconnect
                        sendMessage("[SERVER] Goodbye, " + username + "!");
                        break;
                    }

                    if (message.equalsIgnoreCase("allUsers")) {
                        // Private response: list all currently connected users
                        List<String> users = getConnectedUsernames();
                        StringBuilder sb = new StringBuilder("[SERVER] Active users (" + users.size() + "): ");
                        sb.append(String.join(", ", users));
                        sendMessage(sb.toString());
                        continue;
                    }

                    if (readOnly) {
                        sendMessage("[SERVER] You are in READ-ONLY MODE. Messages cannot be sent.");
                        continue;
                    }

                    // Normal message — broadcast to everyone
                    broadcast(message, username);
                }

            } catch (IOException e) {
                // Client disconnected abruptly
                log(username != null
                        ? username + " disconnected unexpectedly."
                        : "Unknown client disconnected.");
            } finally {
                disconnect();
            }
        }

        /** Sends a UTF message to this client (synchronized to avoid interleaving). */
        synchronized void sendMessage(String message) {
            try {
                out.writeUTF(message);
                out.flush();
            } catch (IOException e) {
                // Client probably gone
            }
        }

        /** Closes streams and socket; removes from registry. */
        void close() {
            try {
                if (in  != null) in.close();
                if (out != null) out.close();
                if (!socket.isClosed()) socket.close();
            } catch (IOException ignored) {}
        }

        private void disconnect() {
            if (username != null) {
                connectedClients.remove(username);
                if (onUserDisconnected != null) {
                    onUserDisconnected.accept(username);
                }
                broadcast("[SERVER] " + username + " has left the chat.", "SERVER");
                log(username + " disconnected.");
            }
            close();
        }
    }
}
