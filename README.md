# Group Chat Application — TCP Sockets + JavaFX

A real-time group chat application built with Java TCP Sockets and JavaFX,
implementing a thread-pool-based multi-client server and a JavaFX chat client.

---

## Architecture

```
GroupChatApp/
├── TCPServer/                        # Maven project — server application
│   └── src/main/java/com/groupchat/server/
│       ├── model/ServerModel.java    # Pure networking (no JavaFX)
│       ├── view/ServerView.java      # JavaFX UI
│       └── app/TCPServer.java        # Entry point (JavaFX Application)
│   └── src/main/resources/
│       ├── server.properties         # Runtime config (port, thread pool size)
│       └── server-style.css          # UI stylesheet
│
└── TCPClient/                        # Maven project — client application
    └── src/main/java/com/groupchat/client/
        ├── model/ClientModel.java    # Pure networking (no JavaFX)
        ├── view/ClientView.java      # JavaFX UI
        └── app/TCPClient.java        # Entry point (JavaFX Application)
    └── src/main/resources/
        ├── client.properties         # Runtime config (server IP/port)
        └── client-style.css          # UI stylesheet
```

### Design principles

| Principle | Implementation |
|-----------|----------------|
| **Separation of concerns** | `*Model` classes contain zero JavaFX imports; `*View` classes contain zero socket code |
| **Thread-pool server** | `Executors.newFixedThreadPool(n)` — configurable via `server.properties` |
| **Runtime configuration** | `server.properties` / `client.properties` loaded at startup — no recompilation needed |
| **Callbacks** | Model notifies View via `Consumer<>` / `Runnable` callbacks; View wraps updates in `Platform.runLater()` |

---

## Prerequisites

- Java 21 or later
- Maven 3.8+
- JavaFX 21 (downloaded automatically by Maven)

---

## Build

```bash
# Build TCPServer
cd TCPServer
mvn clean package -q

# Build TCPClient
cd ../TCPClient
mvn clean package -q
```

Executable JAR files are produced in each module's `target/` folder:
- `TCPServer/target/TCPServer-1.0-SNAPSHOT.jar`
- `TCPClient/target/TCPClient-1.0-SNAPSHOT.jar`

---

## Run

### Start the server

```bash
java -jar TCPServer/target/TCPServer-1.0-SNAPSHOT.jar
```

Server settings (port, thread pool size) are in `TCPServer/src/main/resources/server.properties`.

### Start one or more clients

```bash
java -jar TCPClient/target/TCPClient-1.0-SNAPSHOT.jar localhost 3000
```

Or using the JavaFX plugin during development:

```bash
cd TCPClient && mvn javafx:run -Djavafx.args="localhost 3000"
```

---

## Features

### Client
| Feature | How to use |
|---------|-----------|
| **Join with username** | Enter a name on the login screen → click JOIN CHAT |
| **Read-only mode** | Click "Connect as read-only observer" (no username required) |
| **Send message** | Type in the message field → press Enter or click SEND |
| **List active users** | Type `allUsers` and send |
| **Disconnect** | Type `end` or `bye`, or click the Disconnect button |
| **Online indicator** | Green circle in the header |

### Server
| Feature | Description |
|---------|-------------|
| **Multi-client** | Thread pool handles simultaneous connections |
| **Message distribution** | Formats messages with username + timestamp → broadcasts |
| **User list** | Live ListView with random-color badges per user |
| **Activity log** | Scrollable console showing all events |
| **Stop button** | Gracefully disconnects all clients |

---

## Configuration

**`server.properties`**
```properties
server.port=3000
server.thread.pool.size=20
```

**`client.properties`**
```properties
server.ip=localhost
server.port=3000
```

These files are loaded at runtime — edit and re-run without recompiling.

---

## UML Diagrams

See the `/uml/` folder for:
- `class-diagram.png` — class relationships
- `deployment-diagram.png` — network topology

---

## Author

- Course: Advanced Distributed Programming Paradigms
- Instructor: El Habib Nfaoui
