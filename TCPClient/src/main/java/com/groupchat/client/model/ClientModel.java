package com.groupchat.client.model;

import java.io.*;
import java.net.Socket;
import java.util.function.Consumer;

/**
 * ClientModel — pure networking logic, no JavaFX dependency.
 *
 * Responsibilities:
 *  - Connect to the server via TCP socket
 *  - Send messages (UTF over DataOutputStream)
 *  - Receive messages on a background thread and fire a callback
 *  - Handle "end"/"bye" disconnect
 *
 * The View layer (ClientView) attaches callbacks and calls send().
 * This class never imports or references JavaFX.
 */
public class ClientModel {

    // ------------------------------------------------------------------ fields

    private Socket socket;
    private DataInputStream  in;
    private DataOutputStream out;

    private String serverIp;
    private int    serverPort;
    private String username;
    private boolean readOnly;

    // ---- Callbacks set by the View ----

    /** Called when a message arrives from the server */
    private Consumer<String> onMessageReceived;

    /** Called when the connection is established */
    private Runnable onConnected;

    /** Called when the connection is closed (gracefully or by error) */
    private Consumer<String> onDisconnected;

    /** Called for local status/error messages (not from server) */
    private Consumer<String> onStatusMessage;

    // ---------------------------------------------------------------- public API

    public void setOnMessageReceived(Consumer<String> onMessageReceived) {
        this.onMessageReceived = onMessageReceived;
    }

    public void setOnConnected(Runnable onConnected) {
        this.onConnected = onConnected;
    }

    public void setOnDisconnected(Consumer<String> onDisconnected) {
        this.onDisconnected = onDisconnected;
    }

    public void setOnStatusMessage(Consumer<String> onStatusMessage) {
        this.onStatusMessage = onStatusMessage;
    }

    /**
     * Connects to the server and starts the receive loop on a daemon thread.
     *
     * @param serverIp   server IP / hostname
     * @param serverPort server port
     * @param username   desired username (empty string = read-only)
     */
    public void connect(String serverIp, int serverPort, String username) {
        this.serverIp   = serverIp;
        this.serverPort = serverPort;
        this.username   = username.trim();
        this.readOnly   = this.username.isEmpty();

        Thread connectThread = new Thread(() -> {
            try {
                socket = new Socket(serverIp, serverPort);
                in  = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));

                // ---- Handshake: send username (or empty string for read-only) ----
                out.writeUTF(this.username);
                out.flush();

                // Notify the view that connection succeeded
                if (onConnected != null) {
                    onConnected.run();
                }

                // ---- Receive loop ----
                receiveLoop();

            } catch (IOException e) {
                notifyDisconnected("Connection failed: " + e.getMessage());
            }
        }, "ClientReceiveThread");

        connectThread.setDaemon(true);
        connectThread.start();
    }

    /**
     * Sends a text message to the server.
     * If the message is "end" or "bye", sends it and then closes the connection.
     */
    public void send(String message) {
        if (socket == null || socket.isClosed()) {
            notifyStatus("Not connected.");
            return;
        }
        try {
            out.writeUTF(message);
            out.flush();

            if (message.equalsIgnoreCase("end") || message.equalsIgnoreCase("bye")) {
                disconnect();
            }
        } catch (IOException e) {
            notifyStatus("Send failed: " + e.getMessage());
        }
    }

    /**
     * Gracefully disconnects from the server.
     */
    public void disconnect() {
        try {
            if (socket != null && !socket.isClosed()) {
                // Send disconnect signal only if we haven't already
                try {
                    out.writeUTF("end");
                    out.flush();
                } catch (IOException ignored) {}
                socket.close();
            }
        } catch (IOException ignored) {}
        notifyDisconnected("Disconnected from server.");
    }

    /** Returns true if currently connected to the server. */
    public boolean isConnected() {
        return socket != null && !socket.isClosed() && socket.isConnected();
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public String getUsername() {
        return username;
    }

    // ---------------------------------------------------------------- helpers

    /** Blocking loop reading messages from the server. */
    private void receiveLoop() {
        try {
            while (!socket.isClosed()) {
                String message = in.readUTF();
                if (onMessageReceived != null) {
                    onMessageReceived.accept(message);
                }
            }
        } catch (IOException e) {
            if (!socket.isClosed()) {
                notifyDisconnected("Connection lost: " + e.getMessage());
            }
        }
    }

    private void notifyDisconnected(String reason) {
        if (onDisconnected != null) {
            onDisconnected.accept(reason);
        }
    }

    private void notifyStatus(String message) {
        if (onStatusMessage != null) {
            onStatusMessage.accept(message);
        }
    }
}
